package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.shopDataStore: DataStore<Preferences> by preferencesDataStore(name = "zestpos_settings")

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class ShopSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val shopName: String = "Zest Juice Bar",
    val shopAddress: String = "124 Market Street",
    val shopPhone: String = "+1 (555) 234-5678",
    val receiptFooter: String = "Freshly pressed daily. Thank you!",
    val currencySymbol: String = "$",
    val taxRatePercent: Double = 0.0,
    val printerName: String = "",
    val printerAddress: String = "",
    val printerPaperWidthMm: Int = 58,
    val autoPrintReceipt: Boolean = false,
    val adminPinHash: String = sha256("1234"),
    val isUsingDefaultPin: Boolean = true,
    val requireAdminPinForLock: Boolean = true
)

fun sha256(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

class ShopPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHOP_NAME = stringPreferencesKey("shop_name")
        val SHOP_ADDRESS = stringPreferencesKey("shop_address")
        val SHOP_PHONE = stringPreferencesKey("shop_phone")
        val RECEIPT_FOOTER = stringPreferencesKey("receipt_footer")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val TAX_RATE_PERCENT = doublePreferencesKey("tax_rate_percent")
        val PRINTER_NAME = stringPreferencesKey("printer_name")
        val PRINTER_ADDRESS = stringPreferencesKey("printer_address")
        val PRINTER_PAPER_WIDTH = intPreferencesKey("printer_paper_width")
        val AUTO_PRINT_RECEIPT = booleanPreferencesKey("auto_print_receipt")
        val ADMIN_PIN_HASH = stringPreferencesKey("admin_pin_hash")
        val IS_DEFAULT_PIN = booleanPreferencesKey("is_default_pin")
        val REQUIRE_ADMIN_PIN = booleanPreferencesKey("require_admin_pin")
    }

    val settingsFlow: Flow<ShopSettings> = context.shopDataStore.data.map { prefs ->
        val mode = when (prefs[Keys.THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
        ShopSettings(
            themeMode = mode,
            shopName = prefs[Keys.SHOP_NAME] ?: "Zest Juice Bar",
            shopAddress = prefs[Keys.SHOP_ADDRESS] ?: "124 Market Street",
            shopPhone = prefs[Keys.SHOP_PHONE] ?: "+1 (555) 234-5678",
            receiptFooter = prefs[Keys.RECEIPT_FOOTER] ?: "Freshly pressed daily. Thank you!",
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "$",
            taxRatePercent = prefs[Keys.TAX_RATE_PERCENT] ?: 0.0,
            printerName = prefs[Keys.PRINTER_NAME] ?: "",
            printerAddress = prefs[Keys.PRINTER_ADDRESS] ?: "",
            printerPaperWidthMm = prefs[Keys.PRINTER_PAPER_WIDTH] ?: 58,
            autoPrintReceipt = prefs[Keys.AUTO_PRINT_RECEIPT] ?: false,
            adminPinHash = prefs[Keys.ADMIN_PIN_HASH] ?: sha256("1234"),
            isUsingDefaultPin = prefs[Keys.IS_DEFAULT_PIN] ?: true,
            requireAdminPinForLock = prefs[Keys.REQUIRE_ADMIN_PIN] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.shopDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateShopProfile(
        shopName: String,
        shopAddress: String,
        shopPhone: String,
        receiptFooter: String,
        currencySymbol: String,
        taxRatePercent: Double
    ) {
        context.shopDataStore.edit { prefs ->
            prefs[Keys.SHOP_NAME] = shopName.ifBlank { "My Shop" }
            prefs[Keys.SHOP_ADDRESS] = shopAddress
            prefs[Keys.SHOP_PHONE] = shopPhone
            prefs[Keys.RECEIPT_FOOTER] = receiptFooter
            prefs[Keys.CURRENCY_SYMBOL] = currencySymbol.ifBlank { "$" }
            prefs[Keys.TAX_RATE_PERCENT] = taxRatePercent.coerceIn(0.0, 50.0)
        }
    }

    suspend fun setPrinterDevice(name: String, address: String) {
        context.shopDataStore.edit { prefs ->
            prefs[Keys.PRINTER_NAME] = name
            prefs[Keys.PRINTER_ADDRESS] = address
        }
    }

    suspend fun clearPrinterDevice() {
        context.shopDataStore.edit { prefs ->
            prefs[Keys.PRINTER_NAME] = ""
            prefs[Keys.PRINTER_ADDRESS] = ""
        }
    }

    suspend fun setPrinterConfig(paperWidthMm: Int, autoPrint: Boolean) {
        context.shopDataStore.edit { prefs ->
            prefs[Keys.PRINTER_PAPER_WIDTH] = if (paperWidthMm == 80) 80 else 58
            prefs[Keys.AUTO_PRINT_RECEIPT] = autoPrint
        }
    }

    suspend fun updateAdminPin(newPin: String) {
        context.shopDataStore.edit { prefs ->
            prefs[Keys.ADMIN_PIN_HASH] = sha256(newPin)
            prefs[Keys.IS_DEFAULT_PIN] = false
        }
    }

    suspend fun setRequireAdminPin(required: Boolean) {
        context.shopDataStore.edit { prefs ->
            prefs[Keys.REQUIRE_ADMIN_PIN] = required
        }
    }
}
