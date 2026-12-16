package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.style.TextAlign
import com.example.util.BillCalculator
import com.example.util.BillBreakdown
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CartLine
import com.example.data.local.CategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleWithItems
import com.example.data.preferences.ShopSettings
import com.example.data.preferences.ThemeMode
import com.example.ui.components.ProductIconCatalog
import com.example.ui.components.ProductVisualBadge
import com.example.ui.components.TriColorAccentStrip
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosBillingScreen(
    settings: ShopSettings,
    categories: List<CategoryEntity>,
    products: List<ProductEntity>,
    cartLines: List<CartLine>,
    cartQuantities: Map<Long, Int>,
    selectedCategoryId: Long?,
    searchQuery: String,
    todaySales: List<SaleWithItems>,
    onSelectCategory: (Long?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddToCart: (ProductEntity) -> Unit,
    onDecrementFromCart: (Long) -> Unit,
    onRemoveFromCart: (Long) -> Unit,
    onClearCart: () -> Unit,
    onCheckout: (paymentMethod: String, discountCents: Long, tenderedCents: Long) -> Unit,
    onToggleDarkMode: () -> Unit,
    onNavigateToPrinterSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCheckoutSheet by remember { mutableStateOf(false) }

    val filteredProducts = remember(products, selectedCategoryId, searchQuery) {
        products.filter { product ->
            val matchesCat = selectedCategoryId == null || product.categoryId == selectedCategoryId
            val matchesQuery = searchQuery.isBlank() ||
                product.name.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    val subtotalCents = remember(cartLines) { cartLines.sumOf { it.lineTotalCents } }
    val previewTotalCents = remember(subtotalCents, settings) {
        BillCalculator.compute(
            subtotalCents = subtotalCents,
            discountCents = 0L,
            gstRatePercent = settings.taxRatePercent,
            gstInclusive = settings.pricesIncludeGst,
            roundOffToRupee = settings.roundOffTotal
        ).totalCents
    }
    val totalItems = remember(cartLines) { cartLines.sumOf { it.quantity } }
    val todayRevenueCents = remember(todaySales) { todaySales.sumOf { it.sale.totalCents } }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 760.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Left / Primary Product Icon POS Pane
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    PosHeaderBar(
                        settings = settings,
                        todayOrderCount = todaySales.size,
                        todayRevenueCents = todayRevenueCents,
                        onToggleDarkMode = onToggleDarkMode,
                        onPrinterBadgeClick = onNavigateToPrinterSettings
                    )

                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("pos_search_input"),
                        placeholder = { Text("Search items") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Category Filter Chips
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategoryId == null,
                                onClick = { onSelectCategory(null) },
                                label = { Text("All (${products.size})") },
                                modifier = Modifier.testTag("category_chip_all"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                        items(categories, key = { it.id }) { cat ->
                            val chipAccent = when (cat.colorSlot % 3) {
                                0 -> MaterialTheme.colorScheme.primary
                                1 -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.tertiary
                            }
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = {
                                    onSelectCategory(if (selectedCategoryId == cat.id) null else cat.id)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = ProductIconCatalog.categoryVector(cat.iconKey),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(cat.name) },
                                modifier = Modifier.testTag("category_chip_${cat.id}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = chipAccent,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White
                                )
                            )
                        }
                    }

                    if (filteredProducts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.ShoppingBag,
                                    contentDescription = null,
                                    modifier = Modifier.size(56.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "No matching items",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Add products in Inventory or clear your filter.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 148.dp),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = if (!isWideLayout && totalItems > 0) 96.dp else 18.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredProducts, key = { it.id }) { product ->
                                val qtyInCart = cartQuantities[product.id] ?: 0
                                PosProductTile(
                                    product = product,
                                    qtyInCart = qtyInCart,
                                    currencySymbol = settings.currencySymbol,
                                    onTapAdd = { onAddToCart(product) },
                                    onTapMinus = { onDecrementFromCart(product.id) }
                                )
                            }
                        }
                    }
                }

                // Floating Cart Bar for Compact / Phone Layout
                if (!isWideLayout) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = totalItems > 0,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { showCheckoutSheet = true }
                                .testTag("floating_cart_bar"),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$totalItems",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = MoneyUtils.formatMoneyShort(
                                                previewTotalCents,
                                                settings.currencySymbol
                                            ),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSecondary
                                        )
                                        Text(
                                            text = "$totalItems item${if (totalItems == 1) "" else "s"} • tap to review",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.85f)
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Bill",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Right Persistent Cart / Checkout Split Pane on Wide / Tablet Screens
            if (isWideLayout) {
                Surface(
                    modifier = Modifier
                        .width(360.dp)
                        .fillMaxHeight(),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    CheckoutPanelContent(
                        settings = settings,
                        cartLines = cartLines,
                        onAddToCart = onAddToCart,
                        onDecrementFromCart = onDecrementFromCart,
                        onRemoveFromCart = onRemoveFromCart,
                        onClearCart = onClearCart,
                        onCompleteCheckout = onCheckout
                    )
                }
            }
        }
    }

    if (showCheckoutSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCheckoutSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CheckoutPanelContent(
                settings = settings,
                cartLines = cartLines,
                onAddToCart = onAddToCart,
                onDecrementFromCart = onDecrementFromCart,
                onRemoveFromCart = onRemoveFromCart,
                onClearCart = onClearCart,
                onCompleteCheckout = { method, discount, tendered ->
                    showCheckoutSheet = false
                    onCheckout(method, discount, tendered)
                },
                modifier = Modifier.padding(bottom = 20.dp)
            )
        }
    }
}

