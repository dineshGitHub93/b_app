package com.example

import com.example.util.BillCalculator
import com.example.util.MoneyUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class BillingMathTest {

    @Test
    fun indianDigitGrouping() {
        assertEquals("999", MoneyUtils.groupIndian(999))
        assertEquals("1,000", MoneyUtils.groupIndian(1000))
        assertEquals("1,00,000", MoneyUtils.groupIndian(100000))
        assertEquals("12,34,567", MoneyUtils.groupIndian(1234567))
        assertEquals("1,00,00,000", MoneyUtils.groupIndian(10000000))
    }

    @Test
    fun rupeeFormatting() {
        assertEquals("₹1,23,456.50", MoneyUtils.formatMoney(12345650, "₹"))
        assertEquals("₹60", MoneyUtils.formatMoneyShort(6000, "₹"))
        assertEquals("₹62.50", MoneyUtils.formatMoneyShort(6250, "₹"))
        assertEquals("-₹10.00", MoneyUtils.formatMoney(-1000, "₹"))
        assertEquals("$1,234,567.00", MoneyUtils.formatMoney(123456700, "$"))
    }

    @Test
    fun parsesRupeeInput() {
        assertEquals(6000L, MoneyUtils.parseMoneyToCents("60"))
        assertEquals(125050L, MoneyUtils.parseMoneyToCents("₹1,250.50"))
        assertEquals(null, MoneyUtils.parseMoneyToCents("abc"))
    }

    @Test
    fun gstInclusivePriceIsExtractedNotAdded() {
        val bill = BillCalculator.compute(10000, 0, 18.0, gstInclusive = true, roundOffToRupee = true)
        assertEquals(8475L, bill.taxableValueCents)
        assertEquals(1525L, bill.gstCents)
        assertEquals(762L, bill.cgstCents)
        assertEquals(763L, bill.sgstCents)
        assertEquals(10000L, bill.totalCents)
        assertEquals(0L, bill.roundOffCents)
    }

    @Test
    fun gstExclusiveIsAddedAfterDiscount() {
        val bill = BillCalculator.compute(9000, 1000, 5.0, gstInclusive = false, roundOffToRupee = true)
        assertEquals(8000L, bill.taxableValueCents)
        assertEquals(400L, bill.gstCents)
        assertEquals(8400L, bill.totalCents)
    }

    @Test
    fun roundOffToNearestRupee() {
        // ₹45 + 18% = ₹53.10 -> ₹53, round off -₹0.10
        val down = BillCalculator.compute(4500, 0, 18.0, gstInclusive = false, roundOffToRupee = true)
        assertEquals(5300L, down.totalCents)
        assertEquals(-10L, down.roundOffCents)

        // ₹13.50 -> ₹14, round off +₹0.50
        val up = BillCalculator.compute(1350, 0, 0.0, gstInclusive = true, roundOffToRupee = true)
        assertEquals(1400L, up.totalCents)
        assertEquals(50L, up.roundOffCents)

        val off = BillCalculator.compute(1350, 0, 0.0, gstInclusive = true, roundOffToRupee = false)
        assertEquals(1350L, off.totalCents)
    }

    @Test
    fun discountNeverExceedsSubtotal() {
        val bill = BillCalculator.compute(5000, 9000, 0.0, gstInclusive = true, roundOffToRupee = true)
        assertEquals(5000L, bill.discountCents)
        assertEquals(0L, bill.totalCents)
    }
}
