package com.example.printing

import com.example.data.local.SaleWithItems
import com.example.data.preferences.ShopSettings
import com.example.util.MoneyUtils
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds the bill once as a list of lines, then renders it either as plain text
 * (on-screen preview / WhatsApp share) or as ESC/POS bytes for thermal printers,
 * so the preview always matches the printout.
 */
object EscPosReceiptBuilder {

    // Standard ESC/POS command bytes
    private val CMD_INIT = byteArrayOf(0x1B, 0x40)
    private val CMD_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
    private val CMD_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
    private val CMD_BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
    private val CMD_BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)
    // Double height only: double width halves the characters per line and wraps long shop names.
    private val CMD_DOUBLE_SIZE_ON = byteArrayOf(0x1D, 0x21, 0x01)
    private val CMD_NORMAL_SIZE = byteArrayOf(0x1D, 0x21, 0x00)
    private val CMD_FEED_AND_CUT = byteArrayOf(0x0A, 0x0A, 0x0A, 0x1D, 0x56, 0x42, 0x03)

    private data class ReceiptLine(
        val text: String,
        val center: Boolean = false,
        val bold: Boolean = false,
        val large: Boolean = false
    )

    fun charsPerLine(paperWidthMm: Int): Int = if (paperWidthMm >= 80) 48 else 32

    /** Characters per line actually used: the manual override from Settings, else from paper width. */
    fun charsPerLine(settings: ShopSettings): Int =
        if (settings.printerCharsPerLine in 24..64) settings.printerCharsPerLine
        else charsPerLine(settings.printerPaperWidthMm)

    private fun twoColumnLine(left: String, right: String, width: Int): String {
        val safeRight = right.take(width)
        val maxLeft = (width - safeRight.length - 1).coerceAtLeast(1)
        val safeLeft = left.take(maxLeft)
        val spaces = (width - safeLeft.length - safeRight.length).coerceAtLeast(1)
        return safeLeft + " ".repeat(spaces) + safeRight
    }

    /** Thermal printers only have ASCII fonts: print the rupee sign as "Rs." */
    private fun asciiSafe(text: String): String {
        val normalized = text
            .replace("₹", "Rs.")
            .replace("€", "EUR ")
            .replace("£", "GBP ")
        return normalized.replace(Regex("[^\\x20-\\x7E\\n]"), " ")
    }

    private fun wrap(text: String, width: Int): List<String> {
        if (text.length <= width) return listOf(text)
        val out = mutableListOf<String>()
        var current = StringBuilder()
        for (word in text.split(" ")) {
            if (current.isNotEmpty() && current.length + 1 + word.length > width) {
                out.add(current.toString())
                current = StringBuilder()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(word)
            while (current.length > width) {
                out.add(current.substring(0, width))
                current = StringBuilder(current.substring(width))
            }
        }
        if (current.isNotEmpty()) out.add(current.toString())
        return out
    }

    private fun buildLines(saleWithItems: SaleWithItems, settings: ShopSettings): List<ReceiptLine> {
        val width = charsPerLine(settings)
        val divider = ReceiptLine("-".repeat(width))
        val sale = saleWithItems.sale
        val cur = settings.currencySymbol
        // Everything is converted to printer-safe ASCII *before* measuring, so "₹" -> "Rs."
        // can no longer push a line past the paper edge.
        val curAscii = asciiSafe(cur)
        val dateStr = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US).format(Date(sale.timestampMillis))

        fun amount(cents: Long): String {
            val plain = MoneyUtils.formatMoney(kotlin.math.abs(cents), cur).removePrefix(cur)
            return if (cents < 0) "-$plain" else plain
        }
        val halfRate = MoneyUtils.formatPercent(sale.gstRatePercent / 2.0)

        val lines = mutableListOf<ReceiptLine>()
        wrap(asciiSafe(settings.shopName.uppercase()).trim(), width)
            .forEach { lines += ReceiptLine(it, center = true, bold = true, large = true) }
        wrap(asciiSafe(settings.shopAddress), width).filter { it.isNotBlank() }
            .forEach { lines += ReceiptLine(it, center = true) }
        if (settings.shopPhone.isNotBlank()) lines += ReceiptLine("Ph: ${asciiSafe(settings.shopPhone)}", center = true)
        if (settings.gstin.isNotBlank()) lines += ReceiptLine("GSTIN: ${settings.gstin}", center = true)
        lines += ReceiptLine(if (settings.gstin.isNotBlank()) "TAX INVOICE" else "BILL", center = true, bold = true)
        if (sale.isCancelled) {
            lines += ReceiptLine("*** CANCELLED / REFUNDED ***", center = true, bold = true)
        }
        lines += divider
        lines += ReceiptLine("Bill No: ${sale.receiptNumber}")
        lines += ReceiptLine(twoColumnLine(dateStr, "Mode: ${paymentLabel(sale.paymentMethod)}", width))
        lines += divider
        lines += ReceiptLine(twoColumnLine("Item", "Amount", width), bold = true)
        for (item in saleWithItems.items) {
            wrap(asciiSafe(item.productName), width).forEach { lines += ReceiptLine(it) }
            lines += ReceiptLine(
                twoColumnLine("  ${item.quantity} x ${amount(item.unitPriceCents)}", amount(item.lineTotalCents), width)
            )
        }
        lines += divider
        lines += ReceiptLine(twoColumnLine("Subtotal (${sale.itemCount} items)", amount(sale.subtotalCents), width))
        if (sale.discountCents > 0) {
            lines += ReceiptLine(twoColumnLine("Discount", "-${amount(sale.discountCents)}", width))
        }
        if (sale.taxCents > 0) {
            lines += ReceiptLine(twoColumnLine("Taxable value", amount(sale.taxableValueCents), width))
            lines += ReceiptLine(twoColumnLine("CGST @ $halfRate%", amount(sale.cgstCents), width))
            lines += ReceiptLine(twoColumnLine("SGST @ $halfRate%", amount(sale.sgstCents), width))
        }
        if (sale.roundOffCents != 0L) {
            val sign = if (sale.roundOffCents > 0) "+" else ""
            lines += ReceiptLine(twoColumnLine("Round off", sign + amount(sale.roundOffCents), width))
        }
        lines += divider
        lines += ReceiptLine(
            twoColumnLine("TOTAL", "$curAscii ${amount(sale.totalCents)}", width),
            bold = true
        )
        if (sale.taxCents > 0 && sale.gstInclusive) {
            lines += ReceiptLine("(Prices inclusive of GST)")
        }
        if (sale.paymentMethod == "CASH") {
            lines += ReceiptLine(twoColumnLine("Cash received", amount(sale.amountTenderedCents), width))
            lines += ReceiptLine(twoColumnLine("Change returned", amount(sale.changeCents), width))
        }
        if (sale.isCancelled) {
            val cancelledAt = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US).format(Date(sale.cancelledAtMillis))
            lines += divider
            lines += ReceiptLine(twoColumnLine("REFUNDED", "$curAscii ${amount(sale.totalCents)}", width), bold = true)
            lines += ReceiptLine("Cancelled: $cancelledAt")
            wrap(asciiSafe("Reason: ${sale.cancelReason}"), width).forEach { lines += ReceiptLine(it) }
        }
        lines += divider
        wrap(asciiSafe(settings.receiptFooter), width).filter { it.isNotBlank() }
            .forEach { lines += ReceiptLine(it, center = true) }
        return lines
    }

    fun paymentLabel(method: String): String = when (method) {
        "UPI" -> "UPI"
        "CARD" -> "Card"
        "CASH" -> "Cash"
        else -> method
    }

    /** Plain-text bill, exactly as printed (ASCII, fixed width). */
    fun buildTextPreview(saleWithItems: SaleWithItems, settings: ShopSettings): String {
        val width = charsPerLine(settings)
        return buildString {
            for (line in buildLines(saleWithItems, settings)) {
                val text = asciiSafe(line.text)
                appendLine(if (line.center) centerText(text, width) else text)
            }
        }.trimEnd()
    }

    /** Text to share on WhatsApp/SMS. Triple backticks make WhatsApp use a monospace font. */
    fun buildShareText(saleWithItems: SaleWithItems, settings: ShopSettings): String =
        "```\n" + buildTextPreview(saleWithItems, settings) + "\n```"

    fun buildEscPosBytes(saleWithItems: SaleWithItems, settings: ShopSettings): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(CMD_INIT)
        for (line in buildLines(saleWithItems, settings)) {
            out.write(if (line.center) CMD_ALIGN_CENTER else CMD_ALIGN_LEFT)
            if (line.bold) out.write(CMD_BOLD_ON)
            if (line.large) out.write(CMD_DOUBLE_SIZE_ON)
            out.write((asciiSafe(line.text) + "\n").toByteArray(Charsets.US_ASCII))
            if (line.large) out.write(CMD_NORMAL_SIZE)
            if (line.bold) out.write(CMD_BOLD_OFF)
        }
        out.write(CMD_ALIGN_LEFT)
        out.write(CMD_FEED_AND_CUT)
        return out.toByteArray()
    }

    fun buildTestTicketBytes(settings: ShopSettings): ByteArray {
        val width = charsPerLine(settings)
        val out = ByteArrayOutputStream()
        fun writeLine(str: String) {
            out.write((asciiSafe(str) + "\n").toByteArray(Charsets.US_ASCII))
        }
        out.write(CMD_INIT)
        out.write(CMD_ALIGN_CENTER)
        out.write(CMD_BOLD_ON)
        writeLine(settings.shopName.take(width))
        out.write(CMD_BOLD_OFF)
        writeLine("Printer test")
        out.write(CMD_ALIGN_LEFT)
        writeLine("=".repeat(width))
        writeLine(twoColumnLine("Now using", "$width chars/line", width))
        writeLine(twoColumnLine("Sample TOTAL", "Rs. 1,23,456.50", width))
        writeLine("=".repeat(width))
        writeLine("Find the longest line below that")
        writeLine("prints on ONE line without")
        writeLine("wrapping. Pick that number in")
        writeLine("Settings > Characters per line.")
        writeLine("")
        for (n in listOf(32, 42, 48)) {
            val label = "$n|"
            writeLine(label + "-".repeat(n - label.length - 1) + "|")
        }
        out.write(CMD_FEED_AND_CUT)
        return out.toByteArray()
    }

    private fun centerText(text: String, width: Int): String {
        val trimmed = text.take(width)
        val leftPad = ((width - trimmed.length) / 2).coerceAtLeast(0)
        return " ".repeat(leftPad) + trimmed
    }
}
