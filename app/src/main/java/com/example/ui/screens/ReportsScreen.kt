package com.example.ui.screens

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
                Column {
                    Text("Daily Sales Report", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Offline sales ledger & CSV export",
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
                            text = selectedDateKey,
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

        // Tri-Color KPI Summary Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReportKpiCard(
                    title = "Net Revenue",
                    value = MoneyUtils.formatMoney(totalRevenue, settings.currencySymbol),
                    subtitle = "$totalOrders bills",
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.weight(1.2f)
                )
                ReportKpiCard(
                    title = "Items Sold",
                    value = "$totalItems",
                    subtitle = "Avg ${MoneyUtils.formatMoney(avgBill, settings.currencySymbol)}",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.weight(1f)
                )
                ReportKpiCard(
                    title = "Discounts",
                    value = MoneyUtils.formatMoney(totalDiscounts, settings.currencySymbol),
                    subtitle = "Applied",
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.weight(1f)
                )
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
                            if (cashTotal > 0) {
                                Box(
                                    Modifier
                                        .weight(cashTotal / safeTotal)
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.secondary)
                                )
                            }
                            if (cardTotal > 0) {
                                Box(
                                    Modifier
                                        .weight(cardTotal / safeTotal)
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                            if (upiTotal > 0) {
                                Box(
                                    Modifier
                                        .weight(upiTotal / safeTotal)
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PaymentLegendItem("Cash", cashTotal, settings.currencySymbol, MaterialTheme.colorScheme.secondary)
                        PaymentLegendItem("Card", cardTotal, settings.currencySymbol, MaterialTheme.colorScheme.primary)
                        PaymentLegendItem("UPI", upiTotal, settings.currencySymbol, MaterialTheme.colorScheme.tertiary)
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
                    Text("Export Daily Sales Report", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Save or share itemized CSV for $selectedDateKey (${salesForDate.size} receipts)",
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
                            Text(stringResource(R.string.export_daily_csv))
                        }

                        OutlinedButton(
                            onClick = onShareCsv,
                            modifier = Modifier
                                .weight(0.85f)
                                .height(48.dp)
                                .testTag("share_csv_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.share_daily_csv))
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
                                    "${idx + 1}. $name ($qty)",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    MoneyUtils.formatMoney(rev, settings.currencySymbol),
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
                        Text("No sales recorded on $selectedDateKey", style = MaterialTheme.typography.titleSmall)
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
                                "${MoneyUtils.formatTime(sale.timestampMillis)} • ${sale.itemCount} items • ${sale.paymentMethod}",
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
                                text = MoneyUtils.formatMoney(sale.totalCents, settings.currencySymbol),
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
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.9f)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun PaymentLegendItem(
    label: String,
    cents: Long,
    currencySymbol: String,
    color: Color
) {
    Column {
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
            MoneyUtils.formatMoney(cents, currencySymbol),
            style = MaterialTheme.typography.titleSmall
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
