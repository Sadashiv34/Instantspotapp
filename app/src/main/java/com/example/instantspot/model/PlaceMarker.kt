package com.example.instantspot.model

/**
 * Lightweight data class passed from the Repository to the ViewModel and View.
 * Fully decoupled from any specific API — the View only knows about this.
 */
data class PlaceMarker(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,          // distance from user in metres
    val category: String,                // first category tag
    val photoName: String? = null        // reference ID for Google Places Photo URL
) {
    /** Human-readable distance: "1.2 km" or "850 m" */
    val distanceLabel: String get() = if (distanceMeters >= 1000)
        "${"%.1f".format(distanceMeters / 1000)} km"
    else
        "${distanceMeters.toInt()} m"
}
