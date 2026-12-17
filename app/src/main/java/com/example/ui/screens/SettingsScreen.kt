package com.example.ui.screens

import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.example.BuildConfig
import com.example.data.preferences.ShopProfileUpdate
import com.example.util.BillCalculator
import com.example.util.MoneyUtils

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ShopSettings
import com.example.data.preferences.ThemeMode
import com.example.printing.BtPrinterDevice
import com.example.ui.components.AdminPinGateScreen
import com.example.ui.components.TriColorAccentStrip

@Composable
fun SettingsScreen(
    settings: ShopSettings,
    isAdminUnlocked: Boolean,
    bondedPrinters: List<BtPrinterDevice>,
    discoveredPrinters: List<BtPrinterDevice>,
    isScanningPrinters: Boolean,
    isPrinting: Boolean,
    onUnlockAdmin: (String) -> Boolean,
    onLockAdmin: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onRefreshPairedPrinters: () -> Unit,
    onStartScanPrinters: () -> Unit,
    onStopScanPrinters: () -> Unit,
    onSelectPrinter: (BtPrinterDevice) -> Unit,
    onClearPrinter: () -> Unit,
    onPrinterConfigChange: (paperWidthMm: Int, autoPrint: Boolean) -> Unit,
    onPrinterCharsPerLineChange: (Int) -> Unit,
    onTestPrint: () -> Unit,
    onSaveShopProfile: (ShopProfileUpdate) -> Unit,
    onRequirePinToggle: (Boolean) -> Unit,
    onChangeAdminPin: (currentPin: String, newPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    if (settings.requireAdminPinForLock && !isAdminUnlocked) {
        AdminPinGateScreen(
            sectionTitle = "Shop & Printer Settings",
            isUsingDefaultPin = settings.isUsingDefaultPin,
            onUnlockAttempt = onUnlockAdmin,
            modifier = modifier
        )
        return
    }

    var shopName by remember(settings.shopName) { mutableStateOf(settings.shopName) }
    var shopAddress by remember(settings.shopAddress) { mutableStateOf(settings.shopAddress) }
    var shopPhone by remember(settings.shopPhone) { mutableStateOf(settings.shopPhone) }
    var receiptFooter by remember(settings.receiptFooter) { mutableStateOf(settings.receiptFooter) }
    var currencySymbol by remember(settings.currencySymbol) { mutableStateOf(settings.currencySymbol) }
    var taxRateText by remember(settings.taxRatePercent) { mutableStateOf(MoneyUtils.formatPercent(settings.taxRatePercent)) }
    var gstin by remember(settings.gstin) { mutableStateOf(settings.gstin) }
    var pricesIncludeGst by remember(settings.pricesIncludeGst) { mutableStateOf(settings.pricesIncludeGst) }
    var roundOffTotal by remember(settings.roundOffTotal) { mutableStateOf(settings.roundOffTotal) }
    val gstinValid = gstin.isBlank() || GSTIN_REGEX.matches(gstin)
    val taxRateValue = taxRateText.toDoubleOrNull()
    val taxRateValid = taxRateText.isBlank() || (taxRateValue != null && taxRateValue in 0.0..40.0)

    var showChangePinDialog by remember { mutableStateOf(false) }

    val combinedPrinters = remember(bondedPrinters, discoveredPrinters) {
        val seen = linkedMapOf<String, BtPrinterDevice>()
        bondedPrinters.forEach { seen[it.address] = it }
        discoveredPrinters.forEach { if (!seen.containsKey(it.address)) seen[it.address] = it }
        seen.values.toList()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    Text("Settings", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Shop, GST, printer & security",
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

        // Theme / Dark Mode Card
        item {
            SettingsCard(title = "Appearance") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf(
                        Triple(ThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
                        Triple(ThemeMode.DARK, "Dark", Icons.Rounded.DarkMode),
                        Triple(ThemeMode.SYSTEM, "Auto", Icons.Rounded.SettingsBrightness)
                    )
                    modes.forEach { (mode, label, icon) ->
                        ChoiceTile(
                            label = label,
                            icon = icon,
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            modifier = Modifier.weight(1f).testTag("theme_mode_${mode.name}")
                        )
                    }
                }
            }
        }

        // Bluetooth Thermal Printer Card
        item {
            SettingsCard(title = "Bluetooth Receipt Printer") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (settings.printerAddress.isNotBlank())
                        MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (settings.printerAddress.isNotBlank()) settings.printerName
                                    else "No printer selected",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (settings.printerAddress.isNotBlank()) settings.printerAddress
                                    else "Tap Scan, or pair it in phone Bluetooth settings",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (settings.printerAddress.isNotBlank()) {
                            TextButton(onClick = onClearPrinter) {
                                Text("Clear", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text("Paper width", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChoiceTile(
                        label = "58 mm · 2\"",
                        selected = settings.printerPaperWidthMm == 58,
                        onClick = { onPrinterConfigChange(58, settings.autoPrintReceipt) },
                        modifier = Modifier.weight(1f)
                    )
                    ChoiceTile(
                        label = "80 mm · 3\"",
                        selected = settings.printerPaperWidthMm == 80,
                        onClick = { onPrinterConfigChange(80, settings.autoPrintReceipt) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))

                Text("Characters per line", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Lines wrapping or not reaching the edge? Print a test page and pick the number that fits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "Auto", 32 to "32", 42 to "42", 48 to "48").forEach { (chars, label) ->
                        ChoiceTile(
                            label = label,
                            selected = settings.printerCharsPerLine == chars,
                            onClick = { onPrinterCharsPerLineChange(chars) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Auto-print after billing", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Print the receipt as soon as a bill is completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoPrintReceipt,
                        onCheckedChange = { checked ->
                            onPrinterConfigChange(settings.printerPaperWidthMm, checked)
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Two equal buttons on one row, test print full width below:
                // three buttons side by side don't fit on a phone.
                val compactPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRefreshPairedPrinters,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = compactPadding
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paired list", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            if (isScanningPrinters) onStopScanPrinters() else onStartScanPrinters()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = compactPadding
                    ) {
                        if (isScanningPrinters) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("Stop scan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = onTestPrint,
                    enabled = !isPrinting && settings.printerAddress.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("test_print_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = compactPadding,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (settings.printerAddress.isNotBlank()) "Print test page" else "Select a printer to test",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (combinedPrinters.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                    Text("Available Bluetooth Devices", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        combinedPrinters.forEach { device ->
                            val isSelected = device.address == settings.printerAddress
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectPrinter(device) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            device.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${device.address} • ${if (device.isBonded) "Paired" else "Discovered"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Shop details
        item {
            SettingsCard(title = "Shop Details (printed on bill)") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = shopName,
                        onValueChange = { shopName = it.take(40) },
                        label = { Text("Shop name") },
                        leadingIcon = { Icon(Icons.Rounded.Storefront, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = shopAddress,
                        onValueChange = { shopAddress = it.take(120) },
                        label = { Text("Address") },
                        placeholder = { Text("Shop no, street, city, PIN code") },
                        minLines = 1,
                        maxLines = 3,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = shopPhone,
                        onValueChange = { shopPhone = it.filter { c -> c.isDigit() || c in "+ -" }.take(20) },
                        label = { Text("Phone number") },
                        placeholder = { Text("+91 98765 43210") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = receiptFooter,
                        onValueChange = { receiptFooter = it.take(80) },
                        label = { Text("Bill footer message") },
                        placeholder = { Text("Thank you! Please visit again.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // GST & billing
        item {
            SettingsCard(title = "GST & Billing") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = { gstin = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(15) },
                        label = { Text("GSTIN (optional)") },
                        placeholder = { Text("e.g. 29ABCDE1234F1Z5") },
                        singleLine = true,
                        isError = !gstinValid,
                        supportingText = {
                            Text(
                                if (!gstinValid) "GSTIN must be 15 characters, e.g. 29ABCDE1234F1Z5"
                                else if (gstin.isBlank()) "Leave blank if not GST registered. Bill prints as \"BILL\"."
                                else "Bills will print as \"TAX INVOICE\" with this GSTIN."
                            )
                        },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("GST rate", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.0, 5.0, 18.0, 40.0).forEach { rate ->
                            ChoiceTile(
                                label = "${MoneyUtils.formatPercent(rate)}%",
                                selected = taxRateValue == rate,
                                onClick = { taxRateText = MoneyUtils.formatPercent(rate) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = taxRateText,
                        onValueChange = { taxRateText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        label = { Text("Other rate %") },
                        isError = !taxRateValid,
                        supportingText = {
                            Text(
                                if (!taxRateValid) "Enter a rate between 0 and 40"
                                else "Split equally as CGST + SGST on the bill"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    SettingSwitchRow(
                        title = "Item prices include GST",
                        subtitle = if (pricesIncludeGst) "MRP style: customer pays the listed price"
                        else "GST is added on top of the listed price",
                        checked = pricesIncludeGst,
                        onCheckedChange = { pricesIncludeGst = it }
                    )
                    SettingSwitchRow(
                        title = "Round off total to nearest ${settings.currencySymbol}1",
                        subtitle = "Avoids paise in the final amount",
                        checked = roundOffTotal,
                        onCheckedChange = { roundOffTotal = it }
                    )

                    // Live example so the owner can see the effect of the settings.
                    val example = BillCalculator.compute(
                        subtotalCents = 10000L,
                        discountCents = 0L,
                        gstRatePercent = taxRateValue ?: 0.0,
                        gstInclusive = pricesIncludeGst,
                        roundOffToRupee = roundOffTotal
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = "Example: item priced ${MoneyUtils.formatMoneyShort(10000L, settings.currencySymbol)} → " +
                                "customer pays ${MoneyUtils.formatMoney(example.totalCents, settings.currencySymbol)}" +
                                if (example.gstCents > 0) " (GST ${MoneyUtils.formatMoney(example.gstCents, settings.currencySymbol)})" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        )
                    }

                    Button(
                        onClick = {
                            onSaveShopProfile(
                                ShopProfileUpdate(
                                    shopName = shopName,
                                    shopAddress = shopAddress,
                                    shopPhone = shopPhone,
                                    receiptFooter = receiptFooter,
                                    currencySymbol = currencySymbol,
                                    taxRatePercent = taxRateValue ?: 0.0,
                                    gstin = gstin,
                                    pricesIncludeGst = pricesIncludeGst,
                                    roundOffTotal = roundOffTotal
                                )
                            )
                        },
                        enabled = gstinValid && taxRateValid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_shop_profile_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Shop & GST Details")
                    }
                }
            }
        }

        // Admin Security Card
        item {
            SettingsCard(title = "Admin PIN") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Require admin PIN", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Staff can bill, but Inventory, Reports & Settings need the PIN",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.requireAdminPinForLock,
                        onCheckedChange = onRequirePinToggle
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showChangePinDialog = true },
                        modifier = Modifier.weight(1f).testTag("change_admin_pin_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Change PIN", maxLines = 1)
                    }
                    if (settings.requireAdminPinForLock) {
                        Button(
                            onClick = onLockAdmin,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lock now", maxLines = 1)
                        }
                    }
                }
            }
        }
    
        item {
            Text(
                text = "ZestPOS v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
        }
    }

    if (showChangePinDialog) {
        ChangeAdminPinDialog(
            onDismiss = { showChangePinDialog = false },
            onSubmit = { currentPin, newPin, onError ->
                onChangeAdminPin(currentPin, newPin) { success, msg ->
                    if (success) {
                        showChangePinDialog = false
                    } else {
                        onError(msg)
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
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
private fun ChangeAdminPinDialog(
    onDismiss: () -> Unit,
    onSubmit: (currentPin: String, newPin: String, onError: (String) -> Unit) -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Admin PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { currentPin = it.filter { c -> c.isDigit() }; errorMsg = null },
                    label = { Text("Current PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(8); errorMsg = null },
                    label = { Text("New PIN (4-8 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter { c -> c.isDigit() }.take(8); errorMsg = null },
                    label = { Text("Confirm New PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPin.length < 4) {
                        errorMsg = "New PIN must be at least 4 digits."
                        return@Button
                    }
                    if (newPin != confirmPin) {
                        errorMsg = "New PINs do not match."
                        return@Button
                    }
                    onSubmit(currentPin, newPin) { err -> errorMsg = err }
                }
            ) {
                Text("Update PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/** Format: 2-digit state code, 10-char PAN, entity number, 'Z', checksum. */
private val GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$")

@Composable
private fun ChoiceTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
