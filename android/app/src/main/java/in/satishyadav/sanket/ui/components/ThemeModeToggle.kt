package `in`.satishyadav.sanket.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.satishyadav.sanket.R
import `in`.satishyadav.sanket.ui.theme.ThemeMode

/**
 * Three-state Sun / Moon / Auto ("A") segmented toggle.
 */
@Composable
fun ThemeModeToggle(
    selectedMode: ThemeMode,
    onModeSelected: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThemeModeSegment(
                isSelected = selectedMode == ThemeMode.DAY,
                contentDescriptionText = stringResource(R.string.cd_theme_mode_day),
                onClick = { onModeSelected(ThemeMode.DAY) }
            ) { contentColor ->
                Icon(
                    imageVector = Icons.Rounded.LightMode,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            ThemeModeSegment(
                isSelected = selectedMode == ThemeMode.NIGHT,
                contentDescriptionText = stringResource(R.string.cd_theme_mode_night),
                onClick = { onModeSelected(ThemeMode.NIGHT) }
            ) { contentColor ->
                Icon(
                    imageVector = Icons.Rounded.DarkMode,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            ThemeModeSegment(
                isSelected = selectedMode == ThemeMode.AUTO,
                contentDescriptionText = stringResource(R.string.cd_theme_mode_auto),
                onClick = { onModeSelected(ThemeMode.AUTO) }
            ) { contentColor ->
                Text(
                    text = stringResource(R.string.theme_mode_auto_short),
                    color = contentColor,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun ThemeModeSegment(
    isSelected: Boolean,
    contentDescriptionText: String,
    onClick: () -> Unit,
    content: @Composable (contentColor: Color) -> Unit
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "themeToggleBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "themeToggleContent"
    )

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(backgroundColor)
            .semantics {
                contentDescription = contentDescriptionText
                selected = isSelected
            }
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content(contentColor)
    }
}
