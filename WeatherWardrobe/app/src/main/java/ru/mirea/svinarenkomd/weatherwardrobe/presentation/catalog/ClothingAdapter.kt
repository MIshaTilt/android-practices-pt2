package ru.mirea.svinarenkomd.weatherwardrobe.presentation.catalog

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import ru.mirea.svinarenkomd.domain.models.ClothingItem
import ru.mirea.svinarenkomd.weatherwardrobe.databinding.ItemClothingBinding

class ClothingAdapter(
    private val onItemClick: (ClothingItem) -> Unit = {}
) : RecyclerView.Adapter<ClothingViewHolder>() {

    private val items = mutableListOf<ClothingItem>()
    private var currentTemp: Int? = null

    fun setItems(newItems: List<ClothingItem>, temp: Int? = this.currentTemp) {
        items.clear()
        items.addAll(newItems)
        currentTemp = temp
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ClothingViewHolder {
        val binding = ItemClothingBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ClothingViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ClothingViewHolder, position: Int) {
        holder.bind(items[position], currentTemp, onItemClick)
    }

    override fun getItemCount(): Int = items.size
}
