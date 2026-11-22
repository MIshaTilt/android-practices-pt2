package ru.mirea.svinarenkomd.data.storage.room

import android.content.Context
import android.net.Uri
import android.util.Log
import ru.mirea.svinarenkomd.data.storage.ClothingStorage
import ru.mirea.svinarenkomd.data.storage.models.ClothingEntity
import java.io.File

class RoomClothingStorage(context: Context) : ClothingStorage {

    private val appContext = context.applicationContext
    private val wardrobeDao: WardrobeDao = WardrobeDatabase.getDao(appContext)

    override fun getAll(): List<ClothingEntity> {
        return wardrobeDao.getAllItems()
    }

    override fun save(entity: ClothingEntity): Boolean {
        wardrobeDao.insertItem(entity)
        return true
    }

    override fun update(entity: ClothingEntity): Boolean {
        val updatedRows = wardrobeDao.updateItem(entity)
        if (updatedRows == 0) {
            wardrobeDao.insertItem(entity)
        }
        return true
    }

    override fun deleteById(id: Int): Boolean {
        val existing = wardrobeDao.getItemById(id)
        wardrobeDao.deleteItemById(id)
        if (existing != null) {
            deleteScannedFileIfOrphaned(existing.imageUrl)
        }
        return true
    }

    private fun deleteScannedFileIfOrphaned(imageUrl: String) {
        if (!imageUrl.startsWith("file://")) return
        val stillReferenced = wardrobeDao.getAllItems().any { it.imageUrl == imageUrl }
        if (stillReferenced) return
        try {
            val filePath = Uri.parse(imageUrl).path ?: return
            val targetFile = File(filePath)
            val scannedRoot = File(appContext.filesDir, "scanned_clothes")
            if (targetFile.exists() && targetFile.canonicalPath.startsWith(scannedRoot.canonicalPath)) {
                if (targetFile.delete()) {
                    Log.d(TAG, "Deleted orphaned scanned file: ${targetFile.name}")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cleanup scanned file '$imageUrl': ${e.message}")
        }
    }

    companion object {
        private const val TAG = "RoomClothingStorage"
    }
}
