package `in`.satishyadav.sanket

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import `in`.satishyadav.sanket.data.preferences.UserPreferences
import `in`.satishyadav.sanket.ui.components.AboutDialog
import `in`.satishyadav.sanket.ui.components.nextMode
import `in`.satishyadav.sanket.ui.generate.GenerateScreen
import `in`.satishyadav.sanket.ui.history.HistoryScreen
import `in`.satishyadav.sanket.ui.scan.ScanScreen
import `in`.satishyadav.sanket.ui.settings.SettingsScreen
import `in`.satishyadav.sanket.ui.theme.SanketTheme
import kotlinx.coroutines.launch

object SanketRoutes {
    const val SCAN = "scan"
    const val GENERATE = "generate"
    const val SETTINGS = "settings"
    const val HISTORY = "history"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as SanketApplication
        val preferencesManager = app.preferencesManager
        val historyDao = app.database.historyDao()

        setContent {
            val preferences by preferencesManager.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            val scope = rememberCoroutineScope()
            val navController = rememberNavController()
            val currentBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = currentBackStackEntry?.destination?.route ?: SanketRoutes.SCAN
            var showAboutDialog by remember { mutableStateOf(false) }

            val cycleThemeMode = {
                scope.launch {
                    preferencesManager.setThemeMode(preferences.themeMode.nextMode())
                }
                Unit
            }

            SanketTheme(
                themeMode = preferences.themeMode,
                palette = preferences.themePalette
            ) {
                NavHost(
                    navController = navController,
                    startDestination = SanketRoutes.SCAN
                ) {
                    composable(SanketRoutes.SCAN) {
                        ScanScreen(
                            isActiveRoute = currentRoute == SanketRoutes.SCAN,
                            preferences = preferences,
                            onCycleThemeMode = cycleThemeMode,
                            onAboutClick = { showAboutDialog = true },
                            onNavigateToGenerate = {
                                navController.navigate(SanketRoutes.GENERATE) {
                                    launchSingleTop = true
                                }
                            },
                            onNavigateToSettings = {
                                navController.navigate(SanketRoutes.SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onSaveScanResult = { scannedCode ->
                                scope.launch {
                                    historyDao.insert(scannedCode.toHistoryEntry())
                                }
                            }
                        )
                    }

                    composable(SanketRoutes.GENERATE) {
                        GenerateScreen(
                            themeMode = preferences.themeMode,
                            onCycleThemeMode = cycleThemeMode,
                            onAboutClick = { showAboutDialog = true },
                            onBackClick = { navController.popBackStack() },
                            onSaveHistory = { entry ->
                                if (preferences.saveScanHistory) {
                                    scope.launch {
                                        historyDao.insert(entry)
                                    }
                                }
                            }
                        )
                    }

                    composable(SanketRoutes.SETTINGS) {
                        SettingsScreen(
                            preferences = preferences,
                            onCycleThemeMode = cycleThemeMode,
                            onSelectThemeMode = { mode ->
                                scope.launch { preferencesManager.setThemeMode(mode) }
                            },
                            onSelectPalette = { palette ->
                                scope.launch { preferencesManager.setThemePalette(palette) }
                            },
                            onToggleVibrate = { enabled ->
                                scope.launch { preferencesManager.setVibrateOnScan(enabled) }
                            },
                            onToggleAutoCopy = { enabled ->
                                scope.launch { preferencesManager.setCopyToClipboardOnScan(enabled) }
                            },
                            onTogglePreviewLinks = { enabled ->
                                scope.launch { preferencesManager.setPreviewLinksBeforeOpening(enabled) }
                            },
                            onToggleSaveHistory = { enabled ->
                                scope.launch { preferencesManager.setSaveScanHistory(enabled) }
                            },
                            onOpenHistory = {
                                navController.navigate(SanketRoutes.HISTORY) {
                                    launchSingleTop = true
                                }
                            },
                            onClearAllHistory = {
                                historyDao.clearAll()
                            },
                            onAboutClick = { showAboutDialog = true },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(SanketRoutes.HISTORY) {
                        HistoryScreen(
                            historyDao = historyDao,
                            themeMode = preferences.themeMode,
                            onCycleThemeMode = cycleThemeMode,
                            onAboutClick = { showAboutDialog = true },
                            onBackClick = { navController.popBackStack() }
                        )
                    }
                }

                // Fixed top-right "i" About dialog accessible from EVERY screen.
                if (showAboutDialog) {
                    AboutDialog(
                        versionLabel = "v${BuildConfig.VERSION_NAME.substringBefore('-')}",
                        onDismiss = { showAboutDialog = false }
                    )
                }
            }
        }
    }
}
