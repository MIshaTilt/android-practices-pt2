package ru.mirea.svinarenkomd.data.network

import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Query
import ru.mirea.svinarenkomd.data.network.models.ClothingDto
import ru.mirea.svinarenkomd.data.network.models.GeocodingResponseDto
import ru.mirea.svinarenkomd.data.network.models.OpenMeteoForecastDto

interface RetrofitApiService {
    @GET("clothing")
    fun getClothingCatalog(): Call<List<ClothingDto>>
}

interface OpenMeteoGeocodingService {
    @GET("v1/search")
    fun searchCity(
        @Query("name") name: String,
        @Query("count") count: Int = 1,
        @Query("language") language: String = "ru",
        @Query("format") format: String = "json"
    ): Call<GeocodingResponseDto>
}

interface OpenMeteoForecastService {
    @GET("v1/forecast")
    fun getCurrentForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,weather_code,wind_speed_10m",
        @Query("wind_speed_unit") windSpeedUnit: String = "ms"
    ): Call<OpenMeteoForecastDto>
}
