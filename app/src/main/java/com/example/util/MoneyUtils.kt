package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object MoneyUtils {

    const val RUPEE = "₹"

    /**
     * Formats paise/cents as money. Rupee amounts use Indian digit grouping
     * (₹1,23,456.50); other currencies use western grouping (1,234,567.50).
     *
     * @param showZeroPaise when false, whole amounts drop ".00" (₹60 instead of ₹60.00).
     */
    fun formatMoney(cents: Long, currencySymbol: String, showZeroPaise: Boolean = true): String {
        val negative = cents < 0
        val absCents = kotlin.math.abs(cents)
        val whole = absCents / 100
        val frac = (absCents % 100).toInt()
        val groupedWhole = if (currencySymbol == RUPEE || currencySymbol.equals("Rs", true) ||
            currencySymbol.equals("Rs.", true)
        ) {
            groupIndian(whole)
        } else {
            NumberFormat.getIntegerInstance(Locale.US).format(whole)
        }
        val prefix = if (negative) "-" else ""
        val fraction = if (frac == 0 && !showZeroPaise) "" else ".${frac.toString().padStart(2, '0')}"
        return "$prefix$currencySymbol$groupedWhole$fraction"
    }

    /** Short form for tiles, chips and buttons: drops ".00" on whole amounts. */
    fun formatMoneyShort(cents: Long, currencySymbol: String): String =
        formatMoney(cents, currencySymbol, showZeroPaise = false)

    /** 1234567 -> "12,34,567" (Indian lakh/crore grouping). */
    fun groupIndian(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        var rest = digits.dropLast(3)
        val groups = ArrayList<String>()
        while (rest.length > 2) {
            groups.add(0, rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        if (rest.isNotEmpty()) groups.add(0, rest)
        return groups.joinToString(",") + "," + lastThree
    }

    fun formatPlainDecimal(cents: Long): String {
        val negative = cents < 0
        val absCents = kotlin.math.abs(cents)
        val whole = absCents / 100
        val frac = (absCents % 100).toInt()
        val prefix = if (negative) "-" else ""
        return "$prefix$whole.${frac.toString().padStart(2, '0')}"
    }

    /** Value for an editable price field: "60" for whole rupees, "62.50" otherwise. */
    fun formatEditableAmount(cents: Long): String =
        if (cents % 100 == 0L) (cents / 100).toString() else formatPlainDecimal(cents)

    fun parseMoneyToCents(input: String): Long? {
        val cleaned = input.trim()
            .replace(",", "")
            .replace(RUPEE, "")
            .removePrefix("Rs.")
            .removePrefix("Rs")
            .trim()
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value < 0) return null
        return (value * 100.0).roundToLong()
    }

    /** "18.0" -> "18", "2.5" -> "2.5" */
    fun formatPercent(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

    fun formatTime(millis: Long): String =
        SimpleDateFormat("hh:mm a", Locale.US).format(Date(millis))

    fun formatDateTime(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(millis))

    fun formatDisplayDate(dateKey: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
            if (parsed != null) {
                SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(parsed)
            } else dateKey
        } catch (_: Exception) {
            dateKey
        }
    }
}

/**
 * Result of pricing a bill. All amounts are in paise (1/100 rupee).
 */
data class BillBreakdown(
    val subtotalCents: Long,
    val discountCents: Long,
    /** Value of goods before GST (after discount). */
    val taxableValueCents: Long,
    val gstCents: Long,
    val roundOffCents: Long,
    val totalCents: Long,
    val gstRatePercent: Double,
    val gstInclusive: Boolean
) {
    /** Intra-state GST is split equally between Central and State GST. */
    val cgstCents: Long get() = gstCents / 2
    val sgstCents: Long get() = gstCents - cgstCents
}

object BillCalculator {
    /**
     * @param gstInclusive true when product prices already include GST (MRP style),
     *   false when GST is added on top of the price.
     * @param roundOffToRupee rounds the final total to the nearest rupee.
     */
    fun compute(
        subtotalCents: Long,
        discountCents: Long,
        gstRatePercent: Double,
        gstInclusive: Boolean,
        roundOffToRupee: Boolean
    ): BillBreakdown {
        val safeDiscount = discountCents.coerceIn(0L, subtotalCents.coerceAtLeast(0L))
        val afterDiscount = (subtotalCents - safeDiscount).coerceAtLeast(0L)
        val rate = gstRatePercent.coerceAtLeast(0.0) / 100.0

        val taxable: Long
        val gst: Long
        when {
            rate <= 0.0 -> {
                taxable = afterDiscount
                gst = 0L
            }
            gstInclusive -> {
                taxable = Math.round(afterDiscount / (1.0 + rate))
                gst = afterDiscount - taxable
            }
            else -> {
                taxable = afterDiscount
                gst = Math.round(afterDiscount * rate)
            }
        }

        val exactTotal = taxable + gst
        val total = if (roundOffToRupee) Math.round(exactTotal / 100.0) * 100L else exactTotal

        return BillBreakdown(
            subtotalCents = subtotalCents,
            discountCents = safeDiscount,
            taxableValueCents = taxable,
            gstCents = gst,
            roundOffCents = total - exactTotal,
            totalCents = total,
            gstRatePercent = gstRatePercent,
            gstInclusive = gstInclusive
        )
    }
}
