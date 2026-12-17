package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.SaleWithItems
import com.example.data.preferences.ShopSettings
import com.example.util.MoneyUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvReportExporter {

    fun buildDailySalesCsv(
        dateKey: String,
        allSales: List<SaleWithItems>,
        settings: ShopSettings
    ): String {
        // Cancelled bills are listed for audit but never counted in totals.
        val sales = allSales.filterNot { it.sale.isCancelled }
        val cancelled = allSales.filter { it.sale.isCancelled }
        val totalOrders = sales.size
        val totalItems = sales.sumOf { it.sale.itemCount }
        val grossSubtotal = sales.sumOf { it.sale.subtotalCents }
        val totalDiscount = sales.sumOf { it.sale.discountCents }
        val totalTax = sales.sumOf { it.sale.taxCents }
        val totalTaxable = sales.sumOf { it.sale.taxableValueCents }
        val totalCgst = sales.sumOf { it.sale.cgstCents }
        val totalSgst = sales.sumOf { it.sale.sgstCents }
        val totalRoundOff = sales.sumOf { it.sale.roundOffCents }
        val totalRevenue = sales.sumOf { it.sale.totalCents }
        val cashTotal = sales.filter { it.sale.paymentMethod == "CASH" }.sumOf { it.sale.totalCents }
        val cardTotal = sales.filter { it.sale.paymentMethod == "CARD" }.sumOf { it.sale.totalCents }
        val upiTotal = sales.filter { it.sale.paymentMethod == "UPI" }.sumOf { it.sale.totalCents }
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

        return buildString {
            appendLine("Sales Summary Report")
            appendLine("Shop Name,${csvEscape(settings.shopName)}")
            if (settings.gstin.isNotBlank()) appendLine("GSTIN,${csvEscape(settings.gstin)}")
            appendLine("Report Period,${csvEscape(dateKey)}")
            appendLine("Currency,INR")
            appendLine("Total Orders,$totalOrders")
            appendLine("Total Items Sold,$totalItems")
            appendLine("Gross Subtotal,${MoneyUtils.formatPlainDecimal(grossSubtotal)}")
            appendLine("Total Discounts,${MoneyUtils.formatPlainDecimal(totalDiscount)}")
            appendLine("Taxable Value,${MoneyUtils.formatPlainDecimal(totalTaxable)}")
            appendLine("CGST,${MoneyUtils.formatPlainDecimal(totalCgst)}")
            appendLine("SGST,${MoneyUtils.formatPlainDecimal(totalSgst)}")
            appendLine("Total GST,${MoneyUtils.formatPlainDecimal(totalTax)}")
            appendLine("Round Off,${MoneyUtils.formatPlainDecimal(totalRoundOff)}")
            appendLine("Net Sales Revenue,${MoneyUtils.formatPlainDecimal(totalRevenue)}")
            appendLine("Cash Sales,${MoneyUtils.formatPlainDecimal(cashTotal)}")
            appendLine("Card Sales,${MoneyUtils.formatPlainDecimal(cardTotal)}")
            appendLine("UPI / Digital Sales,${MoneyUtils.formatPlainDecimal(upiTotal)}")
            appendLine("Cancelled Bills,${cancelled.size}")
            appendLine("Cancelled / Refunded Amount,${MoneyUtils.formatPlainDecimal(cancelled.sumOf { it.sale.totalCents })}")
            appendLine()
            appendLine("Receipt Number,Date,Status,Cancel Reason,Time,Payment Method,Item Name,Category,Quantity,Unit Price,Line Total,Receipt Discount,GST Rate %,Taxable Value,CGST,SGST,Round Off,Receipt Total,Printed Via BT")

            for (entry in allSales) {
                val sale = entry.sale
                val timeStr = timeFmt.format(Date(sale.timestampMillis))
                if (entry.items.isEmpty()) {
                    appendLine(
                        listOf(
                            csvEscape(sale.receiptNumber),
                            csvEscape(sale.dateKey),
                            if (sale.isCancelled) "CANCELLED" else "COMPLETED",
                            csvEscape(sale.cancelReason),
                            csvEscape(timeStr),
                            csvEscape(sale.paymentMethod),
                            "",
                            "",
                            "0",
                            "0.00",
                            "0.00",
                            MoneyUtils.formatPlainDecimal(sale.discountCents),
                            MoneyUtils.formatPercent(sale.gstRatePercent),
                            MoneyUtils.formatPlainDecimal(sale.taxableValueCents),
                            MoneyUtils.formatPlainDecimal(sale.cgstCents),
                            MoneyUtils.formatPlainDecimal(sale.sgstCents),
                            MoneyUtils.formatPlainDecimal(sale.roundOffCents),
                            MoneyUtils.formatPlainDecimal(sale.totalCents),
                            sale.printedViaBt.toString()
                        ).joinToString(",")
                    )
                } else {
                    entry.items.forEachIndexed { idx, item ->
                        appendLine(
                            listOf(
                                csvEscape(sale.receiptNumber),
                                csvEscape(sale.dateKey),
                                if (sale.isCancelled) "CANCELLED" else "COMPLETED",
                                csvEscape(sale.cancelReason),
                                csvEscape(timeStr),
                                csvEscape(sale.paymentMethod),
                                csvEscape(item.productName),
                                csvEscape(item.categoryName),
                                item.quantity.toString(),
                                MoneyUtils.formatPlainDecimal(item.unitPriceCents),
                                MoneyUtils.formatPlainDecimal(item.lineTotalCents),
                                if (idx == 0) MoneyUtils.formatPlainDecimal(sale.discountCents) else "0.00",
                                MoneyUtils.formatPercent(sale.gstRatePercent),
                                if (idx == 0) MoneyUtils.formatPlainDecimal(sale.taxableValueCents) else "0.00",
                                if (idx == 0) MoneyUtils.formatPlainDecimal(sale.cgstCents) else "0.00",
                                if (idx == 0) MoneyUtils.formatPlainDecimal(sale.sgstCents) else "0.00",
                                if (idx == 0) MoneyUtils.formatPlainDecimal(sale.roundOffCents) else "0.00",
                                if (idx == 0) MoneyUtils.formatPlainDecimal(sale.totalCents) else "0.00",
                                sale.printedViaBt.toString()
                            ).joinToString(",")
                        )
                    }
                }
            }
        }
    }

    fun writeCsvToUri(context: Context, uri: Uri, csvContent: String): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(csvContent.toByteArray(Charsets.UTF_8))
                stream.flush()
            } != null
        } catch (_: Exception) {
            false
        }
    }

    fun createShareIntent(context: Context, dateKey: String, csvContent: String): Intent? {
        return try {
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(reportsDir, "ZestPOS_Sales_$dateKey.csv")
            file.writeText(csvContent, Charsets.UTF_8)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "ZestPOS Daily Sales Report ($dateKey)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, "Share Daily Sales CSV")
        } catch (_: Exception) {
            null
        }
    }

    private fun csvEscape(raw: String): String {
        val needsQuotes = raw.contains(",") || raw.contains("\"") || raw.contains("\n")
        return if (needsQuotes) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else {
            raw
        }
    }
}
