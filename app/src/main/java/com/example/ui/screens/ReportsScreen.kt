package com.example.ui.screens

import androidx.compose.ui.text.style.TextOverflow
import com.example.printing.EscPosReceiptBuilder

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PosRepository
import com.example.data.local.SaleWithItems
import com.example.data.preferences.ShopSettings
import com.example.ui.components.AdminPinGateScreen
import com.example.ui.components.TriColorAccentStrip
import com.example.util.MoneyUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ReportsScreen(
    settings: ShopSettings,
    isAdminUnlocked: Boolean,
    selectedDateKey: String,
    salesForDate: List<SaleWithItems>,
    onUnlockAdmin: (String) -> Boolean,
    onLockAdmin: () -> Unit,
    onSelectDateKey: (String) -> Unit,
    onExportCsvSave: () -> Unit,
    onShareCsv: () -> Unit,
    onInspectReceipt: (SaleWithItems) -> Unit,
    modifier: Modifier = Modifier
) {
    if (settings.requireAdminPinForLock && !isAdminUnlocked) {
        AdminPinGateScreen(
            sectionTitle = "Daily Sales & Reports",
            isUsingDefaultPin = settings.isUsingDefaultPin,
            onUnlockAttempt = onUnlockAdmin,
            modifier = modifier
        )
        return
    }

    val totalRevenue = remember(salesForDate) { salesForDate.sumOf { it.sale.totalCents } }
    val totalOrders = salesForDate.size
    val totalItems = remember(salesForDate) { salesForDate.sumOf { it.sale.itemCount } }
    val avgBill = if (totalOrders > 0) totalRevenue / totalOrders else 0L
    val totalDiscounts = remember(salesForDate) { salesForDate.sumOf { it.sale.discountCents } }
    val totalGst = remember(salesForDate) { salesForDate.sumOf { it.sale.taxCents } }
    val cur = settings.currencySymbol

    val cashTotal = remember(salesForDate) {
        salesForDate.filter { it.sale.paymentMethod == "CASH" }.sumOf { it.sale.totalCents }
    }
    val cardTotal = remember(salesForDate) {
        salesForDate.filter { it.sale.paymentMethod == "CARD" }.sumOf { it.sale.totalCents }
    }
    val upiTotal = remember(salesForDate) {
        salesForDate.filter { it.sale.paymentMethod == "UPI" }.sumOf { it.sale.totalCents }
    }

    val topProducts = remember(salesForDate) {
        salesForDate
            .flatMap { it.items }
            .groupBy { it.productName }
            .map { (name, lines) ->
                Triple(name, lines.sumOf { it.quantity }, lines.sumOf { it.lineTotalCents })
            }
            .sortedByDescending { it.second }
            .take(5)
    }

    val todayKey = remember { PosRepository.todayDateKey() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TriColorAccentStrip(height = 4.dp)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sales Report", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Daily sales, GST & CSV export",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (settings.requireAdminPinForLock) {
                    OutlinedButton(
                        onClick = onLockAdmin,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lock")
                    }
                }
            }
        }

        // Date Stepper Bar
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onSelectDateKey(shiftDateKey(selectedDateKey, -1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (selectedDateKey == todayKey) "Today" else MoneyUtils.formatDisplayDate(selectedDateKey),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (selectedDateKey == todayKey) MoneyUtils.formatDisplayDate(selectedDateKey)
                            else "${salesForDate.size} bill${if (salesForDate.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onSelectDateKey(shiftDateKey(selectedDateKey, 1)) },
                        enabled = selectedDateKey < todayKey
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
                    }
                }
            }
        }

        // KPI cards: 2 x 2 so amounts have room on phones
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReportKpiCard(
                        title = "Net sales",
                        value = MoneyUtils.formatMoneyShort(totalRevenue, cur),
                        subtitle = "$totalOrders bill${if (totalOrders == 1) "" else "s"}",
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        title = "GST collected",
                        value = MoneyUtils.formatMoneyShort(totalGst, cur),
                        subtitle = "CGST + SGST",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReportKpiCard(
                        title = "Items sold",
                        value = "$totalItems",
                        subtitle = "Avg bill ${MoneyUtils.formatMoneyShort(avgBill, cur)}",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        title = "Discounts",
                        value = MoneyUtils.formatMoneyShort(totalDiscounts, cur),
                        subtitle = "Given today",
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Payment Split Bar
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Payment Breakdown", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    val safeTotal = totalRevenue.coerceAtLeast(1L).toFloat()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (totalRevenue > 0) {
                            listOf(
                                upiTotal to MaterialTheme.colorScheme.tertiary,
                                cashTotal to MaterialTheme.colorScheme.secondary,
                                cardTotal to MaterialTheme.colorScheme.primary
                            ).filter { it.first > 0 }.forEach { (amount, color) ->
                                Box(
                                    Modifier
                                        .weight(amount / safeTotal)
                                        .fillMaxSize()
                                        .background(color)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PaymentLegendItem("UPI", upiTotal, cur, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                        PaymentLegendItem("Cash", cashTotal, cur, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                        PaymentLegendItem("Card", cardTotal, cur, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    }
                }
            }
        }

        // Export Actions Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Export for accounts / GST filing", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Item-wise CSV with taxable value, CGST & SGST (${salesForDate.size} bills)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportCsvSave,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_csv_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.export_daily_csv), maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = onShareCsv,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_csv_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.share_daily_csv), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Top Selling Products
        if (topProducts.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Top Selling Items", style = MaterialTheme.typography.titleMedium)
                        topProducts.forEachIndexed { idx, (name, qty, rev) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${idx + 1}. $name",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "× $qty",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                                Text(
                                    MoneyUtils.formatMoneyShort(rev, cur),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily Bills Header
        item {
            Text(
                text = "Bills (${salesForDate.size})",
                style = MaterialTheme.typography.titleLarge
            )
        }

        if (salesForDate.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("No bills on this day", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Completed orders from Billing appear here automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(salesForDate, key = { it.sale.id }) { saleWithItems ->
                val sale = saleWithItems.sale
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onInspectReceipt(saleWithItems) }
                        .testTag("sale_receipt_row_${sale.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sale.receiptNumber, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${MoneyUtils.formatTime(sale.timestampMillis)} • ${sale.itemCount} item${if (sale.itemCount == 1) "" else "s"} • ${EscPosReceiptBuilder.paymentLabel(sale.paymentMethod)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (sale.printedViaBt) Icons.Rounded.CheckCircle else Icons.Rounded.Bluetooth,
                                contentDescription = if (sale.printedViaBt) "Printed" else "Tap to print",
                                tint = if (sale.printedViaBt) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = MoneyUtils.formatMoneyShort(sale.totalCents, cur),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportKpiCard(
    title: String,
    value: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.9f)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PaymentLegendItem(
    label: String,
    cents: Long,
    currencySymbol: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            MoneyUtils.formatMoneyShort(cents, currencySymbol),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1
        )
    }
}

private fun shiftDateKey(dateKey: String, deltaDays: Int): String {
    return try {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = fmt.parse(dateKey) ?: return dateKey
        val cal = Calendar.getInstance().apply {
            time = parsed
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        fmt.format(cal.time)
    } catch (_: Exception) {
        dateKey
    }
}
