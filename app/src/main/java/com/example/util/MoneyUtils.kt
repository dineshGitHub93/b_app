package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object MoneyUtils {
    fun formatMoney(cents: Long, currencySymbol: String): String {
        val negative = cents < 0
        val absCents = kotlin.math.abs(cents)
        val whole = absCents / 100
        val frac = (absCents % 100).toInt()
        val formattedWhole = NumberFormat.getIntegerInstance(Locale.US).format(whole)
        val prefix = if (negative) "-" else ""
        return "$prefix$currencySymbol$formattedWhole.${frac.toString().padStart(2, '0')}"
    }

    fun formatPlainDecimal(cents: Long): String {
        val negative = cents < 0
        val absCents = kotlin.math.abs(cents)
        val whole = absCents / 100
        val frac = (absCents % 100).toInt()
        val prefix = if (negative) "-" else ""
        return "$prefix$whole.${frac.toString().padStart(2, '0')}"
    }

    fun parseMoneyToCents(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value < 0) return null
        return (value * 100.0).roundToLong()
    }

    fun formatTime(millis: Long): String =
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(millis))

    fun formatDateTime(millis: Long): String =
        SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()).format(Date(millis))

    fun formatDisplayDate(dateKey: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
            if (parsed != null) {
                SimpleDateFormat("EEE, MMM dd, yyyy", Locale.getDefault()).format(parsed)
            } else dateKey
        } catch (_: Exception) {
            dateKey
        }
    }
}
