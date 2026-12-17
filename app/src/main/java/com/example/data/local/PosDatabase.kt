package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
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
    version = 4,
    exportSchema = false
)
abstract class PosDatabase : RoomDatabase() {
    abstract fun posDao(): PosDao

    companion object {
        /** v2 adds GST snapshot columns to sales. Existing bills keep their data. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sales ADD COLUMN gstRatePercent REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE sales ADD COLUMN gstInclusive INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sales ADD COLUMN roundOffCents INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3 adds per-item stock tracking (on by default, so existing items behave as before). */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN trackStock INTEGER NOT NULL DEFAULT 1")
            }
        }

        /** v4 adds bill cancellation (refund) fields. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sales ADD COLUMN isCancelled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sales ADD COLUMN cancelledAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sales ADD COLUMN cancelReason TEXT NOT NULL DEFAULT ''")
            }
        }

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
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(object : Callback() {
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
            val juiceCatId = dao.insertCategory(
                CategoryEntity(name = "Fresh Juices", iconKey = "cat_citrus", colorSlot = 0, sortOrder = 0)
            )
            val shakeCatId = dao.insertCategory(
                CategoryEntity(name = "Shakes", iconKey = "cat_smoothie", colorSlot = 1, sortOrder = 1)
            )
            val coolerCatId = dao.insertCategory(
                CategoryEntity(name = "Coolers & Shots", iconKey = "cat_detox", colorSlot = 2, sortOrder = 2)
            )
            val snackCatId = dao.insertCategory(
                CategoryEntity(name = "Snacks", iconKey = "cat_snack", colorSlot = 0, sortOrder = 3)
            )

            // Sample menu with typical Indian juice-centre prices (in paise). Edit freely in Inventory.
            val starterProducts = listOf(
                ProductEntity(name = "Mosambi Juice", categoryId = juiceCatId, priceCents = 5000,
                    stockQty = 40, lowStockThreshold = 8, iconKey = "juice_orange", unitLabel = "glass", trackStock = false),
                ProductEntity(name = "Alphonso Mango Juice", categoryId = juiceCatId, priceCents = 9000,
                    stockQty = 24, lowStockThreshold = 5, iconKey = "juice_mango", unitLabel = "glass", trackStock = false),
                ProductEntity(name = "Watermelon Juice", categoryId = juiceCatId, priceCents = 4000,
                    stockQty = 30, lowStockThreshold = 6, iconKey = "juice_watermelon", unitLabel = "glass", trackStock = false),
                ProductEntity(name = "Anar (Pomegranate)", categoryId = juiceCatId, priceCents = 8000,
                    stockQty = 14, lowStockThreshold = 4, iconKey = "juice_berry", unitLabel = "glass", trackStock = false),
                ProductEntity(name = "Strawberry Shake", categoryId = shakeCatId, priceCents = 10000,
                    stockQty = 18, lowStockThreshold = 5, iconKey = "smoothie_berry", unitLabel = "glass", trackStock = false),
                ProductEntity(name = "Pineapple Shake", categoryId = shakeCatId, priceCents = 9000,
                    stockQty = 20, lowStockThreshold = 5, iconKey = "juice_pineapple", unitLabel = "glass", trackStock = false),
                ProductEntity(name = "Banana Dry Fruit Shake", categoryId = shakeCatId, priceCents = 11000,
                    stockQty = 15, lowStockThreshold = 4, iconKey = "smoothie_cup", unitLabel = "glass", trackStock = false),
                ProductEntity(name = "Sugarcane Juice", categoryId = coolerCatId, priceCents = 3000,
                    stockQty = 50, lowStockThreshold = 10, iconKey = "juice_green", unitLabel = "glass", trackStock = false),
                ProductEntity(name = "Amla Ginger Shot", categoryId = coolerCatId, priceCents = 4000,
                    stockQty = 35, lowStockThreshold = 8, iconKey = "shot_ginger", unitLabel = "shot", trackStock = false),
                ProductEntity(name = "Cold Coffee", categoryId = coolerCatId, priceCents = 8000,
                    stockQty = 4, lowStockThreshold = 5, iconKey = "coffee_iced", unitLabel = "glass"),
                ProductEntity(name = "Fruit Chaat Bowl", categoryId = snackCatId, priceCents = 7000,
                    stockQty = 12, lowStockThreshold = 4, iconKey = "snack_bowl", unitLabel = "bowl"),
                ProductEntity(name = "Veg Puff", categoryId = snackCatId, priceCents = 2500,
                    stockQty = 20, lowStockThreshold = 5, iconKey = "snack_bakery", unitLabel = "pc")
            )
            starterProducts.forEach { dao.insertProduct(it) }
        }
    }
}
