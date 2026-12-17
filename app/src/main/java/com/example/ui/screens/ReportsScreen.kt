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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PosRepository
import com.example.data.local.SaleWithItems
import com.example.data.preferences.ShopSettings
import com.example.printing.EscPosReceiptBuilder
import com.example.ui.components.AdminPinGateScreen
import com.example.ui.components.TriColorAccentStrip
import com.example.util.MoneyUtils
import com.example.util.ReportPeriod
import com.example.util.ReportRange
import com.example.util.ReportRanges
import java.util.Calendar

/** Max bills listed on screen for long periods; the CSV always has all of them. */
private const val MAX_BILLS_LISTED = 50

private data class ItemSales(val name: String, val qty: Int, val revenueCents: Long)
private data class GstSlabRow(
    val ratePercent: Double,
    val bills: Int,
    val taxableCents: Long,
    val cgstCents: Long,
    val sgstCents: Long
)
private data class ChartBar(val label: String, val valueCents: Long, val caption: String)

@Composable
fun ReportsScreen(
    settings: ShopSettings,
    isAdminUnlocked: Boolean,
    range: ReportRange,
    sales: List<SaleWithItems>,
    onUnlockAdmin: (String) -> Boolean,
    onLockAdmin: () -> Unit,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onShiftPeriod: (Int) -> Unit,
    onGoToToday: () -> Unit,
    onExportCsvSave: () -> Unit,
    onShareCsv: () -> Unit,
    onInspectReceipt: (SaleWithItems) -> Unit,
    modifier: Modifier = Modifier
) {
    if (settings.requireAdminPinForLock && !isAdminUnlocked) {
        AdminPinGateScreen(
            sectionTitle = "Sales Reports",
            isUsingDefaultPin = settings.isUsingDefaultPin,
            onUnlockAttempt = onUnlockAdmin,
            modifier = modifier
        )
        return
    }

    val cur = settings.currencySymbol
    val todayKey = remember { PosRepository.todayDateKey() }
    val isCurrentPeriod = range.containsToday(todayKey)

    // Only completed bills count towards sales; cancelled ones are listed separately.
    val completed = remember(sales) { sales.filterNot { it.sale.isCancelled } }
    val cancelled = remember(sales) { sales.filter { it.sale.isCancelled } }

    val totalRevenue = completed.sumOf { it.sale.totalCents }
    val totalOrders = completed.size
    val totalItems = completed.sumOf { it.sale.itemCount }
    val avgBill = if (totalOrders > 0) totalRevenue / totalOrders else 0L
    val totalDiscounts = completed.sumOf { it.sale.discountCents }
    val totalGst = completed.sumOf { it.sale.taxCents }
    val refundedCents = cancelled.sumOf { it.sale.totalCents }

    val upiTotal = completed.filter { it.sale.paymentMethod == "UPI" }.sumOf { it.sale.totalCents }
    val cashTotal = completed.filter { it.sale.paymentMethod == "CASH" }.sumOf { it.sale.totalCents }
    val cardTotal = completed.filter { it.sale.paymentMethod == "CARD" }.sumOf { it.sale.totalCents }

    val topItems = remember(completed) {
        completed.flatMap { it.items }
            .groupBy { it.productName }
            .map { (name, lines) -> ItemSales(name, lines.sumOf { it.quantity }, lines.sumOf { it.lineTotalCents }) }
            .sortedByDescending { it.revenueCents }
            .take(5)
    }
    val categorySales = remember(completed) {
        completed.flatMap { it.items }
            .groupBy { it.categoryName.ifBlank { "Uncategorized" } }
            .map { (name, lines) -> ItemSales(name, lines.sumOf { it.quantity }, lines.sumOf { it.lineTotalCents }) }
            .sortedByDescending { it.revenueCents }
    }
    val gstSlabs = remember(completed) {
        completed.filter { it.sale.taxCents > 0 }
            .groupBy { it.sale.gstRatePercent }
            .map { (rate, bills) ->
                GstSlabRow(
                    ratePercent = rate,
                    bills = bills.size,
                    taxableCents = bills.sumOf { it.sale.taxableValueCents },
                    cgstCents = bills.sumOf { it.sale.cgstCents },
                    sgstCents = bills.sumOf { it.sale.sgstCents }
                )
            }
            .sortedBy { it.ratePercent }
    }
    val chartBars = remember(completed, range) { buildChartBars(range, completed, cur) }
    val chartHighlight = remember(completed, range) { buildChartHighlight(range, completed, cur) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            TriColorAccentStrip(height = 4.dp)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sales Report", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Sales, GST, trends & CSV export",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (settings.requireAdminPinForLock) {
                    OutlinedButton(onClick = onLockAdmin, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lock")
                    }
                }
            }
        }

        // Period selector + navigator
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportPeriod.values().forEach { period ->
                        val selected = range.period == period
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectPeriod(period) }
                                .testTag("report_period_${period.name}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (selected) MaterialTheme.colorScheme.onSecondary
                            else MaterialTheme.colorScheme.onSurface,
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(period.label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onShiftPeriod(-1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous")
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !isCurrentPeriod, onClick = onGoToToday),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = currentPeriodTitle(range, isCurrentPeriod, todayKey),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1
                            )
                            Text(
                                text = if (isCurrentPeriod) range.label else "${range.label} • tap for today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onShiftPeriod(1) }, enabled = !isCurrentPeriod) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next")
                        }
                    }
                }
            }
        }

        // KPI cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        subtitle = "Given",
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (cancelled.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${cancelled.size} bill${if (cancelled.size == 1) "" else "s"} cancelled",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${MoneyUtils.formatMoneyShort(refundedCents, cur)} refunded",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        // Trend chart
        if (chartBars.any { it.valueCents > 0 }) {
            item {
                ReportSection(title = if (range.isSingleDay) "Sales by hour" else "Daily sales") {
                    SalesBarChart(bars = chartBars)
                    if (chartHighlight != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            chartHighlight,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Payment split
        item {
            ReportSection(title = "Payment modes") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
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
                                    .weight(amount.toFloat() / totalRevenue.toFloat())
                                    .fillMaxHeight()
                                    .background(color)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    PaymentLegendItem("UPI", upiTotal, cur, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    PaymentLegendItem("Cash", cashTotal, cur, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    PaymentLegendItem("Card", cardTotal, cur, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
            }
        }

        // Category-wise sales
        if (categorySales.isNotEmpty()) {
            item {
                ReportSection(title = "Sales by category") {
                    val maxCat = categorySales.maxOf { it.revenueCents }.coerceAtLeast(1L)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        categorySales.forEach { cat ->
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        cat.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        "${cat.qty} sold",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    )
                                    Text(
                                        MoneyUtils.formatMoneyShort(cat.revenueCents, cur),
                                        style = MaterialTheme.typography.titleSmall,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.widthIn(min = 72.dp)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(cat.revenueCents.toFloat() / maxCat.toFloat())
                                            .fillMaxHeight()
                                            .background(MaterialTheme.colorScheme.secondary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top items
        if (topItems.isNotEmpty()) {
            item {
                ReportSection(title = "Top selling items") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        topItems.forEachIndexed { idx, item ->
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${idx + 1}. ${item.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "× ${item.qty}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                )
                                Text(
                                    MoneyUtils.formatMoneyShort(item.revenueCents, cur),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.widthIn(min = 72.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // GST summary by rate (for filing)
        if (gstSlabs.isNotEmpty()) {
            item {
                ReportSection(title = "GST summary") {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        GstCell("Rate", Modifier.weight(0.8f), header = true, alignEnd = false)
                        GstCell("Taxable", Modifier.weight(1.2f), header = true)
                        GstCell("CGST", Modifier.weight(1f), header = true)
                        GstCell("SGST", Modifier.weight(1f), header = true)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    gstSlabs.forEach { slab ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            GstCell("${MoneyUtils.formatPercent(slab.ratePercent)}%", Modifier.weight(0.8f), alignEnd = false)
                            GstCell(MoneyUtils.formatMoneyShort(slab.taxableCents, cur), Modifier.weight(1.2f))
                            GstCell(MoneyUtils.formatMoneyShort(slab.cgstCents, cur), Modifier.weight(1f))
                            GstCell(MoneyUtils.formatMoneyShort(slab.sgstCents, cur), Modifier.weight(1f))
                        }
                    }
                    if (gstSlabs.size > 1) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            GstCell("Total", Modifier.weight(0.8f), header = true, alignEnd = false)
                            GstCell(MoneyUtils.formatMoneyShort(gstSlabs.sumOf { it.taxableCents }, cur), Modifier.weight(1.2f), header = true)
                            GstCell(MoneyUtils.formatMoneyShort(gstSlabs.sumOf { it.cgstCents }, cur), Modifier.weight(1f), header = true)
                            GstCell(MoneyUtils.formatMoneyShort(gstSlabs.sumOf { it.sgstCents }, cur), Modifier.weight(1f), header = true)
                        }
                    }
                }
            }
        }

        // Export
        item {
            ReportSection(title = "Export for accounts / GST filing") {
                Text(
                    "Item-wise CSV for ${range.label}: taxable value, CGST, SGST and cancelled bills (${sales.size} bills)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onExportCsvSave,
                        enabled = sales.isNotEmpty(),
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
                        enabled = sales.isNotEmpty(),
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

        // Bills list
        item {
            Text(
                text = "Bills (${sales.size})",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Tap a bill to reprint, share or cancel it",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (sales.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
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
                        Text("No bills in this period", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Completed bills from Billing appear here automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            val listed = sales.take(MAX_BILLS_LISTED)
            items(listed, key = { it.sale.id }) { saleWithItems ->
                BillRow(
                    saleWithItems = saleWithItems,
                    currencySymbol = cur,
                    showDate = !range.isSingleDay,
                    onClick = { onInspectReceipt(saleWithItems) }
                )
            }
            if (sales.size > listed.size) {
                item {
                    Text(
                        "Showing latest ${listed.size} of ${sales.size} bills. Export CSV to see all.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun currentPeriodTitle(range: ReportRange, isCurrent: Boolean, todayKey: String): String {
    if (!isCurrent) {
        return when (range.period) {
            ReportPeriod.DAY -> MoneyUtils.formatDisplayDate(range.startKey)
            ReportPeriod.WEEK -> "Week"
            ReportPeriod.MONTH -> range.label
        }
    }
    return when (range.period) {
        ReportPeriod.DAY -> if (range.startKey == todayKey) "Today" else MoneyUtils.formatDisplayDate(range.startKey)
        ReportPeriod.WEEK -> "This week"
        ReportPeriod.MONTH -> "This month"
    }
}

/** Day: sales per hour (only the hours the shop was active). Week/Month: sales per day. */
private fun buildChartBars(range: ReportRange, sales: List<SaleWithItems>, cur: String): List<ChartBar> {
    if (range.isSingleDay) {
        if (sales.isEmpty()) return emptyList()
        val byHour = sales.groupBy {
            Calendar.getInstance().apply { timeInMillis = it.sale.timestampMillis }.get(Calendar.HOUR_OF_DAY)
        }
        val first = (byHour.keys.minOrNull() ?: 9).coerceAtMost(9)
        val last = (byHour.keys.maxOrNull() ?: 21).coerceAtLeast(21)
        return (first..last).map { hour ->
            val total = byHour[hour].orEmpty().sumOf { it.sale.totalCents }
            val label = if (hour % 3 == 0) hourLabel(hour) else ""
            ChartBar(label, total, "${hourLabel(hour)}: ${MoneyUtils.formatMoneyShort(total, cur)}")
        }
    }
    val byDay = sales.groupBy { it.sale.dateKey }
    return range.dayKeys.mapIndexed { index, key ->
        val total = byDay[key].orEmpty().sumOf { it.sale.totalCents }
        val label = when (range.period) {
            ReportPeriod.WEEK -> ReportRanges.shortWeekday(key).take(2)
            else -> if (index == 0 || (index + 1) % 5 == 0) ReportRanges.dayOfMonth(key) else ""
        }
        ChartBar(label, total, key)
    }
}

private fun buildChartHighlight(range: ReportRange, sales: List<SaleWithItems>, cur: String): String? {
    if (sales.isEmpty()) return null
    return if (range.isSingleDay) {
        val best = sales.groupBy {
            Calendar.getInstance().apply { timeInMillis = it.sale.timestampMillis }.get(Calendar.HOUR_OF_DAY)
        }.maxByOrNull { (_, bills) -> bills.sumOf { it.sale.totalCents } } ?: return null
        "Busiest hour: ${hourLabel(best.key)}–${hourLabel((best.key + 1) % 24)} • ${best.value.size} bills • " +
            MoneyUtils.formatMoneyShort(best.value.sumOf { it.sale.totalCents }, cur)
    } else {
        val byDay = sales.groupBy { it.sale.dateKey }
        val best = byDay.maxByOrNull { (_, bills) -> bills.sumOf { it.sale.totalCents } } ?: return null
        val activeDays = byDay.size.coerceAtLeast(1)
        val avgPerDay = sales.sumOf { it.sale.totalCents } / activeDays
        "Best day: ${MoneyUtils.formatDisplayDate(best.key)} • " +
            "${MoneyUtils.formatMoneyShort(best.value.sumOf { it.sale.totalCents }, cur)}\n" +
            "Average per open day: ${MoneyUtils.formatMoneyShort(avgPerDay, cur)} ($activeDays days with sales)"
    }
}

private fun hourLabel(hour: Int): String {
    val h12 = if (hour % 12 == 0) 12 else hour % 12
    return "$h12${if (hour < 12) "am" else "pm"}"
}

@Composable
private fun SalesBarChart(bars: List<ChartBar>) {
    val max = bars.maxOfOrNull { it.valueCents }?.coerceAtLeast(1L) ?: 1L
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEach { bar ->
                val fraction = (bar.valueCents.toFloat() / max.toFloat()).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(if (bar.valueCents > 0) fraction.coerceAtLeast(0.03f) else 0.015f)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(
                            if (bar.valueCents > 0) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            bars.forEach { bar ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        bar.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun BillRow(
    saleWithItems: SaleWithItems,
    currencySymbol: String,
    showDate: Boolean,
    onClick: () -> Unit
) {
    val sale = saleWithItems.sale
    val when_ = if (showDate) MoneyUtils.formatDateTime(sale.timestampMillis) else MoneyUtils.formatTime(sale.timestampMillis)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("sale_receipt_row_${sale.id}"),
        shape = RoundedCornerShape(16.dp),
        color = if (sale.isCancelled) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (sale.isCancelled) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(sale.receiptNumber, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    if (sale.isCancelled) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(
                                "Cancelled",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    "$when_ • ${sale.itemCount} item${if (sale.itemCount == 1) "" else "s"} • ${EscPosReceiptBuilder.paymentLabel(sale.paymentMethod)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            if (!sale.isCancelled) {
                Icon(
                    imageVector = if (sale.printedViaBt) Icons.Rounded.CheckCircle else Icons.Rounded.Bluetooth,
                    contentDescription = if (sale.printedViaBt) "Printed" else "Not printed",
                    tint = if (sale.printedViaBt) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = MoneyUtils.formatMoneyShort(sale.totalCents, currencySymbol),
                style = MaterialTheme.typography.titleMedium,
                color = if (sale.isCancelled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                textDecoration = if (sale.isCancelled) TextDecoration.LineThrough else null,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ReportSection(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun GstCell(text: String, modifier: Modifier, header: Boolean = false, alignEnd: Boolean = true) {
    Text(
        text = text,
        style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
        fontWeight = if (header) FontWeight.SemiBold else null,
        color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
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
    Surface(modifier = modifier, shape = RoundedCornerShape(18.dp), color = containerColor) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = contentColor.copy(alpha = 0.9f))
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
        Text(MoneyUtils.formatMoneyShort(cents, currencySymbol), style = MaterialTheme.typography.titleSmall, maxLines = 1)
    }
}
