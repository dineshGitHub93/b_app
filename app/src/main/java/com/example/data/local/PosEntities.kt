package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String,
    val colorSlot: Int, // 0 = Coral Primary, 1 = Emerald Secondary, 2 = Saffron Tertiary
    val sortOrder: Int = 0
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryId: Long,
    val priceCents: Long,
    val stockQty: Int,
    val lowStockThreshold: Int = 5,
    val iconKey: String,
    val unitLabel: String = "cup",
    val isActive: Boolean = true,
    /** false for items made fresh to order (e.g. juices): never out of stock, no stock count. */
    val trackStock: Boolean = true
) {
    val isOutOfStock: Boolean get() = trackStock && stockQty <= 0
    val isLowStock: Boolean get() = trackStock && stockQty in 1..lowStockThreshold
}

@Entity(tableName = "sales")
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receiptNumber: String,
    val timestampMillis: Long,
    val dateKey: String, // yyyy-MM-dd
    val subtotalCents: Long,
    val discountCents: Long,
    val taxCents: Long,
    val totalCents: Long,
    val paymentMethod: String, // CASH, CARD, UPI
    val amountTenderedCents: Long,
    val changeCents: Long,
    val itemCount: Int,
    val printedViaBt: Boolean = false,
    /** GST rate applied to this bill (snapshot, so old bills stay correct after rate changes). */
    val gstRatePercent: Double = 0.0,
    /** true when item prices on this bill included GST. */
    val gstInclusive: Boolean = false,
    /** Rounding adjustment added to reach the final total (can be negative). */
    val roundOffCents: Long = 0,
    /** Cancelled/refunded bills are kept for audit but excluded from sales and GST totals. */
    val isCancelled: Boolean = false,
    val cancelledAtMillis: Long = 0,
    val cancelReason: String = ""
) {
    /** Value of goods before GST, after discount. */
    val taxableValueCents: Long get() = totalCents - roundOffCents - taxCents
    val cgstCents: Long get() = taxCents / 2
    val sgstCents: Long get() = taxCents - cgstCents
}

@Entity(
    tableName = "sale_items",
    foreignKeys = [
        androidx.room.ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = androidx.room.ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index("saleId")]
)
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val unitPriceCents: Long,
    val quantity: Int,
    val lineTotalCents: Long
)

@Entity(tableName = "stock_adjustments")
data class StockAdjustmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productName: String,
    val deltaQty: Int,
    val newQty: Int,
    val reason: String, // SALE, RESTOCK, CORRECTION
    val timestampMillis: Long
)
