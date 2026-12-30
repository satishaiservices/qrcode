package `in`.satishyadav.sanket.ui.generate

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import java.util.Locale

private val DEFAULT_SWATCHES = listOf(
    0xFF000000.toInt(),
    0xFFFFFFFF.toInt(),
    0xFF6F4E37.toInt(),
    0xFF2C1E16.toInt(),
    0xFFF8F3ED.toInt(),
    0xFFEFE6DA.toInt(),
    0xFF355C7D.toInt(),
    0xFF3F6A4E.toInt(),
    0xFF8C1D18.toInt(),
    0xFF18120F.toInt()
)

/**
 * Reusable Color Picker row with quick preset swatches, direct Hex code input (`#RRGGBB`),
 * and an expandable RGB slider dialog.
 */
@Composable
fun ColorPickerControl(
    label: String,
    colorArgb: Int,
    onColorChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    swatches: List<Int> = DEFAULT_SWATCHES
) {
    var hexInput by remember { mutableStateOf(formatHex(colorArgb)) }
    var hexError by remember { mutableStateOf(false) }
    var showSliderDialog by remember { mutableStateOf(false) }

    LaunchedEffect(colorArgb) {
        val formatted = formatHex(colorArgb)
        if (!hexInput.equals(formatted, ignoreCase = true)) {
            hexInput = formatted
            hexError = false
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(colorArgb).copy(alpha = if (enabled) 1f else 0.35f))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    }
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val cleaned = raw.trim().uppercase(Locale.ROOT)
                            .let { if (it.startsWith("#")) it else "#$it" }
                            .take(7)
                        hexInput = cleaned
                        val parsed = parseHexColor(cleaned)
                        if (parsed != null) {
                            hexError = false
                            onColorChange(parsed)
                        } else {
                            hexError = cleaned.length > 1
                        }
                    },
                    enabled = enabled,
                    singleLine = true,
                    isError = hexError,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.width(116.dp)
                )
                IconButton(
                    onClick = { showSliderDialog = true },
                    enabled = enabled
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Open $label RGB sliders"
                    )
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(swatches) { swatch ->
                val isSelected = (swatch and 0x00FFFFFF) == (colorArgb and 0x00FFFFFF)
                Surface(
                    shape = CircleShape,
                    color = Color(swatch).copy(alpha = if (enabled) 1f else 0.35f),
                    border = BorderStroke(
                        width = if (isSelected) 2.5.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(enabled = enabled) {
                            onColorChange(swatch or 0xFF000000.toInt())
                        }
                ) {}
            }
        }
    }

    if (showSliderDialog) {
        RgbColorPickerDialog(
            title = "$label Color",
            initialColorArgb = colorArgb,
            onDismiss = { showSliderDialog = false },
            onConfirm = { picked ->
                onColorChange(picked)
                showSliderDialog = false
            }
        )
    }
}

@Composable
private fun RgbColorPickerDialog(
    title: String,
    initialColorArgb: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var red by remember { mutableFloatStateOf(((initialColorArgb shr 16) and 0xFF).toFloat()) }
    var green by remember { mutableFloatStateOf(((initialColorArgb shr 8) and 0xFF).toFloat()) }
    var blue by remember { mutableFloatStateOf((initialColorArgb and 0xFF).toFloat()) }

    val previewColor = Color(
        red = red.toInt(),
        green = green.toInt(),
        blue = blue.toInt()
    )
    val hex = formatHex(previewColor.toArgb())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .size(height = 48.dp, width = 200.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = previewColor,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val luma = (0.299 * red + 0.587 * green + 0.114 * blue)
                        Text(
                            text = hex,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = if (luma > 140) Color.Black else Color.White
                        )
                    }
                }

                ChannelSlider("R", red, { red = it }, Color(0xFFD32F2F))
                ChannelSlider("G", green, { green = it }, Color(0xFF388E3C))
                ChannelSlider("B", blue, { blue = it }, Color(0xFF1976D2))
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(previewColor.toArgb() or 0xFF000000.toInt()) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ChannelSlider(
    channel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    tint: Color
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(channel, style = MaterialTheme.typography.labelMedium, color = tint)
            Text(value.toInt().toString(), style = MaterialTheme.typography.labelSmall)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..255f
        )
    }
}

private fun formatHex(colorArgb: Int): String =
    String.format(Locale.ROOT, "#%06X", colorArgb and 0x00FFFFFF)

private fun parseHexColor(input: String): Int? {
    val clean = input.removePrefix("#")
    if (clean.length != 6) return null
    val rgb = clean.toIntOrNull(16) ?: return null
    return (0xFF shl 24) or rgb
}
