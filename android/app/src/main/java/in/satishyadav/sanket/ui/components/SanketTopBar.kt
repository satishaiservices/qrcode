package `in`.satishyadav.sanket.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.satishyadav.sanket.R
import `in`.satishyadav.sanket.ui.theme.ThemeMode

/**
 * Shared global Top App Bar displayed on EVERY screen (Scan, Generate, Settings, History).
 *
 * Layout:
 * - Left: App name "Sanket" (or screen title + back arrow on sub-screens).
 * - Right: ONLY two icons:
 *   1. 3-state Day / Night / Auto ("A") cycling theme toggle icon.
 *   2. Circular "i" (About) icon button.
 */
@Composable
fun SanketTopBar(
    title: String = stringResource(R.string.app_name),
    themeMode: ThemeMode,
    onCycleThemeMode: () -> Unit,
    onAboutClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = false,
    onBackClick: (() -> Unit)? = null,
    overlayOnCamera: Boolean = false
) {
    val containerColor = if (overlayOnCamera) {
        Color.Black.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.background
    }
    val contentColor = if (overlayOnCamera) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val pillBgColor = if (overlayOnCamera) {
        Color.Black.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val pillBorderColor = if (overlayOnCamera) {
        Color.White.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.outline
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton && onBackClick != null) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = contentColor
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Icon 1: 3-state Day / Night / Auto ("A") theme toggle
                val themeDescription = when (themeMode) {
                    ThemeMode.DAY -> "Theme: Day. Tap to switch to Night."
                    ThemeMode.NIGHT -> "Theme: Night. Tap to switch to Auto."
                    ThemeMode.AUTO -> "Theme: Auto (6 AM Day, 6 PM Night). Tap to switch to Day."
                }
                Surface(
                    shape = CircleShape,
                    color = pillBgColor,
                    border = BorderStroke(1.dp, pillBorderColor),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = themeDescription }
                        .clickable(role = Role.Button, onClick = onCycleThemeMode)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when (themeMode) {
                            ThemeMode.DAY -> Icon(
                                imageVector = Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            ThemeMode.NIGHT -> Icon(
                                imageVector = Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            ThemeMode.AUTO -> Text(
                                text = stringResource(R.string.theme_mode_auto_short),
                                color = contentColor,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                // Icon 2: Circular "i" (About) icon button — permanently fixed top-right
                Surface(
                    shape = CircleShape,
                    color = pillBgColor,
                    border = BorderStroke(1.dp, pillBorderColor),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = "About Sanket" }
                        .clickable(role = Role.Button, onClick = onAboutClick)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Cycles theme mode in order: Auto -> Day -> Night -> Auto. */
fun ThemeMode.nextMode(): ThemeMode = when (this) {
    ThemeMode.AUTO -> ThemeMode.DAY
    ThemeMode.DAY -> ThemeMode.NIGHT
    ThemeMode.NIGHT -> ThemeMode.AUTO
}
