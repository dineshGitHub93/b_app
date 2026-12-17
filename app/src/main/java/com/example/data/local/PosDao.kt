package com.example.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class SaleWithItems(
    @Embedded val sale: SaleEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "saleId"
    )
    val items: List<SaleItemEntity>
)

@Dao
interface PosDao {

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteCategoryById(categoryId: Long)

    @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY name ASC")
    fun observeActiveProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY name ASC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: Long): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteProductById(productId: Long)

    @Query("UPDATE products SET stockQty = MAX(0, stockQty + :delta) WHERE id = :productId")
    suspend fun adjustProductStock(productId: Long, delta: Int)

    @Insert
    suspend fun insertStockAdjustment(adjustment: StockAdjustmentEntity)

    @Query("SELECT * FROM stock_adjustments ORDER BY timestampMillis DESC LIMIT 60")
    fun observeRecentStockAdjustments(): Flow<List<StockAdjustmentEntity>>

    @Transaction
    @Query("SELECT * FROM sales WHERE dateKey = :dateKey ORDER BY timestampMillis DESC")
    fun observeSalesByDate(dateKey: String): Flow<List<SaleWithItems>>

    @Transaction
    @Query("SELECT * FROM sales WHERE dateKey = :dateKey ORDER BY timestampMillis ASC")
    suspend fun getSalesByDateOnce(dateKey: String): List<SaleWithItems>

    @Transaction
    @Query("SELECT * FROM sales ORDER BY timestampMillis DESC LIMIT 100")
    fun observeRecentSales(): Flow<List<SaleWithItems>>

    @Transaction
    @Query("SELECT * FROM sales WHERE dateKey BETWEEN :startKey AND :endKey ORDER BY timestampMillis DESC")
    fun observeSalesInRange(startKey: String, endKey: String): Flow<List<SaleWithItems>>

    @Transaction
    @Query("SELECT * FROM sales WHERE dateKey BETWEEN :startKey AND :endKey ORDER BY timestampMillis ASC")
    suspend fun getSalesInRangeOnce(startKey: String, endKey: String): List<SaleWithItems>

    @Transaction
    @Query("SELECT * FROM sales WHERE id = :saleId LIMIT 1")
    suspend fun getSaleWithItems(saleId: Long): SaleWithItems?

    @Update
    suspend fun updateSale(sale: SaleEntity)

    /**
     * Marks a bill as cancelled (kept for audit, excluded from totals) and returns
     * tracked items to stock. Returns false if the bill doesn't exist or is already cancelled.
     */
    @Transaction
    suspend fun cancelSale(saleId: Long, reason: String, nowMillis: Long): Boolean {
        val existing = getSaleWithItems(saleId) ?: return false
        if (existing.sale.isCancelled) return false
        updateSale(
            existing.sale.copy(
                isCancelled = true,
                cancelledAtMillis = nowMillis,
                cancelReason = reason
            )
        )
        for (item in existing.items) {
            val product = getProductById(item.productId) ?: continue
            if (!product.trackStock) continue
            val newQty = product.stockQty + item.quantity
            updateProduct(product.copy(stockQty = newQty))
            insertStockAdjustment(
                StockAdjustmentEntity(
                    productId = product.id,
                    productName = product.name,
                    deltaQty = item.quantity,
                    newQty = newQty,
                    reason = "BILL CANCELLED",
                    timestampMillis = nowMillis
                )
            )
        }
        return true
    }

    @Query("SELECT COUNT(*) FROM sales WHERE dateKey = :dateKey")
    suspend fun getSaleCountForDate(dateKey: String): Int

    @Insert
    suspend fun insertSale(sale: SaleEntity): Long

    @Insert
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Query("UPDATE sales SET printedViaBt = 1 WHERE id = :saleId")
    suspend fun markSalePrinted(saleId: Long)

    @Transaction
    suspend fun recordCompletedSale(
        sale: SaleEntity,
        items: List<SaleItemEntity>,
        stockUpdates: List<Pair<Long, Int>> // productId to qty sold
    ): Long {
        val saleId = insertSale(sale)
        val linkedItems = items.map { it.copy(saleId = saleId) }
        insertSaleItems(linkedItems)

        for ((productId, qtySold) in stockUpdates) {
            val current = getProductById(productId)
            if (current != null && current.trackStock) {
                val updatedQty = (current.stockQty - qtySold).coerceAtLeast(0)
                updateProduct(current.copy(stockQty = updatedQty))
                insertStockAdjustment(
                    StockAdjustmentEntity(
                        productId = productId,
                        productName = current.name,
                        deltaQty = -qtySold,
                        newQty = updatedQty,
                        reason = "SALE",
                        timestampMillis = sale.timestampMillis
                    )
                )
            }
        }
        return saleId
    }
}
