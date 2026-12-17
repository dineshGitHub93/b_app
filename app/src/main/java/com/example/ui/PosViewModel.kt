package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CartLine
import com.example.data.PosRepository
import com.example.data.local.CategoryEntity
import com.example.data.local.PosDatabase
import com.example.data.local.ProductEntity
import com.example.data.local.SaleWithItems
import com.example.data.local.StockAdjustmentEntity
import com.example.data.preferences.ShopPreferencesRepository
import com.example.data.preferences.ShopProfileUpdate
import com.example.data.preferences.ShopSettings
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.sha256
import com.example.export.CsvReportExporter
import com.example.printing.BluetoothPrinterManager
import com.example.printing.BtPrinterDevice
import com.example.printing.EscPosReceiptBuilder
import com.example.printing.PrintResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import com.example.util.MoneyUtils
import com.example.util.ReportPeriod
import com.example.util.ReportRange
import com.example.util.ReportRanges
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PosViewModel(application: Application) : AndroidViewModel(application) {

    private val database = PosDatabase.getInstance(application)
    private val repository = PosRepository(database.posDao())
    private val preferences = ShopPreferencesRepository(application)
    val printerManager = BluetoothPrinterManager(application)

    val settings: StateFlow<ShopSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ShopSettings()
    )

    val categories: StateFlow<List<CategoryEntity>> = repository.categories.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activeProducts: StateFlow<List<ProductEntity>> = repository.activeProducts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allProducts: StateFlow<List<ProductEntity>> = repository.allProducts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentAdjustments: StateFlow<List<StockAdjustmentEntity>> =
        repository.recentStockAdjustments.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Reports: a period (day/week/month) and an anchor date inside it.
    private val _reportPeriod = MutableStateFlow(ReportPeriod.DAY)
    private val _reportAnchorKey = MutableStateFlow(PosRepository.todayDateKey())

    val reportRange: StateFlow<ReportRange> = combine(_reportPeriod, _reportAnchorKey) { period, anchor ->
        ReportRanges.compute(period, anchor)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ReportRanges.compute(ReportPeriod.DAY, PosRepository.todayDateKey())
    )

    /** All bills in the report range, including cancelled ones (shown struck through). */
    val reportSales: StateFlow<List<SaleWithItems>> = reportRange
        .flatMapLatest { range -> repository.observeSalesInRange(range.startKey, range.endKey) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    /** Today's completed (not cancelled) bills, for the Billing header. */
    val todaySales: StateFlow<List<SaleWithItems>> =
        repository.observeSalesForDate(PosRepository.todayDateKey())
            .map { list -> list.filterNot { it.sale.isCancelled } }
            .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _cartQuantities = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val cartQuantities: StateFlow<Map<Long, Int>> = _cartQuantities.asStateFlow()

    val cartLines: StateFlow<List<CartLine>> = combine(
        _cartQuantities,
        activeProducts
    ) { quantities, products ->
        val byId = products.associateBy { it.id }
        quantities.mapNotNull { (productId, qty) ->
            val p = byId[productId]
            if (p != null && qty > 0) CartLine(p, qty) else null
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _selectedCategoryId = MutableStateFlow<Long?>(null)
    val selectedCategoryId: StateFlow<Long?> = _selectedCategoryId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _activeReceiptSale = MutableStateFlow<SaleWithItems?>(null)
    val activeReceiptSale: StateFlow<SaleWithItems?> = _activeReceiptSale.asStateFlow()

    private val _isPrinting = MutableStateFlow(false)
    val isPrinting: StateFlow<Boolean> = _isPrinting.asStateFlow()

    private val _bondedPrinters = MutableStateFlow<List<BtPrinterDevice>>(emptyList())
    val bondedPrinters: StateFlow<List<BtPrinterDevice>> = _bondedPrinters.asStateFlow()

    val discoveredPrinters: StateFlow<List<BtPrinterDevice>> = printerManager.discoveredDevices
    val isScanningPrinters: StateFlow<Boolean> = printerManager.isScanning

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    private val _requestBluetoothPermissionEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val requestBluetoothPermissionEvent: SharedFlow<Unit> =
        _requestBluetoothPermissionEvent.asSharedFlow()

    init {
        refreshBondedPrinters()
    }

    fun selectCategory(categoryId: Long?) {
        _selectedCategoryId.value = categoryId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun addToCart(product: ProductEntity) {
        if (product.isOutOfStock) {
            emitMessage("${product.name} is out of stock. Restock in Inventory.")
            return
        }
        val currentMap = _cartQuantities.value.toMutableMap()
        val existingQty = currentMap[product.id] ?: 0
        if (product.trackStock && existingQty >= product.stockQty) {
            emitMessage("Only ${product.stockQty} ${product.unitLabel} left in stock.")
            return
        }
        currentMap[product.id] = existingQty + 1
        _cartQuantities.value = currentMap
    }

    fun decrementFromCart(productId: Long) {
        val currentMap = _cartQuantities.value.toMutableMap()
        val existingQty = currentMap[productId] ?: return
        if (existingQty <= 1) {
            currentMap.remove(productId)
        } else {
            currentMap[productId] = existingQty - 1
        }
        _cartQuantities.value = currentMap
    }

    fun removeFromCart(productId: Long) {
        val currentMap = _cartQuantities.value.toMutableMap()
        currentMap.remove(productId)
        _cartQuantities.value = currentMap
    }

    fun clearCart() {
        _cartQuantities.value = emptyMap()
    }

    fun completeCheckout(
        paymentMethod: String,
        discountCents: Long,
        amountTenderedCents: Long
    ) {
        val lines = cartLines.value
        if (lines.isEmpty()) return

        viewModelScope.launch {
            val catMap = categories.value.associate { it.id to it.name }
            val currentSettings = settings.value
            val saleWithItems = repository.checkoutCart(
                cartLines = lines,
                categoryNamesById = catMap,
                discountCents = discountCents,
                taxRatePercent = currentSettings.taxRatePercent,
                pricesIncludeGst = currentSettings.pricesIncludeGst,
                roundOffTotal = currentSettings.roundOffTotal,
                paymentMethod = paymentMethod,
                amountTenderedCents = amountTenderedCents
            )
            _cartQuantities.value = emptyMap()
            _activeReceiptSale.value = saleWithItems

            if (currentSettings.autoPrintReceipt && currentSettings.printerAddress.isNotBlank()) {
                printSaleReceipt(saleWithItems)
            }
        }
    }

    fun showReceiptPreview(saleWithItems: SaleWithItems) {
        _activeReceiptSale.value = saleWithItems
    }

    fun dismissReceiptPreview() {
        _activeReceiptSale.value = null
    }

    fun printSaleReceipt(saleWithItems: SaleWithItems) {
        val currentSettings = settings.value
        if (currentSettings.printerAddress.isBlank()) {
            emitMessage("No Bluetooth thermal printer selected. Configure in Settings.")
            return
        }
        if (!printerManager.hasBluetoothPermissions()) {
            _requestBluetoothPermissionEvent.tryEmit(Unit)
            return
        }
        viewModelScope.launch {
            _isPrinting.value = true
            val bytes = EscPosReceiptBuilder.buildEscPosBytes(saleWithItems, currentSettings)
            val result = printerManager.sendBytes(currentSettings.printerAddress, bytes)
            _isPrinting.value = false
            when (result) {
                PrintResult.Success -> {
                    repository.markSalePrinted(saleWithItems.sale.id)
                    if (_activeReceiptSale.value?.sale?.id == saleWithItems.sale.id) {
                        _activeReceiptSale.value = saleWithItems.copy(
                            sale = saleWithItems.sale.copy(printedViaBt = true)
                        )
                    }
                    emitMessage("Receipt ${saleWithItems.sale.receiptNumber} sent to printer.")
                }
                PrintResult.PermissionRequired -> {
                    _requestBluetoothPermissionEvent.tryEmit(Unit)
                }
                PrintResult.NoBluetoothHardware -> {
                    emitMessage("No Bluetooth adapter available on this device.")
                }
                PrintResult.BluetoothDisabled -> {
                    emitMessage("Turn on Bluetooth to print to thermal printer.")
                }
                PrintResult.PrinterNotSelected -> {
                    emitMessage("Select a paired thermal printer in Settings first.")
                }
                is PrintResult.Error -> {
                    emitMessage("Print failed: ${result.message}")
                }
            }
        }
    }

    fun printTestReceipt() {
        val currentSettings = settings.value
        if (currentSettings.printerAddress.isBlank()) {
            emitMessage("Select a thermal printer first.")
            return
        }
        if (!printerManager.hasBluetoothPermissions()) {
            _requestBluetoothPermissionEvent.tryEmit(Unit)
            return
        }
        viewModelScope.launch {
            _isPrinting.value = true
            val bytes = EscPosReceiptBuilder.buildTestTicketBytes(currentSettings)
            val result = printerManager.sendBytes(currentSettings.printerAddress, bytes)
            _isPrinting.value = false
            when (result) {
                PrintResult.Success -> emitMessage("Test receipt printed to ${currentSettings.printerName}!")
                PrintResult.PermissionRequired -> _requestBluetoothPermissionEvent.tryEmit(Unit)
                PrintResult.NoBluetoothHardware -> emitMessage("No Bluetooth hardware on this device.")
                PrintResult.BluetoothDisabled -> emitMessage("Enable Bluetooth to test printer.")
                PrintResult.PrinterNotSelected -> emitMessage("Select a printer first.")
                is PrintResult.Error -> emitMessage("Test print failed: ${result.message}")
            }
        }
    }

    fun refreshBondedPrinters() {
        _bondedPrinters.value = printerManager.getBondedPrinters()
    }

    fun startPrinterScan() {
        if (!printerManager.hasBluetoothPermissions()) {
            _requestBluetoothPermissionEvent.tryEmit(Unit)
            return
        }
        if (!printerManager.isBluetoothSupported()) {
            emitMessage("Bluetooth is not supported on this device.")
            return
        }
        if (!printerManager.isBluetoothEnabled()) {
            emitMessage("Please turn on Bluetooth in Android Settings first.")
            return
        }
        printerManager.startDiscovery()
    }

    fun stopPrinterScan() {
        printerManager.stopDiscovery()
    }

    fun selectPrinter(device: BtPrinterDevice) {
        viewModelScope.launch {
            preferences.setPrinterDevice(device.name, device.address)
            emitMessage("Selected printer: ${device.name}")
        }
    }

    fun clearSelectedPrinter() {
        viewModelScope.launch {
            preferences.clearPrinterDevice()
            emitMessage("Printer cleared.")
        }
    }

    fun setPrinterConfig(paperWidthMm: Int, autoPrint: Boolean) {
        viewModelScope.launch {
            preferences.setPrinterConfig(paperWidthMm, autoPrint)
        }
    }

    fun setPrinterCharsPerLine(chars: Int) {
        viewModelScope.launch {
            preferences.setPrinterCharsPerLine(chars)
        }
    }

    fun unlockAdmin(pinAttempt: String): Boolean {
        val valid = sha256(pinAttempt) == settings.value.adminPinHash
        if (valid) {
            _isAdminUnlocked.value = true
        }
        return valid
    }

    fun lockAdmin() {
        _isAdminUnlocked.value = false
    }

    fun changeAdminPin(currentPin: String, newPin: String, onResult: (Boolean, String) -> Unit) {
        if (sha256(currentPin) != settings.value.adminPinHash) {
            onResult(false, "Current PIN is incorrect.")
            return
        }
        if (newPin.length < 4) {
            onResult(false, "New PIN must be at least 4 digits.")
            return
        }
        viewModelScope.launch {
            preferences.updateAdminPin(newPin)
            onResult(true, "Admin PIN updated securely.")
        }
    }

    fun setRequireAdminPin(required: Boolean) {
        viewModelScope.launch {
            preferences.setRequireAdminPin(required)
            if (!required) {
                _isAdminUnlocked.value = true
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun updateShopProfile(update: ShopProfileUpdate) {
        viewModelScope.launch {
            preferences.updateShopProfile(update)
            emitMessage("Shop details saved.")
        }
    }

    fun saveCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.saveCategory(category)
            emitMessage("Category '${category.name}' saved.")
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category.id)
            if (_selectedCategoryId.value == category.id) {
                _selectedCategoryId.value = null
            }
            emitMessage("Category '${category.name}' deleted.")
        }
    }

    fun saveProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.saveProduct(product)
            emitMessage("Product '${product.name}' saved.")
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product.id)
            removeFromCart(product.id)
            emitMessage("Product '${product.name}' removed.")
        }
    }

    fun adjustStock(product: ProductEntity, delta: Int, reason: String) {
        viewModelScope.launch {
            repository.restockOrAdjustProduct(product, delta, reason)
            emitMessage("Updated ${product.name} stock.")
        }
    }

    fun setReportPeriod(period: ReportPeriod) {
        _reportPeriod.value = period
    }

    /** direction: -1 = previous period, +1 = next period (never beyond today). */
    fun shiftReportPeriod(direction: Int) {
        val today = PosRepository.todayDateKey()
        val next = ReportRanges.shift(_reportPeriod.value, _reportAnchorKey.value, direction)
        val nextRange = ReportRanges.compute(_reportPeriod.value, next)
        if (direction > 0 && nextRange.startKey > today) return
        _reportAnchorKey.value = if (next > today) today else next
    }

    fun resetReportToToday() {
        _reportAnchorKey.value = PosRepository.todayDateKey()
    }

    fun buildReportCsv(): String {
        val range = reportRange.value
        val label = if (range.isSingleDay) range.startKey else "${range.startKey} to ${range.endKey}"
        return CsvReportExporter.buildDailySalesCsv(label, reportSales.value.sortedBy { it.sale.timestampMillis }, settings.value)
    }

    /** Checks the admin PIN without unlocking the admin screens (used to approve a cancellation). */
    fun verifyAdminPin(pinAttempt: String): Boolean =
        sha256(pinAttempt) == settings.value.adminPinHash

    /** Cancels (refunds) a bill: kept for records, removed from totals, items returned to stock. */
    fun cancelSale(saleWithItems: SaleWithItems, reason: String) {
        viewModelScope.launch {
            val sale = saleWithItems.sale
            val ok = repository.cancelSale(sale.id, reason)
            if (!ok) {
                emitMessage("Bill ${sale.receiptNumber} is already cancelled.")
                return@launch
            }
            val refreshed = repository.getSaleWithItems(sale.id)
            if (refreshed != null && _activeReceiptSale.value?.sale?.id == sale.id) {
                _activeReceiptSale.value = refreshed
            }
            val amount = MoneyUtils.formatMoney(sale.totalCents, settings.value.currencySymbol)
            emitMessage(
                "Bill ${sale.receiptNumber} cancelled. Refund $amount by " +
                    EscPosReceiptBuilder.paymentLabel(sale.paymentMethod) + "."
            )
        }
    }

    fun emitMessage(message: String) {
        _uiMessages.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        printerManager.stopDiscovery()
    }
}
