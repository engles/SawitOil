package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.remote.SawitApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.serverDataStore: DataStore<Preferences> by preferencesDataStore(name = "sawit_server_prefs")

class ServerPreferences(private val context: Context) {
    private val baseUrlKey = stringPreferencesKey("flask_base_url")
    private val salesApiKeyKey = stringPreferencesKey("sales_api_key")
    private val posCashierNameKey = stringPreferencesKey("pos_cashier_name")
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")
    private val printReportTitleKey = stringPreferencesKey("print_report_title")
    private val orderReceiptHeaderKey = stringPreferencesKey("order_receipt_header")
    private val orderReceiptFooterKey = stringPreferencesKey("order_receipt_footer")
    private val lastNotifiedIdKey = intPreferencesKey("last_notified_id")
    private val readNotificationIdsKey = stringSetPreferencesKey("read_notification_ids")
    private val realtimeMonitorKey = booleanPreferencesKey("realtime_bg_monitor_enabled")

    val baseUrlFlow: Flow<String> = context.serverDataStore.data.map { prefs ->
        prefs[baseUrlKey]?.takeIf { it.isNotBlank() } ?: SawitApiService.DEFAULT_BASE_URL
    }

    val salesApiKeyFlow: Flow<String> = context.serverDataStore.data.map { prefs ->
        prefs[salesApiKeyKey]?.trim().orEmpty()
    }

    val posCashierNameFlow: Flow<String> = context.serverDataStore.data.map { prefs ->
        prefs[posCashierNameKey]?.takeIf { it.isNotBlank() } ?: DEFAULT_POS_CASHIER
    }

    val isDarkThemeFlow: Flow<Boolean> = context.serverDataStore.data.map { prefs ->
        prefs[darkModeKey] ?: false
    }

    val printReportTitleFlow: Flow<String> = context.serverDataStore.data.map { prefs ->
        prefs[printReportTitleKey]?.takeIf { it.isNotBlank() } ?: DEFAULT_PRINT_TITLE
    }

    val orderReceiptHeaderFlow: Flow<String> = context.serverDataStore.data.map { prefs ->
        prefs[orderReceiptHeaderKey]?.takeIf { it.isNotBlank() } ?: DEFAULT_ORDER_HEADER
    }

    val orderReceiptFooterFlow: Flow<String> = context.serverDataStore.data.map { prefs ->
        prefs[orderReceiptFooterKey]?.takeIf { it.isNotBlank() } ?: DEFAULT_ORDER_FOOTER
    }

    val lastNotifiedIdFlow: Flow<Int> = context.serverDataStore.data.map { prefs ->
        prefs[lastNotifiedIdKey] ?: 0
    }

    val readNotificationIdsFlow: Flow<Set<Int>> = context.serverDataStore.data.map { prefs ->
        prefs[readNotificationIdsKey]
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()
    }

    val isRealtimeMonitorEnabledFlow: Flow<Boolean> = context.serverDataStore.data.map { prefs ->
        prefs[realtimeMonitorKey] ?: true
    }

    suspend fun saveBaseUrl(url: String) {
        val clean = SawitApiService.sanitizeUrl(url)
        context.serverDataStore.edit { prefs ->
            prefs[baseUrlKey] = clean
        }
    }

    suspend fun saveSalesApiKey(apiKey: String) {
        val clean = apiKey.trim()
        context.serverDataStore.edit { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(salesApiKeyKey)
            } else {
                prefs[salesApiKeyKey] = clean
            }
        }
    }

    suspend fun savePosCashierName(name: String) {
        val clean = name.trim().ifEmpty { DEFAULT_POS_CASHIER }
        context.serverDataStore.edit { prefs ->
            prefs[posCashierNameKey] = clean
        }
    }

    suspend fun saveDarkTheme(enabled: Boolean) {
        context.serverDataStore.edit { prefs ->
            prefs[darkModeKey] = enabled
        }
    }

    suspend fun saveReceiptSettings(title: String, header: String, footer: String) {
        val cleanTitle = title.trim().ifEmpty { DEFAULT_PRINT_TITLE }
        val cleanHeader = header.trim().ifEmpty { DEFAULT_ORDER_HEADER }
        val cleanFooter = footer.trim().ifEmpty { DEFAULT_ORDER_FOOTER }
        context.serverDataStore.edit { prefs ->
            prefs[printReportTitleKey] = cleanTitle
            prefs[orderReceiptHeaderKey] = cleanHeader
            prefs[orderReceiptFooterKey] = cleanFooter
        }
    }

    suspend fun savePrintReportTitle(title: String) {
        val clean = title.trim().ifEmpty { DEFAULT_PRINT_TITLE }
        context.serverDataStore.edit { prefs ->
            prefs[printReportTitleKey] = clean
        }
    }

    suspend fun saveOrderReceiptHeader(header: String) {
        val clean = header.trim().ifEmpty { DEFAULT_ORDER_HEADER }
        context.serverDataStore.edit { prefs ->
            prefs[orderReceiptHeaderKey] = clean
        }
    }

    suspend fun saveOrderReceiptFooter(footer: String) {
        val clean = footer.trim().ifEmpty { DEFAULT_ORDER_FOOTER }
        context.serverDataStore.edit { prefs ->
            prefs[orderReceiptFooterKey] = clean
        }
    }

    suspend fun saveLastNotifiedId(id: Int) {
        context.serverDataStore.edit { prefs ->
            val current = prefs[lastNotifiedIdKey] ?: 0
            if (id > current) {
                prefs[lastNotifiedIdKey] = id
            }
        }
    }

    suspend fun resetLastNotifiedId() {
        context.serverDataStore.edit { prefs ->
            prefs[lastNotifiedIdKey] = 0
        }
    }

    suspend fun addReadNotificationIds(ids: Collection<Int>) {
        if (ids.isEmpty()) return
        context.serverDataStore.edit { prefs ->
            val existing = prefs[readNotificationIdsKey]?.toMutableSet() ?: mutableSetOf()
            ids.forEach { existing.add(it.toString()) }
            prefs[readNotificationIdsKey] = existing
        }
    }

    suspend fun saveRealtimeMonitorEnabled(enabled: Boolean) {
        context.serverDataStore.edit { prefs ->
            prefs[realtimeMonitorKey] = enabled
        }
    }

    companion object {
        const val DEFAULT_PRINT_TITLE = "SAWITNIAGA"
        const val DEFAULT_ORDER_HEADER = "Nota Order Minyak Goreng"
        const val DEFAULT_ORDER_FOOTER = "Terima kasih atas pesanan Anda"
        const val DEFAULT_POS_CASHIER = "API-Sales"
    }
}
