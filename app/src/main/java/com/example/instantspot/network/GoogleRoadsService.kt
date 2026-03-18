package com.example.instantspot.network

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

interface GoogleRoadsService {
    @GET("api/google/roads")
    suspend fun snapToRoads(
        @Query("points") path: String // format: "lat,lon|lat,lon"
    ): SnappedPointsResponse
}

data class SnappedPointsResponse(
    @SerializedName("snappedPoints") val snappedPoints: List<SnappedPoint>
)

data class SnappedPoint(
    @SerializedName("location") val location: RoadLocation,
    @SerializedName("originalIndex") val originalIndex: Int?,
    @SerializedName("placeId") val placeId: String
)

data class RoadLocation(
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double
)
