package com.example.instantspot.model

import com.google.gson.annotations.SerializedName

// ─── Places API (New) SearchNearby Response ──────────────────────────────────
data class GooglePlacesResponse(
    @SerializedName("places") val places: List<GooglePlace>?
)

data class GooglePlace(
    @SerializedName("id")               val id: String?,
    @SerializedName("displayName")      val displayName: LocalizedText?,
    @SerializedName("formattedAddress") val formattedAddress: String?,
    @SerializedName("location")         val location: LatLngLiteral?,
    @SerializedName("types")            val types: List<String>?,
    @SerializedName("photos")           val photos: List<Photo>?
)

data class Photo(
    @SerializedName("name") val name: String? // Resource ID format: places/{place_id}/photos/{photo_reference}
)

data class LocalizedText(
    @SerializedName("text")         val text: String,
    @SerializedName("languageCode") val languageCode: String?
)

// ─── Routes API Response ─────────────────────────────────────────────────────
data class GoogleRoutesResponse(
    @SerializedName("routes") val routes: List<Route>?
)

data class Route(
    @SerializedName("distanceMeters") val distanceMeters: Int?,
    @SerializedName("duration")       val duration: String?, // e.g. "120s"
    @SerializedName("polyline")       val polyline: Polyline?
)

data class Polyline(
    @SerializedName("encodedPolyline") val encodedPolyline: String?
)

// ─── Shared Common Models ────────────────────────────────────────────────────
data class LatLngLiteral(
    @SerializedName("latitude")  val latitude: Double,
    @SerializedName("longitude") val longitude: Double
)