@Composable
private fun PosHeaderBar(
    settings: ShopSettings,
    todayOrderCount: Int,
    todayRevenueCents: Long,
    onToggleDarkMode: () -> Unit,
    onPrinterBadgeClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        TriColorAccentStrip(height = 4.dp)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = settings.shopName,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = "Offline ready",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    Text(
                        text = "Today: $todayOrderCount bills • ${MoneyUtils.formatMoneyShort(todayRevenueCents, settings.currencySymbol)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onPrinterBadgeClick)
                        .testTag("printer_status_chip"),
                    color = if (settings.printerAddress.isNotBlank())
                        MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (settings.printerAddress.isNotBlank())
                                Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                            contentDescription = "Bluetooth thermal printer status",
                            tint = if (settings.printerAddress.isNotBlank())
                                MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (settings.printerAddress.isNotBlank()) "Ready" else "Printer",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                IconButton(
                    onClick = onToggleDarkMode,
                    modifier = Modifier.testTag("toggle_theme_button")
                ) {
                    Icon(
                        imageVector = if (settings.themeMode == ThemeMode.DARK)
                            Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle dark mode"
                    )
                }
            }
        }
    }
}

@Composable
private fun PosProductTile(
    product: ProductEntity,
    qtyInCart: Int,
    currencySymbol: String,
    onTapAdd: () -> Unit,
    onTapMinus: () -> Unit
) {
    val isOutOfStock = product.stockQty <= 0
    val isLowStock = product.stockQty in 1..product.lowStockThreshold
    val borderColor = when {
        qtyInCart > 0 -> MaterialTheme.colorScheme.primary
        isOutOfStock -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = !isOutOfStock, onClick = onTapAdd)
            .testTag("pos_product_tile_${product.id}"),
        shape = RoundedCornerShape(20.dp),
        color = if (qtyInCart > 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (qtyInCart > 0) 2.dp else 1.dp, borderColor),
        tonalElevation = if (qtyInCart > 0) 3.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                ProductVisualBadge(iconKey = product.iconKey, size = 54.dp)

                if (qtyInCart > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ) {
                        Text(
                            text = "×$qtyInCart",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when {
                            isOutOfStock -> MaterialTheme.colorScheme.errorContainer
                            isLowStock -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Text(
                            text = if (isOutOfStock) "Out" else "${product.stockQty}",
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isOutOfStock -> MaterialTheme.colorScheme.error
                                isLowStock -> MaterialTheme.colorScheme.onTertiaryContainer
                                else -> MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = MoneyUtils.formatMoneyShort(product.priceCents, currencySymbol),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Text(
                        text = "per ${product.unitLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                if (qtyInCart > 0) {
                    RoundIconButton(
                        icon = Icons.Rounded.Remove,
                        contentDescription = "Decrease quantity",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = onTapMinus,
                        modifier = Modifier.testTag("pos_product_minus_${product.id}")
                    )
                } else if (!isOutOfStock) {
                    RoundIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add ${product.name}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        onClick = onTapAdd
                    )
                }
            }
        }
    }
}

