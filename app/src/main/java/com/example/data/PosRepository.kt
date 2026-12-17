package com.example.data

import com.example.data.local.CategoryEntity
import com.example.data.local.PosDao
import com.example.data.local.ProductEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.SaleWithItems
import com.example.data.local.StockAdjustmentEntity
import com.example.util.BillCalculator
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CartLine(
    val product: ProductEntity,
    val quantity: Int
) {
    val lineTotalCents: Long get() = product.priceCents * quantity
}

class PosRepository(private val dao: PosDao) {

    val categories: Flow<List<CategoryEntity>> = dao.observeCategories()
    val activeProducts: Flow<List<ProductEntity>> = dao.observeActiveProducts()
    val allProducts: Flow<List<ProductEntity>> = dao.observeAllProducts()
    val recentSales: Flow<List<SaleWithItems>> = dao.observeRecentSales()
    val recentStockAdjustments: Flow<List<StockAdjustmentEntity>> = dao.observeRecentStockAdjustments()

    fun observeSalesForDate(dateKey: String): Flow<List<SaleWithItems>> =
        dao.observeSalesByDate(dateKey)

    fun observeSalesInRange(startKey: String, endKey: String): Flow<List<SaleWithItems>> =
        dao.observeSalesInRange(startKey, endKey)

    suspend fun getSaleWithItems(saleId: Long): SaleWithItems? = dao.getSaleWithItems(saleId)

    suspend fun cancelSale(saleId: Long, reason: String): Boolean =
        dao.cancelSale(saleId, reason.trim().ifBlank { "Cancelled" }, System.currentTimeMillis())

    suspend fun getSalesForDateOnce(dateKey: String): List<SaleWithItems> =
        dao.getSalesByDateOnce(dateKey)

    suspend fun saveCategory(category: CategoryEntity): Long =
        if (category.id == 0L) dao.insertCategory(category) else {
            dao.updateCategory(category)
            category.id
        }

    suspend fun deleteCategory(categoryId: Long) = dao.deleteCategoryById(categoryId)

    suspend fun saveProduct(product: ProductEntity): Long =
        if (product.id == 0L) dao.insertProduct(product) else {
            dao.updateProduct(product)
            product.id
        }

    suspend fun deleteProduct(productId: Long) = dao.deleteProductById(productId)

    suspend fun restockOrAdjustProduct(product: ProductEntity, deltaQty: Int, reason: String) {
        if (!product.trackStock) return
        val newQty = (product.stockQty + deltaQty).coerceAtLeast(0)
        val actualDelta = newQty - product.stockQty
        dao.updateProduct(product.copy(stockQty = newQty))
        dao.insertStockAdjustment(
            StockAdjustmentEntity(
                productId = product.id,
                productName = product.name,
                deltaQty = actualDelta,
                newQty = newQty,
                reason = reason,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun checkoutCart(
        cartLines: List<CartLine>,
        categoryNamesById: Map<Long, String>,
        discountCents: Long,
        taxRatePercent: Double,
        pricesIncludeGst: Boolean,
        roundOffTotal: Boolean,
        paymentMethod: String,
        amountTenderedCents: Long
    ): SaleWithItems {
        val now = System.currentTimeMillis()
        val dateKey = todayDateKey(now)
        val compactDate = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
        val seq = dao.getSaleCountForDate(dateKey) + 1
        val receiptNo = "ZP-$compactDate-${seq.toString().padStart(3, '0')}"

        val subtotal = cartLines.sumOf { it.lineTotalCents }
        val bill = BillCalculator.compute(
            subtotalCents = subtotal,
            discountCents = discountCents,
            gstRatePercent = taxRatePercent,
            gstInclusive = pricesIncludeGst,
            roundOffToRupee = roundOffTotal
        )
        val total = bill.totalCents
        val tendered = if (paymentMethod == "CASH") amountTenderedCents.coerceAtLeast(total) else total
        val change = (tendered - total).coerceAtLeast(0L)
        val itemCount = cartLines.sumOf { it.quantity }

        val sale = SaleEntity(
            receiptNumber = receiptNo,
            timestampMillis = now,
            dateKey = dateKey,
            subtotalCents = subtotal,
            discountCents = bill.discountCents,
            taxCents = bill.gstCents,
            totalCents = total,
            paymentMethod = paymentMethod,
            amountTenderedCents = tendered,
            changeCents = change,
            itemCount = itemCount,
            gstRatePercent = taxRatePercent,
            gstInclusive = pricesIncludeGst,
            roundOffCents = bill.roundOffCents
        )

        val saleItems = cartLines.map { line ->
            SaleItemEntity(
                saleId = 0,
                productId = line.product.id,
                productName = line.product.name,
                categoryName = categoryNamesById[line.product.categoryId] ?: "General",
                unitPriceCents = line.product.priceCents,
                quantity = line.quantity,
                lineTotalCents = line.lineTotalCents
            )
        }

        val stockUpdates = cartLines.map { it.product.id to it.quantity }
        val saleId = dao.recordCompletedSale(sale, saleItems, stockUpdates)
        val persistedSale = sale.copy(id = saleId)
        val persistedItems = saleItems.map { it.copy(saleId = saleId) }
        return SaleWithItems(persistedSale, persistedItems)
    }

    suspend fun markSalePrinted(saleId: Long) = dao.markSalePrinted(saleId)

    companion object {
        fun todayDateKey(millis: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }
}
