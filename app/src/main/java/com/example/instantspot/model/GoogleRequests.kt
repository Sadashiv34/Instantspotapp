package com.example.instantspot.model

import com.google.gson.annotations.SerializedName

// ─── Places API (New) SearchNearby Request Body ──────────────────────────────
data class SearchNearbyRequest(
    @SerializedName("includedTypes") val includedTypes: List<String>,
    @SerializedName("maxResultCount") val maxResultCount: Int,
    @SerializedName("locationRestriction") val locationRestriction: LocationRestriction
)

data class LocationRestriction(
    @SerializedName("circle") val circle: Circle
)

data class Circle(
    @SerializedName("center") val center: LatLngLiteral,
    @SerializedName("radius") val radius: Double
)

// ─── Routes API Request Body ─────────────────────────────────────────────────
data class ComputeRoutesRequest(
    @SerializedName("origin")      val origin: Waypoint,
    @SerializedName("destination") val destination: Waypoint,
    @SerializedName("travelMode")  val travelMode: String = "DRIVE",
    @SerializedName("routingPreference") val routingPreference: String = "TRAFFIC_AWARE"
)

data class Waypoint(
    @SerializedName("location") val location: LocationWaypoint
)

data class LocationWaypoint(
    @SerializedName("latLng") val latLng: LatLngLiteral
)