@Composable
private fun RoundIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 36.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun CheckoutPanelContent(
    settings: ShopSettings,
    cartLines: List<CartLine>,
    onAddToCart: (ProductEntity) -> Unit,
    onDecrementFromCart: (Long) -> Unit,
    onRemoveFromCart: (Long) -> Unit,
    onClearCart: () -> Unit,
    onCompleteCheckout: (paymentMethod: String, discountCents: Long, tenderedCents: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val cur = settings.currencySymbol
    var paymentMethod by remember { mutableStateOf("UPI") }
    // Discount is either a fixed amount or a percent of the subtotal.
    var discountFixedCents by remember { mutableLongStateOf(0L) }
    var discountPercent by remember { mutableStateOf(0) }
    var showCustomDiscount by remember { mutableStateOf(false) }
    var tenderedText by remember { mutableStateOf("") }

    val subtotalCents = remember(cartLines) { cartLines.sumOf { it.lineTotalCents } }
    val requestedDiscount = if (discountPercent > 0) {
        Math.round(subtotalCents * discountPercent / 100.0)
    } else discountFixedCents
    val bill = BillCalculator.compute(
        subtotalCents = subtotalCents,
        discountCents = requestedDiscount,
        gstRatePercent = settings.taxRatePercent,
        gstInclusive = settings.pricesIncludeGst,
        roundOffToRupee = settings.roundOffTotal
    )
    val grandTotalCents = bill.totalCents
    val enteredCashCents = MoneyUtils.parseMoneyToCents(tenderedText)
    val cashShort = paymentMethod == "CASH" && enteredCashCents != null && enteredCashCents < grandTotalCents
    val tenderedCents = enteredCashCents ?: grandTotalCents
    val changeCents = if (paymentMethod == "CASH") (tenderedCents - grandTotalCents).coerceAtLeast(0L) else 0L

    fun resetBillInputs() {
        discountFixedCents = 0L
        discountPercent = 0
        tenderedText = ""
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Current Bill",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            if (cartLines.isNotEmpty()) {
                TextButton(
                    onClick = {
                        resetBillInputs()
                        onClearCart()
                    }
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (cartLines.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingBag,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Tap an item to start billing",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(cartLines, key = { it.product.id }) { line ->
                CartLineRow(
                    line = line,
                    currencySymbol = cur,
                    onPlus = { onAddToCart(line.product) },
                    onMinus = { onDecrementFromCart(line.product.id) },
                    onRemove = { onRemoveFromCart(line.product.id) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Discount
            SectionLabel("Discount")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val noDiscount = discountPercent == 0 && discountFixedCents == 0L
                FilterChip(
                    selected = noDiscount,
                    onClick = { discountPercent = 0; discountFixedCents = 0L },
                    label = { Text("None") }
                )
                listOf(1000L, 2000L, 5000L).forEach { amt ->
                    FilterChip(
                        selected = discountPercent == 0 && discountFixedCents == amt,
                        onClick = { discountPercent = 0; discountFixedCents = amt },
                        label = { Text(MoneyUtils.formatMoneyShort(amt, cur)) }
                    )
                }
                listOf(5, 10).forEach { pct ->
                    FilterChip(
                        selected = discountPercent == pct,
                        onClick = { discountPercent = pct; discountFixedCents = 0L },
                        label = { Text("$pct%") }
                    )
                }
                val isCustom = discountPercent == 0 && discountFixedCents !in listOf(0L, 1000L, 2000L, 5000L)
                FilterChip(
                    selected = isCustom,
                    onClick = { showCustomDiscount = true },
                    label = {
                        Text(if (isCustom) MoneyUtils.formatMoneyShort(discountFixedCents, cur) else "Other")
                    }
                )
            }

            // Payment mode
            SectionLabel("Payment mode")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val modes = listOf(
                    Triple("UPI", "UPI", Icons.Rounded.QrCode2),
                    Triple("CASH", "Cash", Icons.Rounded.Payments),
                    Triple("CARD", "Card", Icons.Rounded.CreditCard)
                )
                modes.forEach { (key, label, icon) ->
                    val selected = paymentMethod == key
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { paymentMethod = key }
                            .testTag("payment_mode_$key"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (selected) MaterialTheme.colorScheme.onSecondary
                        else MaterialTheme.colorScheme.onSurface,
                        border = if (selected) null
                        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Cash received & change
            if (paymentMethod == "CASH") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = tenderedText.isBlank(),
                        onClick = { tenderedText = "" },
                        label = { Text("Exact") }
                    )
                    listOf(10000L, 20000L, 50000L).filter { it >= grandTotalCents }.forEach { note ->
                        val noteText = MoneyUtils.formatEditableAmount(note)
                        FilterChip(
                            selected = tenderedText == noteText,
                            onClick = { tenderedText = noteText },
                            label = { Text(MoneyUtils.formatMoneyShort(note, cur)) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = tenderedText,
                        onValueChange = { input ->
                            tenderedText = input.filter { it.isDigit() || it == '.' }.take(9)
                        },
                        label = { Text("Cash received") },
                        prefix = { Text(cur) },
                        placeholder = { Text(MoneyUtils.formatEditableAmount(grandTotalCents)) },
                        singleLine = true,
                        isError = cashShort,
                        supportingText = if (cashShort) {
                            { Text("Less than bill amount") }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.widthIn(min = 88.dp)
                    ) {
                        Text(
                            text = "Return",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = MoneyUtils.formatMoneyShort(changeCents, cur),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1
                        )
                    }
                }
            }

            BillSummaryCard(bill = bill, currencySymbol = cur)

            Button(
                onClick = {
                    onCompleteCheckout(paymentMethod, bill.discountCents, tenderedCents)
                    resetBillInputs()
                },
                enabled = !cashShort,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("complete_checkout_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Complete Bill  •  ${MoneyUtils.formatMoneyShort(grandTotalCents, cur)}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showCustomDiscount) {
        CustomDiscountDialog(
            currencySymbol = cur,
            maxCents = subtotalCents,
            onDismiss = { showCustomDiscount = false },
            onApply = { cents ->
                discountPercent = 0
                discountFixedCents = cents
                showCustomDiscount = false
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun CartLineRow(
    line: CartLine,
    currencySymbol: String,
    onPlus: () -> Unit,
    onMinus: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductVisualBadge(iconKey = line.product.iconKey, size = 40.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = line.product.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${MoneyUtils.formatMoneyShort(line.product.priceCents, currencySymbol)} each",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
            // Quantity stepper: at quantity 1 the minus becomes a delete.
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = if (line.quantity <= 1) onRemove else onMinus,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (line.quantity <= 1) Icons.Rounded.DeleteOutline else Icons.Rounded.Remove,
                            contentDescription = if (line.quantity <= 1) "Remove item" else "Decrease quantity",
                            tint = if (line.quantity <= 1) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "${line.quantity}",
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 22.dp)
                    )
                    IconButton(onClick = onPlus, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", modifier = Modifier.size(18.dp))
                    }
                }
            }
            Text(
                text = MoneyUtils.formatMoneyShort(line.lineTotalCents, currencySymbol),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.widthIn(min = 64.dp)
            )
        }
    }
}

@Composable
private fun BillSummaryCard(bill: BillBreakdown, currencySymbol: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SummaryRow("Subtotal", MoneyUtils.formatMoney(bill.subtotalCents, currencySymbol))
            if (bill.discountCents > 0) {
                SummaryRow(
                    "Discount",
                    "-${MoneyUtils.formatMoney(bill.discountCents, currencySymbol)}",
                    valueColor = MaterialTheme.colorScheme.tertiary
                )
            }
            if (bill.gstCents > 0) {
                val half = MoneyUtils.formatPercent(bill.gstRatePercent / 2.0)
                SummaryRow("Taxable value", MoneyUtils.formatMoney(bill.taxableValueCents, currencySymbol), muted = true)
                SummaryRow("CGST @ $half%", MoneyUtils.formatMoney(bill.cgstCents, currencySymbol), muted = true)
                SummaryRow("SGST @ $half%", MoneyUtils.formatMoney(bill.sgstCents, currencySymbol), muted = true)
            }
            if (bill.roundOffCents != 0L) {
                val sign = if (bill.roundOffCents > 0) "+" else "-"
                SummaryRow(
                    "Round off",
                    sign + MoneyUtils.formatMoney(kotlin.math.abs(bill.roundOffCents), currencySymbol),
                    muted = true
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Total", style = MaterialTheme.typography.titleLarge)
                    if (bill.gstCents > 0 && bill.gstInclusive) {
                        Text(
                            "Inclusive of GST",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    MoneyUtils.formatMoney(bill.totalCents, currencySymbol),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    muted: Boolean = false,
    valueColor: Color = Color.Unspecified
) {
    val color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (valueColor == Color.Unspecified) color else valueColor,
            textAlign = TextAlign.End,
            maxLines = 1
        )
    }
}

@Composable
private fun CustomDiscountDialog(
    currencySymbol: String,
    maxCents: Long,
    onDismiss: () -> Unit,
    onApply: (Long) -> Unit
) {
    var text by remember { mutableStateOf("") }
    val cents = MoneyUtils.parseMoneyToCents(text)
    val valid = cents != null && cents in 1..maxCents
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Discount amount") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { input -> text = input.filter { it.isDigit() || it == '.' }.take(9) },
                prefix = { Text(currencySymbol) },
                label = { Text("Amount") },
                supportingText = { Text("Up to ${MoneyUtils.formatMoneyShort(maxCents, currencySymbol)}") },
                isError = text.isNotBlank() && !valid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { if (valid) onApply(cents!!) }, enabled = valid) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
