package ru.mirea.svinarenkomd.data.storage.room

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import ru.mirea.svinarenkomd.data.storage.models.ClothingEntity
import java.time.LocalDate

@Database(entities = [ClothingEntity::class], version = 1, exportSchema = false)
abstract class WardrobeDatabase : RoomDatabase() {

    abstract fun wardrobeDao(): WardrobeDao

    companion object {
        private const val TAG = "WardrobeDatabase"

        @Volatile
        private var databaseInstance: WardrobeDatabase? = null

        fun getDao(context: Context): WardrobeDao {
            return getInstance(context).wardrobeDao()
        }

        fun getInstance(context: Context): WardrobeDatabase {
            return databaseInstance ?: synchronized(this) {
                databaseInstance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WardrobeDatabase::class.java,
                    "wardrobe_db"
                )
                    .allowMainThreadQueries()
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedInitialWardrobe(db)
                        }
                    })
                    .build()
                    .also { instance ->
                        databaseInstance = instance
                        Log.d(TAG, "Initialized Room ${instance.javaClass.simpleName}")
                    }
            }
        }

        private fun seedInitialWardrobe(db: SupportSQLiteDatabase) {
            val defaultDate = LocalDate.now().toString()
            db.execSQL(
                """
                INSERT OR REPLACE INTO wardrobe_items
                (id, name, category, minTemp, maxTemp, imageUrl, description, savedDate)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any>(
                    2,
                    "Оверсайз худи с начёсом",
                    "Верх (Худи / Толстовка)",
                    5,
                    18,
                    "https://images.unsplash.com/photo-1556821840-3a63f95609a7?w=600",
                    "Мягкое хлопковое худи для прохладных весенних и осенних дней.",
                    defaultDate
                )
            )
            db.execSQL(
                """
                INSERT OR REPLACE INTO wardrobe_items
                (id, name, category, minTemp, maxTemp, imageUrl, description, savedDate)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any>(
                    3,
                    "Классические синие джинсы",
                    "Низ (Джинсы / Брюки)",
                    -10,
                    22,
                    "https://images.unsplash.com/photo-1542272604-787c3835535d?w=600",
                    "Прямые джинсы из плотного денима на каждый день.",
                    defaultDate
                )
            )
            Log.d(TAG, "Seeded initial wardrobe items into Room DB")
        }
    }
}
