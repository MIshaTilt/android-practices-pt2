package ru.mirea.svinarenkomd.data.network.models

import com.google.gson.annotations.Expose
import com.google.gson.annotations.SerializedName

data class WeatherDto(
    @SerializedName("city") @Expose val city: String,
    @SerializedName("temperature") @Expose val temperature: Int,
    @SerializedName("condition") @Expose val condition: String,
    @SerializedName("windSpeed") @Expose val windSpeed: Int
)

data class GeocodingResponseDto(
    @SerializedName("results") val results: List<GeocodingCityDto>?
)

data class GeocodingCityDto(
    @SerializedName("name") val name: String,
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double
)

data class OpenMeteoForecastDto(
    @SerializedName("current") val current: OpenMeteoCurrentDto?
)

data class OpenMeteoCurrentDto(
    @SerializedName("temperature_2m") val temperature2m: Double,
    @SerializedName("weather_code") val weatherCode: Int,
    @SerializedName("wind_speed_10m") val windSpeed10m: Double
)
