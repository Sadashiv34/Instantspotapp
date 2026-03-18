package com.example.instantspot.model

import com.google.gson.annotations.SerializedName

data class WeatherResponse(
    @SerializedName("list") val list: List<ForecastItem>?
)

data class ForecastItem(
    @SerializedName("dt") val dt: Long,
    @SerializedName("main") val main: MainWeatherData
)

data class MainWeatherData(
    @SerializedName("temp_max") val tempMax: Double
)
