package com.example.instantspot.network

import com.example.instantspot.model.ComputeRoutesRequest
import com.example.instantspot.model.GooglePlacesResponse
import com.example.instantspot.model.GoogleRoutesResponse
import com.example.instantspot.model.SearchNearbyRequest
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface GoogleApiService {

    /**
     * Google Places API (New) - Search Nearby
     * Requires FieldMask header to tell Google exactly which JSON fields to return.
     * We only request id, displayName, formattedAddress, location, and types.
     */
    @POST("api/google/places")
    suspend fun searchNearbyPlaces(
        @Body request: SearchNearbyRequest
    ): GooglePlacesResponse

    /**
     * Google Routes API - Compute Routes
     * Requires FieldMask header specifying we only need distance, duration, and the polyline path.
     */
    @POST("api/google/routes")
    suspend fun computeRoutes(
        @Body request: ComputeRoutesRequest
    ): GoogleRoutesResponse
}
