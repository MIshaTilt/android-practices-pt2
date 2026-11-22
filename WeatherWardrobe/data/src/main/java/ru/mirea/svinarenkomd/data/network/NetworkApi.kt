package ru.mirea.svinarenkomd.data.network

import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.OkHttpClient
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ru.mirea.svinarenkomd.data.network.models.ClothingDto
import ru.mirea.svinarenkomd.data.network.models.WeatherDto
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class NetworkApi {

    private val gson = Gson()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private val catalogRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl(CATALOG_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    private val geocodingRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl(GEOCODING_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    private val forecastRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl(FORECAST_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    val apiService: RetrofitApiService = catalogRetrofit.create(RetrofitApiService::class.java)
    private val geocodingService: OpenMeteoGeocodingService =
        geocodingRetrofit.create(OpenMeteoGeocodingService::class.java)
    private val forecastService: OpenMeteoForecastService =
        forecastRetrofit.create(OpenMeteoForecastService::class.java)

    @Volatile
    private var cachedCatalog: List<ClothingDto> = parseFallbackCatalogJson()

    fun fetchClothingCatalog(): List<ClothingDto> {
        apiService.getClothingCatalog().enqueue(object : Callback<List<ClothingDto>> {
            override fun onResponse(
                call: Call<List<ClothingDto>>,
                response: Response<List<ClothingDto>>
            ) {
                if (response.isSuccessful && !response.body().isNullOrEmpty()) {
                    cachedCatalog = response.body()!!
                    Log.d(TAG, "Retrofit getClothingCatalog success: ${cachedCatalog.size} items")
                } else {
                    Log.d(TAG, "Using bundled JSON clothing catalog (${cachedCatalog.size} items)")
                }
            }

            override fun onFailure(call: Call<List<ClothingDto>>, t: Throwable) {
                Log.d(TAG, "Catalog sync fallback (${t.message}), using local JSON (${cachedCatalog.size} items)")
            }
        })
        return cachedCatalog
    }

    fun fetchWeather(city: String): WeatherDto {
        val normalizedCity = normalizeCityAlias(city)
        try {
            val geoResponse = geocodingService.searchCity(normalizedCity).execute()
            val resolvedCity = geoResponse.body()?.results?.firstOrNull()
            if (geoResponse.isSuccessful && resolvedCity != null) {
                val forecastResponse = forecastService.getCurrentForecast(
                    latitude = resolvedCity.latitude,
                    longitude = resolvedCity.longitude
                ).execute()
                val current = forecastResponse.body()?.current
                if (forecastResponse.isSuccessful && current != null) {
                    val temp = current.temperature2m.roundToInt()
                    val wind = current.windSpeed10m.roundToInt()
                    val condition = mapWmoWeatherCode(current.weatherCode)
                    Log.d(
                        TAG,
                        "Open-Meteo live weather for ${resolvedCity.name}: ${temp}°C, $condition, wind $wind m/s"
                    )
                    return WeatherDto(
                        city = resolvedCity.name,
                        temperature = temp,
                        condition = condition,
                        windSpeed = wind
                    )
                }
                Log.w(TAG, "Open-Meteo forecast HTTP ${forecastResponse.code()}, using fallback")
            } else {
                Log.w(
                    TAG,
                    "Open-Meteo geocoding empty/HTTP ${geoResponse.code()} for '$normalizedCity', using fallback"
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Open-Meteo request failed for '$normalizedCity': ${e.message}, using fallback")
        }
        return parseFallbackWeatherJsonForCity(normalizedCity)
    }

    private fun normalizeCityAlias(city: String): String {
        val trimmed = city.trim()
        return when (trimmed.lowercase()) {
            "", "moscow" -> "Москва"
            "спб", "питер" -> "Санкт-Петербург"
            else -> trimmed
        }
    }

    private fun mapWmoWeatherCode(code: Int): String = when (code) {
        0 -> "Ясно"
        1, 2 -> "Переменная облачность"
        3 -> "Пасмурно"
        45, 48 -> "Туман"
        51, 53, 55, 56, 57 -> "Морось"
        61, 63, 65 -> "Дождь"
        66, 67 -> "Ледяной дождь"
        71, 73, 75, 77 -> "Снег"
        80, 81, 82 -> "Ливень"
        85, 86 -> "Снегопад"
        95, 96, 99 -> "Гроза"
        else -> "Облачно"
    }

    private fun parseFallbackCatalogJson(): List<ClothingDto> {
        val listType = object : TypeToken<List<ClothingDto>>() {}.type
        return gson.fromJson(CATALOG_JSON, listType)
    }

    private fun parseFallbackWeatherJsonForCity(city: String): WeatherDto {
        val json = when (city.lowercase()) {
            "сочи" -> """{"city":"Сочи","temperature":23,"condition":"Ясно, солнечно","windSpeed":3}"""
            "новосибирск", "мурманск" ->
                """{"city":"$city","temperature":-8,"condition":"Снег, морозно","windSpeed":6}"""
            "санкт-петербург" ->
                """{"city":"Санкт-Петербург","temperature":11,"condition":"Облачно, небольшой дождь","windSpeed":7}"""
            else ->
                """{"city":"$city","temperature":14,"condition":"Переменная облачность","windSpeed":4}"""
        }
        return gson.fromJson(json, WeatherDto::class.java)
    }

    companion object {
        private const val TAG = "NetworkApi"
        const val CATALOG_BASE_URL = "https://my-json-server.typicode.com/svinarenkomd/weatherwardrobe-api/"
        const val GEOCODING_BASE_URL = "https://geocoding-api.open-meteo.com/"
        const val FORECAST_BASE_URL = "https://api.open-meteo.com/"

        private const val CATALOG_JSON = """
            [
              {
                "id": 1,
                "name": "Мембранная ветровка Urban",
                "category": "Верхняя одежда (Ветровка)",
                "minTemp": 6,
                "maxTemp": 18,
                "imageUrl": "https://images.unsplash.com/photo-1551028719-00167b16eac5?w=600",
                "description": "Лёгкая непродуваемая куртка с водоотталкивающей пропиткой для прохладной и ветреной погоды."
              },
              {
                "id": 2,
                "name": "Оверсайз худи с начёсом",
                "category": "Верх (Худи / Толстовка)",
                "minTemp": 5,
                "maxTemp": 18,
                "imageUrl": "https://images.unsplash.com/photo-1556821840-3a63f95609a7?w=600",
                "description": "Мягкое хлопковое худи для прохладных весенних и осенних дней."
              },
              {
                "id": 3,
                "name": "Классические синие джинсы",
                "category": "Низ (Джинсы / Брюки)",
                "minTemp": -10,
                "maxTemp": 22,
                "imageUrl": "https://images.unsplash.com/photo-1542272604-787c3835535d?w=600",
                "description": "Прямые джинсы из плотного денима на каждый день."
              },
              {
                "id": 4,
                "name": "Кожаные кеды Street",
                "category": "Обувь",
                "minTemp": 4,
                "maxTemp": 25,
                "imageUrl": "https://images.unsplash.com/photo-1549298916-b41d501d3772?w=600",
                "description": "Удобные демисезонные кеды с защитой от влаги."
              },
              {
                "id": 5,
                "name": "Зимний пуховик Arctic",
                "category": "Верхняя одежда (Пуховик)",
                "minTemp": -25,
                "maxTemp": 2,
                "imageUrl": "https://raw.githubusercontent.com/alexeygrigorev/clothing-dataset/master/images/73580d79-4fce-47f6-a6c3-433b32622774.jpg",
                "description": "Тёплый зимний пуховик с капюшоном для морозной погоды."
              },
              {
                "id": 6,
                "name": "Базовая белая футболка",
                "category": "Верх (Футболка)",
                "minTemp": 18,
                "maxTemp": 35,
                "imageUrl": "https://images.unsplash.com/photo-1521572163474-6864f9cf17ab?w=600",
                "description": "Дышащая футболка из 100% хлопка для жаркой погоды."
              },
              {
                "id": 7,
                "name": "Тёплая куртка-бомбер",
                "category": "Верхняя одежда (Куртка / Пальто)",
                "minTemp": -2,
                "maxTemp": 12,
                "imageUrl": "https://images.unsplash.com/photo-1591047139829-d91aecb6caea?w=600",
                "description": "Стильная утеплённая куртка-бомбер на молнии с высоким воротом от ветра."
              },
              {
                "id": 8,
                "name": "Тёплый вязаный свитер",
                "category": "Верх (Свитер)",
                "minTemp": -15,
                "maxTemp": 10,
                "imageUrl": "https://images.unsplash.com/photo-1620799140408-edc6dcb6d633?w=600",
                "description": "Объёмный свитер из мягкой пряжи под верхнюю одежду или самостоятельно."
              },
              {
                "id": 9,
                "name": "Утеплённые ботинки Trail",
                "category": "Обувь",
                "minTemp": -20,
                "maxTemp": 7,
                "imageUrl": "https://images.unsplash.com/photo-1608256246200-53e635b5b65f?w=600",
                "description": "Непромокаемые кожаные ботинки с протектором для холода и слякоти."
              },
              {
                "id": 10,
                "name": "Лёгкие летние шорты",
                "category": "Низ (Шорты)",
                "minTemp": 22,
                "maxTemp": 38,
                "imageUrl": "https://raw.githubusercontent.com/alexeygrigorev/clothing-dataset/master/images/2030d1b9-42f8-4e67-8d21-2f41d7480ec6.jpg",
                "description": "Свободные хлопковые шорты для тёплой и солнечной погоды."
              }
            ]
        """
    }
}
