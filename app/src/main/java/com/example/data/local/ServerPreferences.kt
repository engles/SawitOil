package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.remote.SawitApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.serverDataStore: DataStore<Preferences> by preferencesDataStore(name = "sawit_server_prefs")

class ServerPreferences(private val context: Context) {
    private val baseUrlKey = stringPreferencesKey("flask_base_url")
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")

    val baseUrlFlow: Flow<String> = context.serverDataStore.data.map { prefs ->
        prefs[baseUrlKey]?.takeIf { it.isNotBlank() } ?: SawitApiService.DEFAULT_BASE_URL
    }

    val isDarkThemeFlow: Flow<Boolean> = context.serverDataStore.data.map { prefs ->
        prefs[darkModeKey] ?: false
    }

    suspend fun saveBaseUrl(url: String) {
        val clean = SawitApiService.sanitizeUrl(url)
        context.serverDataStore.edit { prefs ->
            prefs[baseUrlKey] = clean
        }
    }

    suspend fun saveDarkTheme(enabled: Boolean) {
        context.serverDataStore.edit { prefs ->
            prefs[darkModeKey] = enabled
        }
    }
}
