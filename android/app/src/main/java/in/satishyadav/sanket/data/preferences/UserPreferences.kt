package `in`.satishyadav.sanket.data.preferences

import `in`.satishyadav.sanket.ui.theme.AppThemePalette
import `in`.satishyadav.sanket.ui.theme.ThemeMode

/**
 * Immutable snapshot of Sanket's offline user preferences persisted via DataStore.
 */
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    val themePalette: AppThemePalette = AppThemePalette.DEFAULT,
    val saveScanHistory: Boolean = true,
    val vibrateOnScan: Boolean = true,
    val beepOnScan: Boolean = false,
    val copyToClipboardOnScan: Boolean = false,
    val previewLinksBeforeOpening: Boolean = true
)
