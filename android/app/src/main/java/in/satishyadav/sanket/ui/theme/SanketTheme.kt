package `in`.satishyadav.sanket.ui.theme

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.LocalTime
import kotlinx.coroutines.delay

/** Exposes active theme metadata to any composable inside [SanketTheme]. */
data class SanketThemeState(
    val palette: AppThemePalette = AppThemePalette.DEFAULT,
    val mode: ThemeMode = ThemeMode.DEFAULT,
    val isDark: Boolean = false
)

val LocalSanketThemeState = staticCompositionLocalOf { SanketThemeState() }

/**
 * Material 3 theme engine for Sanket.
 *
 * - Default mode: [ThemeMode.AUTO] (6:00 AM–6:00 PM Day, 6:00 PM–6:00 AM Night).
 * - Default palette: [AppThemePalette.COFFEE] ("Light Coffee" / "Night Coffee").
 * - Secondary palettes: Slate Blue, Forest Sage, Classic Gray.
 * - Live boundary switching when [themeMode] is [ThemeMode.AUTO] (zero polling).
 */
@Composable
fun SanketTheme(
    themeMode: ThemeMode = ThemeMode.DEFAULT,
    palette: AppThemePalette = AppThemePalette.DEFAULT,
    content: @Composable () -> Unit
) {
    var currentTime by remember { mutableStateOf(LocalTime.now()) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (themeMode == ThemeMode.AUTO) {
            currentTime = LocalTime.now()
        }
    }

    LaunchedEffect(themeMode) {
        if (themeMode == ThemeMode.AUTO) {
            currentTime = LocalTime.now()
            while (true) {
                delay(ThemeResolver.millisUntilNextBoundary())
                currentTime = LocalTime.now()
            }
        }
    }

    val isDark = ThemeResolver.isDarkTheme(themeMode = themeMode, localTime = currentTime)
    val colorScheme: ColorScheme = if (isDark) palette.darkColorScheme else palette.lightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    val themeState = remember(palette, themeMode, isDark) {
        SanketThemeState(
            palette = palette,
            mode = themeMode,
            isDark = isDark
        )
    }

    CompositionLocalProvider(LocalSanketThemeState provides themeState) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SanketTypography,
            shapes = SanketShapes,
            content = content
        )
    }
}
