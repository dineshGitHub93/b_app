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
    val shopName: String = DEFAULT_SHOP_NAME,
    val shopAddress: String = DEFAULT_SHOP_ADDRESS,
    val shopPhone: String = DEFAULT_SHOP_PHONE,
    val receiptFooter: String = DEFAULT_RECEIPT_FOOTER,
    val currencySymbol: String = DEFAULT_CURRENCY,
    /** GST rate in percent (0, 5, 18 or 40 under GST 2.0). */
    val taxRatePercent: Double = 0.0,
    /** 15-character GSTIN. Blank for shops not registered under GST. */
    val gstin: String = "",
    /** true = product prices already include GST (MRP style). */
    val pricesIncludeGst: Boolean = true,
    /** Round the bill total to the nearest rupee. */
    val roundOffTotal: Boolean = true,
    val printerName: String = "",
    val printerAddress: String = "",
    val printerPaperWidthMm: Int = 58,
    /** 0 = automatic from paper width; otherwise 32 / 42 / 48 characters per printed line. */
    val printerCharsPerLine: Int = 0,
    val autoPrintReceipt: Boolean = false,
    val adminPinHash: String = sha256("1234"),
    val isUsingDefaultPin: Boolean = true,
    val requireAdminPinForLock: Boolean = true
)

const val DEFAULT_SHOP_NAME = "Zest Juice Centre"
const val DEFAULT_SHOP_ADDRESS = "Shop 12, MG Road, Bengaluru 560001"
const val DEFAULT_SHOP_PHONE = "+91 98765 43210"
const val DEFAULT_RECEIPT_FOOTER = "Thank you! Please visit again."
const val DEFAULT_CURRENCY = "₹"

/** Values saved together from the Shop & Billing settings card. */
data class ShopProfileUpdate(
    val shopName: String,
    val shopAddress: String,
    val shopPhone: String,
    val receiptFooter: String,
    val currencySymbol: String,
    val taxRatePercent: Double,
    val gstin: String,
    val pricesIncludeGst: Boolean,
    val roundOffTotal: Boolean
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
        val GSTIN = stringPreferencesKey("gstin")
        val PRICES_INCLUDE_GST = booleanPreferencesKey("prices_include_gst")
        val ROUND_OFF_TOTAL = booleanPreferencesKey("round_off_total")
        val PRINTER_NAME = stringPreferencesKey("printer_name")
        val PRINTER_ADDRESS = stringPreferencesKey("printer_address")
        val PRINTER_PAPER_WIDTH = intPreferencesKey("printer_paper_width")
        val PRINTER_CHARS_PER_LINE = intPreferencesKey("printer_chars_per_line")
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
            shopName = prefs[Keys.SHOP_NAME] ?: DEFAULT_SHOP_NAME,
            shopAddress = prefs[Keys.SHOP_ADDRESS] ?: DEFAULT_SHOP_ADDRESS,
            shopPhone = prefs[Keys.SHOP_PHONE] ?: DEFAULT_SHOP_PHONE,
            receiptFooter = prefs[Keys.RECEIPT_FOOTER] ?: DEFAULT_RECEIPT_FOOTER,
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: DEFAULT_CURRENCY,
            taxRatePercent = prefs[Keys.TAX_RATE_PERCENT] ?: 0.0,
            gstin = prefs[Keys.GSTIN] ?: "",
            pricesIncludeGst = prefs[Keys.PRICES_INCLUDE_GST] ?: true,
            roundOffTotal = prefs[Keys.ROUND_OFF_TOTAL] ?: true,
            printerName = prefs[Keys.PRINTER_NAME] ?: "",
            printerAddress = prefs[Keys.PRINTER_ADDRESS] ?: "",
            printerPaperWidthMm = prefs[Keys.PRINTER_PAPER_WIDTH] ?: 58,
            printerCharsPerLine = prefs[Keys.PRINTER_CHARS_PER_LINE] ?: 0,
            autoPrintReceipt = prefs[Keys.AUTO_PRINT_RECEIPT] ?: false,
            adminPinHash = prefs[Keys.ADMIN_PIN_HASH] ?: sha256("1234"),
            isUsingDefaultPin = prefs[Keys.IS_DEFAULT_PIN] ?: true,
            requireAdminPinForLock = prefs[Keys.REQUIRE_ADMIN_PIN] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.shopDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateShopProfile(update: ShopProfileUpdate) {
        context.shopDataStore.edit { prefs ->
            prefs[Keys.SHOP_NAME] = update.shopName.trim().ifBlank { "My Shop" }
            prefs[Keys.SHOP_ADDRESS] = update.shopAddress.trim()
            prefs[Keys.SHOP_PHONE] = update.shopPhone.trim()
            prefs[Keys.RECEIPT_FOOTER] = update.receiptFooter.trim()
            prefs[Keys.CURRENCY_SYMBOL] = update.currencySymbol.trim().ifBlank { DEFAULT_CURRENCY }
            prefs[Keys.TAX_RATE_PERCENT] = update.taxRatePercent.coerceIn(0.0, 40.0)
            prefs[Keys.GSTIN] = update.gstin.trim().uppercase()
            prefs[Keys.PRICES_INCLUDE_GST] = update.pricesIncludeGst
            prefs[Keys.ROUND_OFF_TOTAL] = update.roundOffTotal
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

    suspend fun setPrinterCharsPerLine(chars: Int) {
        context.shopDataStore.edit { prefs ->
            prefs[Keys.PRINTER_CHARS_PER_LINE] = if (chars in 24..64) chars else 0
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
