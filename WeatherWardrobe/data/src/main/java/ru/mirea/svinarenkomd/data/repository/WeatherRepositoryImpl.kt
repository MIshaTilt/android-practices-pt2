package ru.mirea.svinarenkomd.data.repository

import ru.mirea.svinarenkomd.data.mappers.toDomain
import ru.mirea.svinarenkomd.data.network.NetworkApi
import ru.mirea.svinarenkomd.domain.models.WeatherInfo
import ru.mirea.svinarenkomd.domain.repository.WeatherRepository

class WeatherRepositoryImpl(
    private val networkApi: NetworkApi
) : WeatherRepository {

    override fun getCurrentWeather(city: String): WeatherInfo {
        val dto = networkApi.fetchWeather(city)
        val baseRecommendation = when {
            dto.temperature < -10 -> "Сильный мороз: обязателен тёплый пуховик, свитер и зимние ботинки."
            dto.temperature <= 0 -> "Морозно: рекомендуется зимний пуховик или пальто со свитером и ботинками."
            dto.temperature in 1..8 -> "Холодно: подойдут шерстяное пальто, утеплённые ботинки и джинсы."
            dto.temperature in 9..17 -> "Прохладно: оптимальны мембранная ветровка, худи, джинсы и кеды."
            dto.temperature in 18..24 -> "Комфортно и тепло: подойдут футболка, лёгкие джинсы и кеды."
            else -> "Жарко: выбирайте дышащую футболку, шорты и солнцезащитные очки."
        }
        val condLower = dto.condition.lowercase()
        val fullRecommendation = if (
            condLower.contains("дождь") ||
            condLower.contains("ливень") ||
            condLower.contains("морось")
        ) {
            "$baseRecommendation Захватите зонт или капюшон."
        } else {
            baseRecommendation
        }
        return dto.toDomain(fullRecommendation)
    }
}
