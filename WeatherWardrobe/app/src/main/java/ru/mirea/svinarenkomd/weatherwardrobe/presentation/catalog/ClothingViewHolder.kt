package ru.mirea.svinarenkomd.weatherwardrobe.presentation.catalog

import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.squareup.picasso.Picasso
import ru.mirea.svinarenkomd.domain.models.ClothingItem
import ru.mirea.svinarenkomd.weatherwardrobe.R
import ru.mirea.svinarenkomd.weatherwardrobe.databinding.ItemClothingBinding
import java.io.File

class ClothingViewHolder(
    private val binding: ItemClothingBinding
) : RecyclerView.ViewHolder(binding.root) {

    fun bind(item: ClothingItem, currentTemp: Int?, onItemClick: (ClothingItem) -> Unit) {
        val minSign = if (item.minTemp > 0) "+${item.minTemp}" else "${item.minTemp}"
        val maxSign = if (item.maxTemp > 0) "+${item.maxTemp}" else "${item.maxTemp}"

        binding.textViewClothingName.text = item.name
        binding.textViewCategoryAndTemp.text = "${item.category} · от ${minSign}°C до ${maxSign}°C"
        binding.textViewClothingDescription.text = item.description

        val ctx = binding.root.context
        when {
            item.isFavorite -> {
                binding.textViewSourceBadge.text = "Есть в гардеробе"
                binding.textViewSourceBadge.setBackgroundResource(R.drawable.bg_badge_saved)
                binding.textViewSourceBadge.setTextColor(
                    ContextCompat.getColor(ctx, R.color.text_success)
                )
            }
            currentTemp != null && currentTemp in item.minTemp..item.maxTemp -> {
                binding.textViewSourceBadge.text = "Рекомендуется (${minSign}..${maxSign}°C)"
                binding.textViewSourceBadge.setBackgroundResource(R.drawable.bg_badge_info)
                binding.textViewSourceBadge.setTextColor(
                    ContextCompat.getColor(ctx, R.color.text_info)
                )
            }
            else -> {
                binding.textViewSourceBadge.text = "${minSign}..${maxSign}°C"
                binding.textViewSourceBadge.setBackgroundResource(R.drawable.bg_card_surface)
                binding.textViewSourceBadge.setTextColor(
                    ContextCompat.getColor(ctx, R.color.text_tertiary)
                )
            }
        }

        val iconRes = when {
            item.category.contains("Верхняя", ignoreCase = true) -> R.drawable.ic_clothing_outerwear
            item.category.contains("Низ", ignoreCase = true) -> R.drawable.ic_clothing_bottom
            item.category.contains("Обувь", ignoreCase = true) -> R.drawable.ic_clothing_shoes
            else -> R.drawable.ic_clothing_top
        }

        loadClothingPhoto(item.imageUrl, iconRes)

        binding.root.setOnClickListener {
            onItemClick(item)
        }
    }

    private fun loadClothingPhoto(imageUrl: String, fallbackRes: Int) {
        if (imageUrl.isBlank()) {
            binding.imageViewClothing.setImageResource(fallbackRes)
            return
        }
        val request = if (imageUrl.startsWith("file://")) {
            val filePath = Uri.parse(imageUrl).path
            if (!filePath.isNullOrBlank()) {
                Picasso.get().load(File(filePath))
            } else {
                Picasso.get().load(imageUrl)
            }
        } else {
            Picasso.get().load(imageUrl)
        }
        request
            .placeholder(fallbackRes)
            .error(fallbackRes)
            .resize(200, 200)
            .centerCrop()
            .into(binding.imageViewClothing)
    }
}
