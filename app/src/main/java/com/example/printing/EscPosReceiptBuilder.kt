package com.example.printing

import com.example.data.local.SaleWithItems
import com.example.data.preferences.ShopSettings
import com.example.util.MoneyUtils
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object EscPosReceiptBuilder {

    // Standard ESC/POS command bytes
    private val CMD_INIT = byteArrayOf(0x1B, 0x40)
    private val CMD_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
    private val CMD_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
    private val CMD_BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
    private val CMD_BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)
    private val CMD_DOUBLE_SIZE_ON = byteArrayOf(0x1D, 0x21, 0x11)
    private val CMD_NORMAL_SIZE = byteArrayOf(0x1D, 0x21, 0x00)
    private val CMD_FEED_AND_CUT = byteArrayOf(0x0A, 0x0A, 0x0A, 0x1D, 0x56, 0x42, 0x03)

    private fun charsPerLine(paperWidthMm: Int): Int = if (paperWidthMm >= 80) 48 else 32

    private fun twoColumnLine(left: String, right: String, width: Int): String {
        val safeRight = right.take(width)
        val maxLeft = (width - safeRight.length - 1).coerceAtLeast(1)
        val safeLeft = left.take(maxLeft)
        val spaces = (width - safeLeft.length - safeRight.length).coerceAtLeast(1)
        return safeLeft + " ".repeat(spaces) + safeRight
    }

    private fun asciiSafe(text: String, currency: String): String {
        // Replace non-ASCII currency symbols with readable ASCII fallback only if thermal codepage can't render
        val normalized = when (currency) {
            "₹" -> text.replace("₹", "Rs.")
            "€" -> text.replace("€", "EUR ")
            "£" -> text.replace("£", "GBP ")
            else -> text
        }
        return normalized.replace(Regex("[^\\x20-\\x7E\\n]"), " ")
    }

    fun buildTextPreview(saleWithItems: SaleWithItems, settings: ShopSettings): String {
        val width = charsPerLine(settings.printerPaperWidthMm)
        val divider = "-".repeat(width)
        val sale = saleWithItems.sale
        val cur = settings.currencySymbol
        val dateStr = SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault())
            .format(Date(sale.timestampMillis))

        return buildString {
            appendLine(centerText(settings.shopName.uppercase(), width))
            if (settings.shopAddress.isNotBlank()) {
                appendLine(centerText(settings.shopAddress, width))
            }
            if (settings.shopPhone.isNotBlank()) {
                appendLine(centerText("Tel: ${settings.shopPhone}", width))
            }
            appendLine(divider)
            appendLine(twoColumnLine("Bill: ${sale.receiptNumber}", dateStr, width))
            appendLine(twoColumnLine("Pay: ${sale.paymentMethod}", "Items: ${sale.itemCount}", width))
            appendLine(divider)
            for (item in saleWithItems.items) {
                appendLine(item.productName.take(width))
                val qtyPrice = "  ${item.quantity} x ${MoneyUtils.formatMoney(item.unitPriceCents, cur)}"
                val lineTotal = MoneyUtils.formatMoney(item.lineTotalCents, cur)
                appendLine(twoColumnLine(qtyPrice, lineTotal, width))
            }
            appendLine(divider)
            appendLine(twoColumnLine("Subtotal", MoneyUtils.formatMoney(sale.subtotalCents, cur), width))
            if (sale.discountCents > 0) {
                appendLine(twoColumnLine("Discount", "-${MoneyUtils.formatMoney(sale.discountCents, cur)}", width))
            }
            if (sale.taxCents > 0) {
                appendLine(twoColumnLine("Tax (${settings.taxRatePercent}%)", MoneyUtils.formatMoney(sale.taxCents, cur), width))
            }
            appendLine(twoColumnLine("TOTAL", MoneyUtils.formatMoney(sale.totalCents, cur), width))
            if (sale.paymentMethod == "CASH") {
                appendLine(twoColumnLine("Tendered", MoneyUtils.formatMoney(sale.amountTenderedCents, cur), width))
                appendLine(twoColumnLine("Change", MoneyUtils.formatMoney(sale.changeCents, cur), width))
            }
            appendLine(divider)
            if (settings.receiptFooter.isNotBlank()) {
                appendLine(centerText(settings.receiptFooter, width))
            }
        }
    }

    fun buildEscPosBytes(saleWithItems: SaleWithItems, settings: ShopSettings): ByteArray {
        val width = charsPerLine(settings.printerPaperWidthMm)
        val divider = "-".repeat(width) + "\n"
        val sale = saleWithItems.sale
        val cur = settings.currencySymbol
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .format(Date(sale.timestampMillis))

        val out = ByteArrayOutputStream()
        fun writeText(str: String) {
            out.write(asciiSafe(str, cur).toByteArray(Charsets.US_ASCII))
        }

        out.write(CMD_INIT)
        out.write(CMD_ALIGN_CENTER)
        out.write(CMD_BOLD_ON)
        out.write(CMD_DOUBLE_SIZE_ON)
        writeText("${settings.shopName}\n")
        out.write(CMD_NORMAL_SIZE)
        out.write(CMD_BOLD_OFF)

        if (settings.shopAddress.isNotBlank()) {
            writeText("${settings.shopAddress}\n")
        }
        if (settings.shopPhone.isNotBlank()) {
            writeText("Tel: ${settings.shopPhone}\n")
        }
        out.write(CMD_ALIGN_LEFT)
        writeText(divider)
        writeText("${twoColumnLine("Bill: ${sale.receiptNumber}", dateStr, width)}\n")
        writeText("${twoColumnLine("Mode: ${sale.paymentMethod}", "Qty: ${sale.itemCount}", width)}\n")
        writeText(divider)

        for (item in saleWithItems.items) {
            writeText("${item.productName.take(width)}\n")
            val qtyPrice = "  ${item.quantity} x ${MoneyUtils.formatMoney(item.unitPriceCents, cur)}"
            val lineTotal = MoneyUtils.formatMoney(item.lineTotalCents, cur)
            writeText("${twoColumnLine(qtyPrice, lineTotal, width)}\n")
        }

        writeText(divider)
        writeText("${twoColumnLine("Subtotal", MoneyUtils.formatMoney(sale.subtotalCents, cur), width)}\n")
        if (sale.discountCents > 0) {
            writeText("${twoColumnLine("Discount", "-${MoneyUtils.formatMoney(sale.discountCents, cur)}", width)}\n")
        }
        if (sale.taxCents > 0) {
            writeText("${twoColumnLine("Tax", MoneyUtils.formatMoney(sale.taxCents, cur), width)}\n")
        }

        out.write(CMD_BOLD_ON)
        writeText("${twoColumnLine("TOTAL", MoneyUtils.formatMoney(sale.totalCents, cur), width)}\n")
        out.write(CMD_BOLD_OFF)

        if (sale.paymentMethod == "CASH") {
            writeText("${twoColumnLine("Cash", MoneyUtils.formatMoney(sale.amountTenderedCents, cur), width)}\n")
            writeText("${twoColumnLine("Change", MoneyUtils.formatMoney(sale.changeCents, cur), width)}\n")
        }

        writeText(divider)
        out.write(CMD_ALIGN_CENTER)
        if (settings.receiptFooter.isNotBlank()) {
            writeText("${settings.receiptFooter}\n")
        }
        out.write(CMD_FEED_AND_CUT)
        return out.toByteArray()
    }

    fun buildTestTicketBytes(settings: ShopSettings): ByteArray {
        val width = charsPerLine(settings.printerPaperWidthMm)
        val divider = "=".repeat(width) + "\n"
        val out = ByteArrayOutputStream()
        fun writeText(str: String) {
            out.write(asciiSafe(str, settings.currencySymbol).toByteArray(Charsets.US_ASCII))
        }
        out.write(CMD_INIT)
        out.write(CMD_ALIGN_CENTER)
        out.write(CMD_BOLD_ON)
        writeText("${settings.shopName}\n")
        out.write(CMD_BOLD_OFF)
        writeText("Bluetooth Thermal Printer Test\n")
        writeText(divider)
        out.write(CMD_ALIGN_LEFT)
        writeText("${twoColumnLine("Paper Width", "${settings.printerPaperWidthMm}mm ($width cols)", width)}\n")
        writeText("${twoColumnLine("Status", "CONNECTED & READY", width)}\n")
        writeText(divider)
        out.write(CMD_ALIGN_CENTER)
        writeText("ZestPOS Offline Billing\n")
        out.write(CMD_FEED_AND_CUT)
        return out.toByteArray()
    }

    private fun centerText(text: String, width: Int): String {
        val trimmed = text.take(width)
        val leftPad = ((width - trimmed.length) / 2).coerceAtLeast(0)
        return " ".repeat(leftPad) + trimmed
    }
}
