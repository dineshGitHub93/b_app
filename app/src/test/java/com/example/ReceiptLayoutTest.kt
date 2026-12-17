package com.example

import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.SaleWithItems
import com.example.data.preferences.ShopSettings
import com.example.printing.EscPosReceiptBuilder
import com.example.util.BillCalculator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every printed line must fit the paper, otherwise the printer wraps it and columns break. */
class ReceiptLayoutTest {

    private fun sampleSale(): SaleWithItems {
        val items = listOf(
            SaleItemEntity(1, 1, 1, "Alphonso Mango Juice with Dry Fruits Extra Large", "Juices", 1250000, 3, 3750000),
            SaleItemEntity(2, 1, 2, "Veg Puff", "Snacks", 2500, 2, 5000)
        )
        val subtotal = items.sumOf { it.lineTotalCents }
        val bill = BillCalculator.compute(subtotal, 1000, 18.0, gstInclusive = false, roundOffToRupee = true)
        val sale = SaleEntity(
            id = 1,
            receiptNumber = "ZP-20261217-0042",
            timestampMillis = 1_797_000_000_000,
            dateKey = "2026-12-17",
            subtotalCents = subtotal,
            discountCents = bill.discountCents,
            taxCents = bill.gstCents,
            totalCents = bill.totalCents,
            paymentMethod = "CASH",
            amountTenderedCents = bill.totalCents + 5000,
            changeCents = 5000,
            itemCount = 5,
            gstRatePercent = 18.0,
            gstInclusive = false,
            roundOffCents = bill.roundOffCents
        )
        return SaleWithItems(sale, items)
    }

    @Test
    fun allLinesFitPaperWidth() {
        for (chars in listOf(32, 42, 48)) {
            val settings = ShopSettings(
                shopName = "Sri Lakshmi Venkateswara Fresh Juice Centre",
                shopAddress = "Shop No 12, Ground Floor, Mahatma Gandhi Road, Bengaluru 560001",
                gstin = "29ABCDE1234F1Z5",
                currencySymbol = "₹",
                printerCharsPerLine = chars
            )
            val text = EscPosReceiptBuilder.buildTextPreview(sampleSale(), settings)
            text.lines().forEach { line ->
                assertTrue("Line longer than $chars chars: '$line' (${line.length})", line.length <= chars)
            }
            assertFalse("Rupee sign must be converted for printers", text.contains("₹"))
            assertTrue(text.contains("TAX INVOICE"))
            assertTrue(text.contains("CGST @ 9%"))
            assertTrue(text.contains("TOTAL"))
        }
    }
}
