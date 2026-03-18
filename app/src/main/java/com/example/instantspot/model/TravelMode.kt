package com.example.instantspot.model

enum class TravelMode {
    CAR,
    BIKE,
    WALK;

    /**
     * Speed in km/h for each mode.
     */
    val speedKmh: Double
        get() = when (this) {
            CAR -> 50.0
            BIKE -> 20.0
            WALK -> 5.0
        }

    /**
     * String representation for the Routes API.
     */
    val apiValue: String
        get() = when (this) {
            CAR -> "DRIVE"
            BIKE -> "BICYCLE"
            WALK -> "WALK"
        }
}
