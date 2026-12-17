package com.example

import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.SaleWithItems
import com.example.data.preferences.ShopSettings
import com.example.export.CsvReportExporter
import com.example.printing.EscPosReceiptBuilder
import com.example.util.ReportPeriod
import com.example.util.ReportRanges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportsAndCancelTest {

    @Test
    fun weekRunsMondayToSunday() {
        // 17 Dec 2026 is a Thursday
        val week = ReportRanges.compute(ReportPeriod.WEEK, "2026-12-17")
        assertEquals("2026-12-14", week.startKey)
        assertEquals("2026-12-20", week.endKey)
        assertEquals(7, week.dayKeys.size)

        // A Sunday belongs to the week that started the Monday before
        val sundayWeek = ReportRanges.compute(ReportPeriod.WEEK, "2026-12-20")
        assertEquals("2026-12-14", sundayWeek.startKey)
    }

    @Test
    fun monthCoversWholeMonth() {
        val feb = ReportRanges.compute(ReportPeriod.MONTH, "2028-02-10") // leap year
        assertEquals("2028-02-01", feb.startKey)
        assertEquals("2028-02-29", feb.endKey)
        assertEquals("February 2028", feb.label)
        assertEquals(29, feb.dayKeys.size)
    }

    @Test
    fun shiftingPeriods() {
        assertEquals("2026-12-16", ReportRanges.shift(ReportPeriod.DAY, "2026-12-17", -1))
        assertEquals("2026-12-10", ReportRanges.shift(ReportPeriod.WEEK, "2026-12-17", -1))
        assertEquals("2026-11-01", ReportRanges.shift(ReportPeriod.MONTH, "2026-12-31", -1))
        assertEquals("2027-01-01", ReportRanges.shift(ReportPeriod.MONTH, "2026-12-17", 1))
    }

    private fun sale(id: Long, total: Long, cancelled: Boolean) = SaleWithItems(
        SaleEntity(
            id = id,
            receiptNumber = "ZP-20261217-000$id",
            timestampMillis = 1_797_000_000_000 + id,
            dateKey = "2026-12-17",
            subtotalCents = total,
            discountCents = 0,
            taxCents = 0,
            totalCents = total,
            paymentMethod = "UPI",
            amountTenderedCents = total,
            changeCents = 0,
            itemCount = 1,
            isCancelled = cancelled,
            cancelledAtMillis = if (cancelled) 1_797_000_100_000 else 0,
            cancelReason = if (cancelled) "Customer returned" else ""
        ),
        listOf(SaleItemEntity(id, id, 1, "Mosambi Juice", "Fresh Juices", total, 1, total))
    )

    @Test
    fun cancelledBillsExcludedFromCsvTotals() {
        val csv = CsvReportExporter.buildDailySalesCsv(
            "2026-12-17",
            listOf(sale(1, 5000, cancelled = false), sale(2, 8000, cancelled = true)),
            ShopSettings()
        )
        assertTrue(csv.contains("Net Sales Revenue,50.00"))
        assertTrue(csv.contains("Cancelled Bills,1"))
        assertTrue(csv.contains("Cancelled / Refunded Amount,80.00"))
        assertTrue(csv.contains("CANCELLED"))
        assertTrue(csv.contains("Customer returned"))
    }

    @Test
    fun cancelledReceiptIsMarkedAndFitsPaper() {
        for (chars in listOf(32, 42, 48)) {
            val text = EscPosReceiptBuilder.buildTextPreview(
                sale(2, 8000, cancelled = true),
                ShopSettings(printerCharsPerLine = chars)
            )
            assertTrue(text.contains("CANCELLED / REFUNDED"))
            assertTrue(text.contains("REFUNDED"))
            text.lines().forEach { assertTrue("'$it' > $chars", it.length <= chars) }
        }
    }
}
