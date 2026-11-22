package ru.mirea.svinarenkomd.domain.usecases

import ru.mirea.svinarenkomd.domain.models.ClothingItem
import ru.mirea.svinarenkomd.domain.repository.ClothingRepository

class GetClothingCatalogUseCase(
    private val clothingRepository: ClothingRepository
) {
    fun execute(temperature: Int, onlyMatchingWeather: Boolean = true): List<ClothingItem> {
        return if (onlyMatchingWeather) {
            clothingRepository.getCatalogForTemperature(temperature)
        } else {
            clothingRepository.getFullCatalog()
        }
    }
}
