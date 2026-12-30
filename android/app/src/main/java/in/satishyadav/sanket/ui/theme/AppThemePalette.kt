package `in`.satishyadav.sanket.ui.theme

import androidx.compose.material3.ColorScheme

/**
 * Paired Day and Night Material 3 palettes selectable in Settings.
 * Default is [COFFEE] ("Light Coffee" / "Night Coffee").
 */
enum class AppThemePalette(
    val storageKey: String,
    val displayName: String,
    val dayDisplayName: String,
    val nightDisplayName: String,
    val lightColorScheme: ColorScheme,
    val darkColorScheme: ColorScheme
) {
    COFFEE(
        storageKey = "coffee",
        displayName = "Coffee",
        dayDisplayName = "Light Coffee",
        nightDisplayName = "Night Coffee",
        lightColorScheme = LightCoffeeColorScheme,
        darkColorScheme = NightCoffeeColorScheme
    ),
    SLATE_BLUE(
        storageKey = "slate_blue",
        displayName = "Slate Blue",
        dayDisplayName = "Light Slate Blue",
        nightDisplayName = "Night Slate Blue",
        lightColorScheme = LightSlateBlueColorScheme,
        darkColorScheme = NightSlateBlueColorScheme
    ),
    FOREST_SAGE(
        storageKey = "forest_sage",
        displayName = "Forest Sage",
        dayDisplayName = "Light Forest Sage",
        nightDisplayName = "Night Forest Sage",
        lightColorScheme = LightForestSageColorScheme,
        darkColorScheme = NightForestSageColorScheme
    ),
    CLASSIC_GRAY(
        storageKey = "classic_gray",
        displayName = "Classic Gray",
        dayDisplayName = "Light Classic Gray",
        nightDisplayName = "Night Classic Gray",
        lightColorScheme = LightClassicGrayColorScheme,
        darkColorScheme = NightClassicGrayColorScheme
    );

    companion object {
        val DEFAULT: AppThemePalette = COFFEE

        fun fromStorageKey(key: String?): AppThemePalette =
            entries.firstOrNull { it.storageKey == key } ?: DEFAULT
    }
}
