package com.example.instantspot.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.instantspot.model.PlaceMarker
import com.example.instantspot.model.TravelMode
import com.example.instantspot.repository.PlacesRepository
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * PlacesViewModel — UI state holder for the Google Maps fragment and sheets.
 */
class PlacesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PlacesRepository()
    private val prefs = application.getSharedPreferences("instantspot_cache", Context.MODE_PRIVATE)
    private val gson = Gson()
    
    // Caching for API optimization
    private var lastDiscoveryLocation: com.google.android.gms.maps.model.LatLng? = null
    private var lastDiscoveryTime: Long = 0
    private val DISCOVERY_THRESHOLD_METERS = 10000.0 // 10km - Optimized Phase 1
    private val DISCOVERY_TIME_THRESHOLD_MS = 14400000L // 4 Hours (Dual Trigger)

    // ── Exposed state ────────────────────────────────────────────────────────

    private val _nearbyPlaces = MutableLiveData<List<PlaceMarker>>()
    val nearbyPlaces: LiveData<List<PlaceMarker>> = _nearbyPlaces

    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _errorMessage = MutableLiveData<String>("")
    val errorMessage: LiveData<String> = _errorMessage

    // Holds an encoded polyline string to draw the path on the map
    private val _routePolyline = MutableLiveData<String?>()
    val routePolyline: LiveData<String?> = _routePolyline

    // Holds the LatLng of the destination during active navigation/routing
    private val _navigationDestination = MutableLiveData<com.google.android.gms.maps.model.LatLng?>()
    val navigationDestination: LiveData<com.google.android.gms.maps.model.LatLng?> = _navigationDestination

    // Holds weather for the currently selected spot
    private val _currentWeather = MutableLiveData<com.example.instantspot.model.WeatherResponse?>()
    val currentWeather: LiveData<com.example.instantspot.model.WeatherResponse?> = _currentWeather
    
    // Holds the user's current location for live distance updates
    private val _userLocation = MutableLiveData<com.google.android.gms.maps.model.LatLng>()
    val userLocation: LiveData<com.google.android.gms.maps.model.LatLng> = _userLocation

    // New InfoPanel state
    private val _travelMode = MutableLiveData<TravelMode>(TravelMode.WALK)
    val travelMode: LiveData<TravelMode> = _travelMode

    private val _isInfoPanelVisible = MutableLiveData<Boolean>(false)
    val isInfoPanelVisible: LiveData<Boolean> = _isInfoPanelVisible

    private val _eta = MutableLiveData<String>("-- min")
    val eta: LiveData<String> = _eta

    private val _navigationDistance = MutableLiveData<String>("-- km")
    val navigationDistance: LiveData<String> = _navigationDistance

    init {
        loadCachedData()
    }

    private fun loadCachedData() {
        val cachedPlacesJson = prefs.getString("cached_places", null)
        val cachedLat = prefs.getFloat("last_lat", 0f).toDouble()
        val cachedLon = prefs.getFloat("last_lon", 0f).toDouble()

        if (cachedPlacesJson != null && cachedLat != 0.0) {
            try {
                val type = object : TypeToken<List<PlaceMarker>>() {}.type
                val places: List<PlaceMarker> = gson.fromJson(cachedPlacesJson, type)
                _nearbyPlaces.postValue(places)
                lastDiscoveryLocation = com.google.android.gms.maps.model.LatLng(cachedLat, cachedLon)
            } catch (e: Exception) {
                // Cache corrupted, ignore
            }
        }

        // LOAD ACTIVE ROUTE PERSISTENCE
        val destLat = prefs.getFloat("nav_dest_lat", 0f).toDouble()
        val destLon = prefs.getFloat("nav_dest_lon", 0f).toDouble()
        val cachedPolyline = prefs.getString("nav_polyline", null)
        
        if (destLat != 0.0 && !cachedPolyline.isNullOrEmpty()) {
            _navigationDestination.postValue(com.google.android.gms.maps.model.LatLng(destLat, destLon))
            _routePolyline.postValue(cachedPolyline)
            _isInfoPanelVisible.postValue(true)
        }

        // LOAD MULTI-MODE CACHE
        val multiModeJson = prefs.getString("route_multi_cache", null)
        if (!multiModeJson.isNullOrEmpty()) {
            try {
                val type = object : TypeToken<Map<String, String>>() {}.type
                val map: Map<String, String> = gson.fromJson(multiModeJson, type)
                // Bridge to repository cache (Internal access required or public method)
                map.forEach { (key, polyline) ->
                    repository.primeRouteCache(key, polyline)
                }
            } catch (e: Exception) {}
        }
    }

    private fun saveToCache(lat: Double, lon: Double, places: List<PlaceMarker>) {
        prefs.edit().apply {
            putString("cached_places", gson.toJson(places))
            putFloat("last_lat", lat.toFloat())
            putFloat("last_lon", lon.toFloat())
            apply()
        }
    }

    private fun saveActiveRoute(dest: com.google.android.gms.maps.model.LatLng, polyline: String) {
        prefs.edit().apply {
            putFloat("nav_dest_lat", dest.latitude.toFloat())
            putFloat("nav_dest_lon", dest.longitude.toFloat())
            putString("nav_polyline", polyline)
            apply()
        }
    }

    private fun clearRouteCache() {
        prefs.edit().apply {
            remove("nav_dest_lat")
            remove("nav_dest_lon")
            remove("nav_polyline")
            apply()
        }
    }

    // ── Actions ──────────────────────────────────────────────────────────────

    fun fetchNearbyPlaces(lat: Double, lon: Double) {
        // DUAL TRIGGER: Skip if moved less than distance threshold AND within time threshold
        val currentTime = System.currentTimeMillis()
        val current = com.google.android.gms.maps.model.LatLng(lat, lon)
        
        lastDiscoveryLocation?.let { last ->
            val dist = calculateDistanceInKm(last.latitude, last.longitude, lat, lon) * 1000.0
            val timeElapsed = currentTime - lastDiscoveryTime
            
            if (dist < DISCOVERY_THRESHOLD_METERS && timeElapsed < DISCOVERY_TIME_THRESHOLD_MS) {
                android.util.Log.d("PlacesViewModel", "Discovery Guard: Skipping (Dist: ${"%.0f".format(dist)}m, Time: ${timeElapsed/60000}m)")
                return // Freshness preserved
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.postValue(true)
            _errorMessage.postValue("")

            try {
                val places = repository.getNearbyPlaces(lat, lon)
                lastDiscoveryLocation = current
                lastDiscoveryTime = currentTime
                _nearbyPlaces.postValue(places)
                saveToCache(lat, lon, places)
                if (places.isEmpty()) {
                    _errorMessage.postValue("No tourist spots found nearby.")
                }
            } catch (e: Exception) {
                val errorMsg = when {
                    e is java.net.ConnectException -> "Connection Refused: Check Firewall or Server IP (192.168.29.43)"
                    e is java.net.SocketTimeoutException -> "Connection Timeout: Server is likely unreachable"
                    else -> "Network Error: ${e.localizedMessage ?: "Unknown error"}"
                }
                _errorMessage.postValue(errorMsg)
                _nearbyPlaces.postValue(emptyList())
            } finally {
                _isLoading.postValue(false)
            }
        }
    }

    /**
     * Fetch directions polyline. If snapping is required, we do it here.
     */
    fun fetchRoute(userLat: Double, userLon: Double, destLat: Double, destLon: Double, snapToRoad: Boolean = false, mode: TravelMode = TravelMode.WALK) {
        // STATE GUARD: Stop redundant calls if destination is same (within 50m) and mode is same
        val currentDest = _navigationDestination.value
        val currentMode = _travelMode.value
        
        if (currentDest != null && currentMode == mode && _routePolyline.value != null) {
            val distToTarget = calculateDistanceInKm(currentDest.latitude, currentDest.longitude, destLat, destLon) * 1000.0
            if (distToTarget < 50.0) {
                android.util.Log.d("PlacesViewModel", "Guard: Skipping redundant route fetch (Target shift: ${"%.1f".format(distToTarget)}m)")
                return
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            var originLat = userLat
            var originLon = userLon

            // Optimization: Only snap to roads for CAR mode (pedestrian/bike paths don't need it)
            if (snapToRoad && mode == TravelMode.CAR) {
                val snapped = repository.snapToRoads(userLat, userLon)
                if (snapped != null) {
                    originLat = snapped.latitude
                    originLon = snapped.longitude
                }
            }

            // Now we pass the travel mode to the repository
            val polyline = repository.getRoutePolyline(originLat, originLon, destLat, destLon, travelMode = mode.apiValue)
            _routePolyline.postValue(polyline)
            
            // PERSIST ROUTE
            if (polyline != null) {
                saveActiveRoute(com.google.android.gms.maps.model.LatLng(destLat, destLon), polyline)
                // Also save the full multi-mode cache
                prefs.edit().putString("route_multi_cache", gson.toJson(repository.getFullCache())).apply()
            }
            
            // Trigger initial ETA
            calculateETA()
        }
    }

    /**
     * Fetch weather for a specific spot
     */
    fun fetchWeather(lat: Double, lon: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val weather = repository.getWeatherForecast(lat, lon)
            _currentWeather.postValue(weather)
        }
    }
    
    fun clearRoute() {
        _routePolyline.postValue(null)
        _navigationDestination.postValue(null)
        clearRouteCache()
    }

    fun clearWeather() {
        _currentWeather.postValue(null)
    }

    fun setNavigationDestination(latLng: com.google.android.gms.maps.model.LatLng) {
        _navigationDestination.postValue(latLng)
    }

    fun updateUserLocation(latLng: com.google.android.gms.maps.model.LatLng) {
        _userLocation.postValue(latLng)
        calculateETA()
    }

    fun setTravelMode(mode: TravelMode) {
        if (_travelMode.value != mode) {
            _travelMode.postValue(mode)
            // Re-fetch route with new mode if navigation is active
            val user = _userLocation.value
            val dest = _navigationDestination.value
            if (user != null && dest != null) {
                fetchRoute(user.latitude, user.longitude, dest.latitude, dest.longitude, snapToRoad = true, mode = mode)
            }
        }
    }

    fun setInfoPanelVisible(visible: Boolean) {
        _isInfoPanelVisible.postValue(visible)
    }

    private fun calculateETA() {
        val user = _userLocation.value ?: return
        val dest = _navigationDestination.value ?: return
        val mode = _travelMode.value ?: TravelMode.WALK
        val polyline = _routePolyline.value

        val distanceKm = if (!polyline.isNullOrEmpty()) {
            val path = com.google.maps.android.PolyUtil.decode(polyline)
            if (path.isNotEmpty()) {
                // CTO PHASE 1: Real Remaining Distance Logic
                // 1. Find the index on path closest to the user
                val indexOnPath = com.google.maps.android.PolyUtil.locationIndexOnPath(user, path, true, 50.0)
                
                var remainingDist = 0.0
                if (indexOnPath != -1) {
                    // 2. Sum from the user to the NEXT segment point
                    val nextPoint = path[indexOnPath + 1].let { it } ?: path.last()
                    remainingDist += calculateDistanceInKm(user.latitude, user.longitude, nextPoint.latitude, nextPoint.longitude)
                    
                    // 3. Sum all remaining segments to the end
                    for (i in (indexOnPath + 1) until path.size - 1) {
                        remainingDist += calculateDistanceInKm(
                            path[i].latitude, path[i].longitude,
                            path[i+1].latitude, path[i+1].longitude
                        )
                    }
                    android.util.Log.d("PlacesViewModel", "ETA Update: Index $indexOnPath, Remaining: ${"%.2f".format(remainingDist)}km")
                    remainingDist
                } else {
                    // Fallback to straight line if user is too far off path (>50m)
                    calculateDistanceInKm(user.latitude, user.longitude, dest.latitude, dest.longitude)
                }
            } else {
                calculateDistanceInKm(user.latitude, user.longitude, dest.latitude, dest.longitude)
            }
        } else {
            calculateDistanceInKm(user.latitude, user.longitude, dest.latitude, dest.longitude)
        }

        val speed = mode.speedKmh
        val hours = distanceKm / speed
        val totalMinutes = (hours * 60).toInt()

        val timeStr = if (totalMinutes < 60) {
            if (totalMinutes < 1) "< 1 min" else "$totalMinutes min"
        } else {
            val h = totalMinutes / 60
            val m = totalMinutes % 60
            "${h}h ${m}m"
        }
        _eta.postValue(timeStr)
        
        // Update distance LiveData (km string)
        val distStr = if (distanceKm >= 1.0) {
            "%.1f".format(distanceKm)
        } else {
            "%.2f".format(distanceKm) // Show decimals for close proximity
        }
        _navigationDistance.postValue(distStr)
    }

    private fun calculateDistanceInKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val R = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return R * c
    }
}
