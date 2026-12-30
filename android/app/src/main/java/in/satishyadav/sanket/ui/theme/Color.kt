package `in`.satishyadav.sanket.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// ====================================================================
// Primary Theme (Default): Coffee — "Light Coffee" & "Night Coffee"
// ====================================================================

val LightCoffeeBackground = Color(0xFFF8F3ED)
val LightCoffeeSurface = Color(0xFFEFE6DA)
val LightCoffeePrimary = Color(0xFF6F4E37)
val LightCoffeeOnSurface = Color(0xFF2C1E16)
val LightCoffeeOutline = Color(0xFFDFD2C3)

val LightCoffeeColorScheme = lightColorScheme(
    primary = LightCoffeePrimary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5CFC0),
    onPrimaryContainer = Color(0xFF2D1B10),
    secondary = Color(0xFF8B6B52),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEADCCF),
    onSecondaryContainer = Color(0xFF352318),
    tertiary = Color(0xFF5D6E58),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE5D8),
    onTertiaryContainer = Color(0xFF1D281B),
    background = LightCoffeeBackground,
    onBackground = LightCoffeeOnSurface,
    surface = LightCoffeeSurface,
    onSurface = LightCoffeeOnSurface,
    surfaceVariant = Color(0xFFE8DDD0),
    onSurfaceVariant = Color(0xFF5F4C40),
    surfaceContainerLowest = Color(0xFFFDFBF8),
    surfaceContainerLow = Color(0xFFF4ECE2),
    surfaceContainer = LightCoffeeSurface,
    surfaceContainerHigh = Color(0xFFE7DCD0),
    surfaceContainerHighest = Color(0xFFE0D3C5),
    outline = LightCoffeeOutline,
    outlineVariant = Color(0xFFE8DDD0),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

val NightCoffeeBackground = Color(0xFF18120F)
val NightCoffeeSurface = Color(0xFF261D18)
val NightCoffeePrimary = Color(0xFFC8A27A)
val NightCoffeeOnSurface = Color(0xFFF3ECE4)
val NightCoffeeOutline = Color(0xFF3D2F27)

val NightCoffeeColorScheme = darkColorScheme(
    primary = NightCoffeePrimary,
    onPrimary = Color(0xFF2B1C12),
    primaryContainer = Color(0xFF4E3626),
    onPrimaryContainer = Color(0xFFF2DEC8),
    secondary = Color(0xFFB7997E),
    onSecondary = Color(0xFF2E1F14),
    secondaryContainer = Color(0xFF3F2E23),
    onSecondaryContainer = Color(0xFFEAD8C8),
    tertiary = Color(0xFF9EB598),
    onTertiary = Color(0xFF182616),
    tertiaryContainer = Color(0xFF2E3E2B),
    onTertiaryContainer = Color(0xFFD6E5D2),
    background = NightCoffeeBackground,
    onBackground = NightCoffeeOnSurface,
    surface = NightCoffeeSurface,
    onSurface = NightCoffeeOnSurface,
    surfaceVariant = Color(0xFF312620),
    onSurfaceVariant = Color(0xFFC6B6A8),
    surfaceContainerLowest = Color(0xFF120D0B),
    surfaceContainerLow = Color(0xFF1F1713),
    surfaceContainer = NightCoffeeSurface,
    surfaceContainerHigh = Color(0xFF30251F),
    surfaceContainerHighest = Color(0xFF3B2E27),
    outline = NightCoffeeOutline,
    outlineVariant = Color(0xFF2E231D),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

// ====================================================================
// Secondary Theme 1: Slate Blue (Day & Night)
// ====================================================================

val LightSlateBlueColorScheme = lightColorScheme(
    primary = Color(0xFF355C7D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2E2F0),
    onPrimaryContainer = Color(0xFF102A40),
    secondary = Color(0xFF536F8A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE6F0),
    onSecondaryContainer = Color(0xFF1C2D3D),
    tertiary = Color(0xFF4F6D7A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD7E6EC),
    onTertiaryContainer = Color(0xFF132A33),
    background = Color(0xFFF3F6FA),
    onBackground = Color(0xFF1A2530),
    surface = Color(0xFFE6ECF4),
    onSurface = Color(0xFF1A2530),
    surfaceVariant = Color(0xFFDCE4EE),
    onSurfaceVariant = Color(0xFF465566),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF1F7),
    surfaceContainer = Color(0xFFE6ECF4),
    surfaceContainerHigh = Color(0xFFDDE5EF),
    surfaceContainerHighest = Color(0xFFD4DDE9),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFDCE4EE),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

