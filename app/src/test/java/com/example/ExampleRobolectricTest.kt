package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.CartLine
import com.example.data.PosRepository
import com.example.data.local.CategoryEntity
import com.example.data.local.PosDatabase
import com.example.data.local.ProductEntity
import com.example.data.preferences.ShopSettings
import com.example.export.CsvReportExporter
import com.example.printing.EscPosReceiptBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: PosDatabase
    private lateinit var repository: PosRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PosRepository(db.posDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ZestPOS", appName)
    }

    @Test
    fun `checkout records sale deducts inventory and builds receipt and csv`() = runTest {
        val catId = repository.saveCategory(
            CategoryEntity(name = "Fresh Juices", iconKey = "cat_citrus", colorSlot = 0)
        )
        val prodId = repository.saveProduct(
            ProductEntity(
                name = "Valencia Orange",
                categoryId = catId,
                priceCents = 450,
                stockQty = 10,
                lowStockThreshold = 3,
                iconKey = "juice_orange",
                unitLabel = "cup"
            )
        )
        val savedProduct = repository.allProducts.first().first { it.id == prodId }

        val saleWithItems = repository.checkoutCart(
            cartLines = listOf(CartLine(savedProduct, quantity = 3)),
            categoryNamesById = mapOf(catId to "Fresh Juices"),
            discountCents = 50,
            taxRatePercent = 0.0,
            pricesIncludeGst = false,
            roundOffTotal = false,
            paymentMethod = "CASH",
            amountTenderedCents = 2000
        )

        assertEquals(1350L, saleWithItems.sale.subtotalCents)
        assertEquals(1300L, saleWithItems.sale.totalCents)
        assertEquals(700L, saleWithItems.sale.changeCents)

        val updatedProduct = repository.allProducts.first().first { it.id == prodId }
        assertEquals(7, updatedProduct.stockQty)

        val settings = ShopSettings(shopName = "Zest Juice Bar", printerPaperWidthMm = 58)
        val receiptPreview = EscPosReceiptBuilder.buildTextPreview(saleWithItems, settings)
        assertTrue(receiptPreview.contains("ZEST JUICE BAR"))
        assertTrue(receiptPreview.contains("Valencia Orange"))

        val escPosBytes = EscPosReceiptBuilder.buildEscPosBytes(saleWithItems, settings)
        assertTrue(escPosBytes.isNotEmpty())

        val csv = CsvReportExporter.buildDailySalesCsv(
            saleWithItems.sale.dateKey,
            listOf(saleWithItems),
            settings
        )
        assertTrue(csv.contains("Daily Sales Summary Report"))
        assertTrue(csv.contains("Valencia Orange"))
        assertTrue(csv.contains("13.00"))
    }
}
