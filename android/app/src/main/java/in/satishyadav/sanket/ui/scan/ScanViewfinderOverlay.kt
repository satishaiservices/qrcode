package `in`.satishyadav.sanket.ui.scan

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Adaptive viewfinder focus overlay drawn without offscreen `saveLayer` (battery-friendly):
 * - [ScanMode.QR]: crisp square rounded brackets.
 * - [ScanMode.BARCODE]: wide horizontal rectangle rounded brackets.
 */
@Composable
fun ScanViewfinderOverlay(
    scanMode: ScanMode,
    modifier: Modifier = Modifier,
    bracketColor: Color = MaterialTheme.colorScheme.primary
) {
    // Animate smoothly between QR square (1.0) and wide Barcode horizontal rectangle (0.42).
    val heightRatio by animateFloatAsState(
        targetValue = if (scanMode == ScanMode.QR) 1f else 0.42f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "viewfinderAspect"
    )
    val widthFraction by animateFloatAsState(
        targetValue = if (scanMode == ScanMode.QR) 0.68f else 0.84f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "viewfinderWidth"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val frameWidth = (size.width * widthFraction).coerceAtMost(size.height * 0.62f / heightRatio.coerceAtLeast(0.35f))
            val frameHeight = frameWidth * heightRatio
            val left = (size.width - frameWidth) / 2f
            val top = (size.height - frameHeight) / 2f - size.height * 0.04f
            val right = left + frameWidth
            val bottom = top + frameHeight
            val cornerRadius = 22.dp.toPx()

            // EvenOdd path cuts out the clear focus window without an offscreen saveLayer.
            val maskPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                addRoundRect(
                    RoundRect(
                        rect = Rect(left, top, right, bottom),
                        cornerRadius = CornerRadius(cornerRadius, cornerRadius)
                    )
                )
            }
            drawPath(path = maskPath, color = Color.Black.copy(alpha = 0.52f))

            // Draw crisp rounded corner brackets.
            val strokeWidth = 4.dp.toPx()
            val legLength = (frameHeight * 0.24f).coerceIn(24.dp.toPx(), 42.dp.toPx())
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            val arcDiameter = cornerRadius * 2f

            // Top-left
            drawArc(
                color = bracketColor,
                startAngle = 180f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(left, top),
                size = Size(arcDiameter, arcDiameter),
                style = stroke
            )
            drawLine(bracketColor, Offset(left, top + cornerRadius), Offset(left, top + legLength), strokeWidth, StrokeCap.Round)
            drawLine(bracketColor, Offset(left + cornerRadius, top), Offset(left + legLength, top), strokeWidth, StrokeCap.Round)

            // Top-right
            drawArc(
                color = bracketColor,
                startAngle = 270f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(right - arcDiameter, top),
                size = Size(arcDiameter, arcDiameter),
                style = stroke
            )
            drawLine(bracketColor, Offset(right - legLength, top), Offset(right - cornerRadius, top), strokeWidth, StrokeCap.Round)
            drawLine(bracketColor, Offset(right, top + cornerRadius), Offset(right, top + legLength), strokeWidth, StrokeCap.Round)

            // Bottom-left
            drawArc(
                color = bracketColor,
                startAngle = 90f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(left, bottom - arcDiameter),
                size = Size(arcDiameter, arcDiameter),
                style = stroke
            )
            drawLine(bracketColor, Offset(left, bottom - legLength), Offset(left, bottom - cornerRadius), strokeWidth, StrokeCap.Round)
            drawLine(bracketColor, Offset(left + cornerRadius, bottom), Offset(left + legLength, bottom), strokeWidth, StrokeCap.Round)

            // Bottom-right
            drawArc(
                color = bracketColor,
                startAngle = 0f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(right - arcDiameter, bottom - arcDiameter),
                size = Size(arcDiameter, arcDiameter),
                style = stroke
            )
            drawLine(bracketColor, Offset(right - legLength, bottom), Offset(right - cornerRadius, bottom), strokeWidth, StrokeCap.Round)
            drawLine(bracketColor, Offset(right, bottom - legLength), Offset(right, bottom - cornerRadius), strokeWidth, StrokeCap.Round)
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 148.dp),
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.56f)
        ) {
            Text(
                text = if (scanMode == ScanMode.QR) {
                    "Point camera at a QR code"
                } else {
                    "Align barcode inside the frame"
                },
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}
