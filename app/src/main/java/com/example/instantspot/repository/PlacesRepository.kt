package com.example.instantspot.repository

import android.util.Log
import com.example.instantspot.model.*
import com.example.instantspot.network.RetrofitClient
import com.example.instantspot.util.ApiLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PlacesRepository {

    private val TAG = "PlacesRepository"
    
    // Disk-Backed Route Cache: Key = "originLat,originLon,destLat,destLon,mode"
    // Using a simple in-memory map for the session, but it will be hydrated from disk.
    private val routeCache = mutableMapOf<String, Pair<Long, String>>()
    private val CACHE_EXPIRY_MS = 3600000L // 1 hour for production reuse

    fun primeRouteCache(key: String, polyline: String) {
        routeCache[key] = System.currentTimeMillis() to polyline
    }

    fun getFullCache(): Map<String, String> {
        return routeCache.mapValues { it.value.second }
    }

    // Weather Cache: Key = "lat,lon", Value = (timestamp, response)
    private val weatherCache = mutableMapOf<String, Pair<Long, com.example.instantspot.model.WeatherResponse>>()
    private val WEATHER_CACHE_EXPIRY_MS = 900000L // 15 minutes

    /**
     * Fetch tourist places within 30 km (30,000 metres) of [lat] / [lon].
     */
    suspend fun getNearbyPlaces(lat: Double, lon: Double): List<PlaceMarker> {
        val request = SearchNearbyRequest(
            includedTypes = listOf("tourist_attraction", "museum", "historical_landmark", "national_park", "park"),
            maxResultCount = 20,
            locationRestriction = LocationRestriction(
                circle = Circle(
                    center = LatLngLiteral(latitude = lat, longitude = lon),
                    radius = 30000.0
                )
            )
        )

        Log.d(TAG, "Calling Google Places API (New) at lat=$lat, lon=$lon radius=30000.0")
        ApiLogger.log("PLACES", "Discovery at (%.2f, %.2f) - moved > 15km".format(lat, lon))

        val response = try {
            RetrofitClient.placesService.searchNearbyPlaces(request = request)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch nearby places: ${e.message}", e)
            return emptyList()
        }

        val places = response.places ?: emptyList()

        // Map GooglePlace -> PlaceMarker UI Model
        return places.mapNotNull { place ->
            val name = place.displayName?.text?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val pLat = place.location?.latitude ?: return@mapNotNull null
            val pLon = place.location?.longitude ?: return@mapNotNull null

            // Compute distance manually.
            val computedDistance = calculateDistance(lat, lon, pLat, pLon)

            // Grab the first available photo reference for the InfoWindow preview
            val photoName = place.photos?.firstOrNull()?.name

            PlaceMarker(
                name = name,
                address = place.formattedAddress ?: "Unknown address",
                latitude = pLat,
                longitude = pLon,
                distanceMeters = computedDistance,
                category = place.types?.firstOrNull() ?: "tourist_attraction",
                photoName = photoName
            )
        }.sortedBy { it.distanceMeters } // Sort by closest first
    }

    /**
     * Compute a walking/driving route from the user to a specific destination.
     * Returns the encoded polyline string for drawing on the map.
     */
    suspend fun getRoutePolyline(userLat: Double, userLon: Double, destLat: Double, destLon: Double, travelMode: String = "WALK"): String? {
        // CTO FIX: Quantize coordinates to 2 decimal places (~1.1km grid) to prevent jitter-misses
        val cacheKey = "%.2f,%.2f,%.2f,%.2f,%s".format(userLat, userLon, destLat, destLon, travelMode)
        val currentTime = System.currentTimeMillis()
        
        routeCache[cacheKey]?.let { (timestamp, polyline) ->
            if (currentTime - timestamp < CACHE_EXPIRY_MS) {
                Log.d(TAG, "Returning cached route for $cacheKey")
                return polyline
            }
        }

        return try {
            Log.d(TAG, "Computing new route for $cacheKey")
            ApiLogger.log("ROUTES", "Primary Route calculation for $travelMode")
            
            val request = ComputeRoutesRequest(
                origin = Waypoint(LocationWaypoint(LatLngLiteral(userLat, userLon))),
                destination = Waypoint(LocationWaypoint(LatLngLiteral(destLat, destLon))),
                travelMode = travelMode,
                routingPreference = if (travelMode == "WALK") "ROUTING_PREFERENCE_UNSPECIFIED" else "TRAFFIC_AWARE"
            )

            val response = RetrofitClient.routesService.computeRoutes(
                request = request
            )

            val routes = response.routes
            if (!routes.isNullOrEmpty()) {
                val encoded = routes[0].polyline?.encodedPolyline
                if (encoded != null) {
                    routeCache[cacheKey] = currentTime to encoded
                }
                encoded
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to compute route: ${e.message}", e)
            null
        }
    }

    /**
     * Haversine formula to compute straight-line distance (metres).
     */
    internal fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val R = 6371e3 // Earth radius in metres
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaPhi = Math.toRadians(lat2 - lat1)
        val deltaLambda = Math.toRadians(lon2 - lon1)

        val a = kotlin.math.sin(deltaPhi / 2) * kotlin.math.sin(deltaPhi / 2) +
                kotlin.math.cos(phi1) * kotlin.math.cos(phi2) *
                kotlin.math.sin(deltaLambda / 2) * kotlin.math.sin(deltaLambda / 2)
        val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))

        return R * c
    }

    /**
     * Fetch weather forecast (highs for today and tomorrow) from OpenWeatherMap.
     */
    suspend fun getWeatherForecast(lat: Double, lon: Double): com.example.instantspot.model.WeatherResponse? {
        val cacheKey = "%.2f,%.2f".format(lat, lon) // 1.1km precision for weather is fine
        val currentTime = System.currentTimeMillis()

        weatherCache[cacheKey]?.let { (timestamp, response) ->
            if (currentTime - timestamp < WEATHER_CACHE_EXPIRY_MS) {
                Log.d(TAG, "Returning cached weather for $cacheKey")
                return response
            }
        }

        ApiLogger.log("WEATHER", "Marker click detail for (%.2f, %.2f)".format(lat, lon))
        return try {
            val response = RetrofitClient.weatherService.getForecast(
                lat = lat,
                lon = lon
            )
            if (response != null) {
                weatherCache[cacheKey] = currentTime to response
            }
            response
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch weather: ${e.message}", e)
            null
        }
    }

    /**
     * Use Google Roads API to snap a lat/lon to the nearest road.
     */
    suspend fun snapToRoads(lat: Double, lon: Double): com.google.android.gms.maps.model.LatLng? {
        Log.d(TAG, "Calling Google Roads API for snap")
        ApiLogger.log("ROADS", "Initial navigation snap")
        return try {
            val response = RetrofitClient.roadsService.snapToRoads(
                path = "$lat,$lon"
            )
            val snapped = response.snappedPoints.firstOrNull()?.location
            if (snapped != null) {
                com.google.android.gms.maps.model.LatLng(snapped.latitude, snapped.longitude)
            } else null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to snap to roads: ${e.message}", e)
            null
        }
    }
}
