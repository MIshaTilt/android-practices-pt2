package ru.mirea.svinarenkomd.domain.usecases

import ru.mirea.svinarenkomd.domain.models.ClothingItem
import ru.mirea.svinarenkomd.domain.repository.ClothingRepository

class UpdateClothingInWardrobeUseCase(
    private val clothingRepository: ClothingRepository
) {
    fun execute(item: ClothingItem): Boolean {
        if (item.name.isBlank()) return false
        return clothingRepository.updateWardrobeItem(item)
    }
}
