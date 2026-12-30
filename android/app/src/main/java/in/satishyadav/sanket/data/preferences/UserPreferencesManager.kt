package `in`.satishyadav.sanket.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import `in`.satishyadav.sanket.ui.theme.AppThemePalette
import `in`.satishyadav.sanket.ui.theme.ThemeMode
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private const val DATASTORE_NAME = "sanket_preferences"

private val Context.sanketDataStore: DataStore<Preferences> by preferencesDataStore(
    name = DATASTORE_NAME
)

/**
 * 100% local DataStore Preferences manager for theme settings and app behavior.
 */
class UserPreferencesManager(
    private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val SAVE_SCAN_HISTORY = booleanPreferencesKey("save_scan_history")
        val VIBRATE_ON_SCAN = booleanPreferencesKey("vibrate_on_scan")
        val BEEP_ON_SCAN = booleanPreferencesKey("beep_on_scan")
        val COPY_TO_CLIPBOARD_ON_SCAN = booleanPreferencesKey("copy_to_clipboard_on_scan")
        val PREVIEW_LINKS_BEFORE_OPENING = booleanPreferencesKey("preview_links_before_opening")
    }

    val preferencesFlow: Flow<UserPreferences> = context.sanketDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                themeMode = ThemeMode.fromStorageKey(prefs[Keys.THEME_MODE]),
                themePalette = AppThemePalette.fromStorageKey(prefs[Keys.THEME_PALETTE]),
                saveScanHistory = prefs[Keys.SAVE_SCAN_HISTORY] ?: true,
                vibrateOnScan = prefs[Keys.VIBRATE_ON_SCAN] ?: true,
                beepOnScan = prefs[Keys.BEEP_ON_SCAN] ?: false,
                copyToClipboardOnScan = prefs[Keys.COPY_TO_CLIPBOARD_ON_SCAN] ?: false,
                previewLinksBeforeOpening = prefs[Keys.PREVIEW_LINKS_BEFORE_OPENING] ?: true
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.sanketDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.storageKey
        }
    }

    suspend fun setThemePalette(palette: AppThemePalette) {
        context.sanketDataStore.edit { prefs ->
            prefs[Keys.THEME_PALETTE] = palette.storageKey
        }
    }

    suspend fun setSaveScanHistory(enabled: Boolean) {
        context.sanketDataStore.edit { prefs ->
            prefs[Keys.SAVE_SCAN_HISTORY] = enabled
        }
    }

    suspend fun setVibrateOnScan(enabled: Boolean) {
        context.sanketDataStore.edit { prefs ->
            prefs[Keys.VIBRATE_ON_SCAN] = enabled
        }
    }

    suspend fun setBeepOnScan(enabled: Boolean) {
        context.sanketDataStore.edit { prefs ->
            prefs[Keys.BEEP_ON_SCAN] = enabled
        }
    }

    suspend fun setCopyToClipboardOnScan(enabled: Boolean) {
        context.sanketDataStore.edit { prefs ->
            prefs[Keys.COPY_TO_CLIPBOARD_ON_SCAN] = enabled
        }
    }

    suspend fun setPreviewLinksBeforeOpening(enabled: Boolean) {
        context.sanketDataStore.edit { prefs ->
            prefs[Keys.PREVIEW_LINKS_BEFORE_OPENING] = enabled
        }
    }

    suspend fun resetPreferences() {
        context.sanketDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