val NightSlateBlueColorScheme = darkColorScheme(
    primary = Color(0xFF8FB3D9),
    onPrimary = Color(0xFF10263A),
    primaryContainer = Color(0xFF23405B),
    onPrimaryContainer = Color(0xFFD6E6F7),
    secondary = Color(0xFF9CB4CC),
    onSecondary = Color(0xFF1A2A39),
    secondaryContainer = Color(0xFF273748),
    onSecondaryContainer = Color(0xFFD8E5F2),
    tertiary = Color(0xFF8BB8C7),
    onTertiary = Color(0xFF0E2B35),
    tertiaryContainer = Color(0xFF21424E),
    onTertiaryContainer = Color(0xFFCDE5EE),
    background = Color(0xFF0F1620),
    onBackground = Color(0xFFE8EEF5),
    surface = Color(0xFF192330),
    onSurface = Color(0xFFE8EEF5),
    surfaceVariant = Color(0xFF233041),
    onSurfaceVariant = Color(0xFFB0C0D1),
    surfaceContainerLowest = Color(0xFF0A1017),
    surfaceContainerLow = Color(0xFF141D28),
    surfaceContainer = Color(0xFF192330),
    surfaceContainerHigh = Color(0xFF222E3E),
    surfaceContainerHighest = Color(0xFF2B394C),
    outline = Color(0xFF2C3B4F),
    outlineVariant = Color(0xFF222F40),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

// ====================================================================
// Secondary Theme 2: Forest Sage (Day & Night)
// ====================================================================

val LightForestSageColorScheme = lightColorScheme(
    primary = Color(0xFF3F6A4E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCFE4D5),
    onPrimaryContainer = Color(0xFF132E1C),
    secondary = Color(0xFF5A7863),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE7DF),
    onSecondaryContainer = Color(0xFF1D3022),
    tertiary = Color(0xFF6E6B4D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE6E3CE),
    onTertiaryContainer = Color(0xFF272613),
    background = Color(0xFFF2F6F2),
    onBackground = Color(0xFF1B2920),
    surface = Color(0xFFE4ECE5),
    onSurface = Color(0xFF1B2920),
    surfaceVariant = Color(0xFFD9E3DA),
    onSurfaceVariant = Color(0xFF475A4C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFECF2ED),
    surfaceContainer = Color(0xFFE4ECE5),
    surfaceContainerHigh = Color(0xFFDBE5DC),
    surfaceContainerHighest = Color(0xFFD1DDD3),
    outline = Color(0xFFC7D6C9),
    outlineVariant = Color(0xFFD9E3DA),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

val NightForestSageColorScheme = darkColorScheme(
    primary = Color(0xFF94BFA0),
    onPrimary = Color(0xFF142E1C),
    primaryContainer = Color(0xFF284733),
    onPrimaryContainer = Color(0xFFD0E8D7),
    secondary = Color(0xFFA0BDA7),
    onSecondary = Color(0xFF1A2D20),
    secondaryContainer = Color(0xFF293B2F),
    onSecondaryContainer = Color(0xFFD8E6DB),
    tertiary = Color(0xFFC2BE95),
    onTertiary = Color(0xFF292710),
    tertiaryContainer = Color(0xFF413E24),
    onTertiaryContainer = Color(0xFFE6E3C7),
    background = Color(0xFF101713),
    onBackground = Color(0xFFE9F0EA),
    surface = Color(0xFF1B2620),
    onSurface = Color(0xFFE9F0EA),
    surfaceVariant = Color(0xFF25332B),
    onSurfaceVariant = Color(0xFFB2C4B7),
    surfaceContainerLowest = Color(0xFF0B100D),
    surfaceContainerLow = Color(0xFF161F1A),
    surfaceContainer = Color(0xFF1B2620),
    surfaceContainerHigh = Color(0xFF243129),
    surfaceContainerHighest = Color(0xFF2D3C33),
    outline = Color(0xFF2E3E35),
    outlineVariant = Color(0xFF233029),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

// ====================================================================
// Secondary Theme 3: Classic Gray (Day & Night)
// ====================================================================

val LightClassicGrayColorScheme = lightColorScheme(
    primary = Color(0xFF4A4A4A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCDBDB),
    onPrimaryContainer = Color(0xFF1C1C1C),
    secondary = Color(0xFF666666),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E2E2),
    onSecondaryContainer = Color(0xFF242424),
    tertiary = Color(0xFF5A5F66),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDFE2E6),
    onTertiaryContainer = Color(0xFF1E2226),
    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF1E1E1E),
    surface = Color(0xFFEAEAEA),
    onSurface = Color(0xFF1E1E1E),
    surfaceVariant = Color(0xFFE0E0E0),
    onSurfaceVariant = Color(0xFF525252),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F0F0),
    surfaceContainer = Color(0xFFEAEAEA),
    surfaceContainerHigh = Color(0xFFE2E2E2),
    surfaceContainerHighest = Color(0xFFDADADA),
    outline = Color(0xFFD1D1D1),
    outlineVariant = Color(0xFFE0E0E0),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

val NightClassicGrayColorScheme = darkColorScheme(
    primary = Color(0xFFBDBDBD),
    onPrimary = Color(0xFF1A1A1A),
    primaryContainer = Color(0xFF3A3A3A),
    onPrimaryContainer = Color(0xFFEAEAEA),
    secondary = Color(0xFFA6A6A6),
    onSecondary = Color(0xFF1F1F1F),
    secondaryContainer = Color(0xFF333333),
    onSecondaryContainer = Color(0xFFE2E2E2),
    tertiary = Color(0xFFB0B6BE),
    onTertiary = Color(0xFF1D2126),
    tertiaryContainer = Color(0xFF353A40),
    onTertiaryContainer = Color(0xFFDFE4EA),
    background = Color(0xFF121212),
    onBackground = Color(0xFFF0F0F0),
    surface = Color(0xFF1F1F1F),
    onSurface = Color(0xFFF0F0F0),
    surfaceVariant = Color(0xFF2B2B2B),
    onSurfaceVariant = Color(0xFFBDBDBD),
    surfaceContainerLowest = Color(0xFF0C0C0C),
    surfaceContainerLow = Color(0xFF181818),
    surfaceContainer = Color(0xFF1F1F1F),
    surfaceContainerHigh = Color(0xFF2A2A2A),
    surfaceContainerHighest = Color(0xFF343434),
    outline = Color(0xFF383838),
    outlineVariant = Color(0xFF2A2A2A),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)
