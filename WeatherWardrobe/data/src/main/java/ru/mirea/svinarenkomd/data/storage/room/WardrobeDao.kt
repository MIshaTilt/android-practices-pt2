package ru.mirea.svinarenkomd.data.storage.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import ru.mirea.svinarenkomd.data.storage.models.ClothingEntity

@Dao
interface WardrobeDao {
    @Query("SELECT * FROM wardrobe_items")
    fun getAllItems(): List<ClothingEntity>

    @Query("SELECT * FROM wardrobe_items WHERE id = :itemId LIMIT 1")
    fun getItemById(itemId: Int): ClothingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertItem(item: ClothingEntity)

    @Update
    fun updateItem(item: ClothingEntity): Int

    @Query("DELETE FROM wardrobe_items WHERE id = :itemId")
    fun deleteItemById(itemId: Int)
}
