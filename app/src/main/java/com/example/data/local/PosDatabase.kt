package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        CategoryEntity::class,
        ProductEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        StockAdjustmentEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PosDatabase : RoomDatabase() {
    abstract fun posDao(): PosDao

    companion object {
        @Volatile
        private var INSTANCE: PosDatabase? = null

        fun getInstance(context: Context): PosDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): PosDatabase {
            lateinit var db: PosDatabase
            db = Room.databaseBuilder(
                appContext,
                PosDatabase::class.java,
                "zestpos_offline.db"
            ).addCallback(object : Callback() {
                override fun onCreate(supportDb: SupportSQLiteDatabase) {
                    super.onCreate(supportDb)
                    CoroutineScope(Dispatchers.IO).launch {
                        seedJuiceShopStarterCatalog(db.posDao())
                    }
                }
            }).build()
            return db
        }

        private suspend fun seedJuiceShopStarterCatalog(dao: PosDao) {
            val freshCatId = dao.insertCategory(
                CategoryEntity(
                    name = "Fresh Juices",
                    iconKey = "cat_citrus",
                    colorSlot = 0,
                    sortOrder = 0
                )
            )
            val smoothieCatId = dao.insertCategory(
                CategoryEntity(
                    name = "Smoothies",
                    iconKey = "cat_smoothie",
                    colorSlot = 1,
                    sortOrder = 1
                )
            )
            val detoxCatId = dao.insertCategory(
                CategoryEntity(
                    name = "Detox & Shots",
                    iconKey = "cat_detox",
                    colorSlot = 2,
                    sortOrder = 2
                )
            )
            val snackCatId = dao.insertCategory(
                CategoryEntity(
                    name = "Light Bites",
                    iconKey = "cat_snack",
                    colorSlot = 0,
                    sortOrder = 3
                )
            )

            val starterProducts = listOf(
                ProductEntity(
                    name = "Valencia Orange",
                    categoryId = freshCatId,
                    priceCents = 450,
                    stockQty = 32,
                    lowStockThreshold = 6,
                    iconKey = "juice_orange",
                    unitLabel = "cup"
                ),
                ProductEntity(
                    name = "Alphonso Mango",
                    categoryId = freshCatId,
                    priceCents = 525,
                    stockQty = 24,
                    lowStockThreshold = 5,
                    iconKey = "juice_mango",
                    unitLabel = "cup"
                ),
                ProductEntity(
                    name = "Watermelon Mint",
                    categoryId = freshCatId,
                    priceCents = 400,
                    stockQty = 28,
                    lowStockThreshold = 6,
                    iconKey = "juice_watermelon",
                    unitLabel = "cup"
                ),
                ProductEntity(
                    name = "Ruby Pomegranate",
                    categoryId = freshCatId,
                    priceCents = 575,
                    stockQty = 14,
                    lowStockThreshold = 4,
                    iconKey = "juice_berry",
                    unitLabel = "cup"
                ),
                ProductEntity(
                    name = "Berry Blast",
                    categoryId = smoothieCatId,
                    priceCents = 650,
                    stockQty = 18,
                    lowStockThreshold = 5,
                    iconKey = "smoothie_berry",
                    unitLabel = "tall"
                ),
                ProductEntity(
                    name = "Tropical Pineapple",
                    categoryId = smoothieCatId,
                    priceCents = 600,
                    stockQty = 20,
                    lowStockThreshold = 5,
                    iconKey = "juice_pineapple",
                    unitLabel = "tall"
                ),
                ProductEntity(
                    name = "Peanut Banana",
                    categoryId = smoothieCatId,
                    priceCents = 625,
                    stockQty = 15,
                    lowStockThreshold = 4,
                    iconKey = "smoothie_cup",
                    unitLabel = "tall"
                ),
                ProductEntity(
                    name = "Green Kale Glow",
                    categoryId = detoxCatId,
                    priceCents = 550,
                    stockQty = 16,
                    lowStockThreshold = 5,
                    iconKey = "juice_green",
                    unitLabel = "bottle"
                ),
                ProductEntity(
                    name = "Ginger Turmeric",
                    categoryId = detoxCatId,
                    priceCents = 325,
                    stockQty = 35,
                    lowStockThreshold = 8,
                    iconKey = "shot_ginger",
                    unitLabel = "shot"
                ),
                ProductEntity(
                    name = "Cold Brew Tonic",
                    categoryId = detoxCatId,
                    priceCents = 475,
                    stockQty = 4, // Deliberately low stock to highlight inventory alert!
                    lowStockThreshold = 5,
                    iconKey = "coffee_iced",
                    unitLabel = "bottle"
                ),
                ProductEntity(
                    name = "Fruit Bowl",
                    categoryId = snackCatId,
                    priceCents = 590,
                    stockQty = 12,
                    lowStockThreshold = 4,
                    iconKey = "snack_bowl",
                    unitLabel = "bowl"
                ),
                ProductEntity(
                    name = "Almond Croissant",
                    categoryId = snackCatId,
                    priceCents = 375,
                    stockQty = 19,
                    lowStockThreshold = 5,
                    iconKey = "snack_bakery",
                    unitLabel = "pcs"
                )
            )
            starterProducts.forEach { dao.insertProduct(it) }
        }
    }
}
