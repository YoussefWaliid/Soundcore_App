package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAudioMateColors

@Composable
fun batterySemanticColor(level: Int?, isCharging: Boolean): Color {
    val semanticColors = LocalAudioMateColors.current
    return when {
        level == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
        level <= 10 -> MaterialTheme.colorScheme.error
        level <= 20 -> semanticColors.warning
        isCharging -> semanticColors.connected
        else -> semanticColors.connected
    }
}

@Composable
fun EarbudBatteryGraphic(
    level: Int?,
    isCharging: Boolean,
    isLeft: Boolean,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val detailColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    val fillColor = batterySemanticColor(level, isCharging)

    val targetFraction = ((level ?: 0).coerceIn(0, 100)) / 100f
    val animatedFraction by animateFloatAsState(
        targetValue = if (level != null) targetFraction else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "earbud_fill"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        fun sx(normX: Float): Float = if (isLeft) normX * w else (1f - normX) * w

        // Modern stem-style earbud silhouette:
        // Acoustic head on top curving inward toward the ear, sleek stem extending down on the outer edge.
        val budPath = Path().apply {
            val headLeft = if (isLeft) 0.16f * w else 0.10f * w
            val headRight = if (isLeft) 0.90f * w else 0.84f * w
            val headRect = RoundRect(
                rect = Rect(
                    left = headLeft,
                    top = 0.06f * h,
                    right = headRight,
                    bottom = 0.46f * h
                ),
                cornerRadius = CornerRadius(0.24f * w, 0.24f * w)
            )

            val stemLeft = if (isLeft) 0.20f * w else 0.52f * w
            val stemRight = if (isLeft) 0.48f * w else 0.80f * w
            val stemRect = RoundRect(
                rect = Rect(
                    left = stemLeft,
                    top = 0.24f * h,
                    right = stemRight,
                    bottom = 0.94f * h
                ),
                cornerRadius = CornerRadius(0.14f * w, 0.14f * w)
            )

            val headPath = Path().apply { addRoundRect(headRect) }
            val stemPath = Path().apply { addRoundRect(stemRect) }
            op(headPath, stemPath, PathOperation.Union)
        }

        // Background track
        drawPath(path = budPath, color = trackColor)

        // Bottom-to-top liquid fill
        if (animatedFraction > 0f) {
            val topY = h * (1f - animatedFraction)
            clipPath(budPath) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(fillColor, fillColor.copy(alpha = 0.82f)),
                        startY = topY,
                        endY = h
                    ),
                    topLeft = Offset(0f, topY),
                    size = Size(w, h - topY)
                )
            }
        }

        // Subtle acoustic nozzle & sensor ring details
        drawCircle(
            color = detailColor,
            radius = 0.075f * w,
            center = Offset(sx(0.68f), 0.26f * h),
            style = Stroke(width = 1.3.dp.toPx())
        )
        drawLine(
            color = detailColor,
            start = Offset(sx(0.34f), 0.46f * h),
            end = Offset(sx(0.34f), 0.78f * h),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Crisp outer silhouette border
        drawPath(
            path = budPath,
            color = outlineColor,
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

@Composable
fun ChargingCaseBatteryGraphic(
    level: Int?,
    isCharging: Boolean,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalAudioMateColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val seamColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    val fillColor = batterySemanticColor(level, isCharging)

    val targetFraction = ((level ?: 0).coerceIn(0, 100)) / 100f
    val animatedFraction by animateFloatAsState(
        targetValue = if (level != null) targetFraction else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "case_fill"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val casePath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(
                        left = 0.08f * w,
                        top = 0.06f * h,
                        right = 0.92f * w,
                        bottom = 0.94f * h
                    ),
                    cornerRadius = CornerRadius(0.26f * w, 0.26f * w)
                )
            )
        }

        // Background track
        drawPath(path = casePath, color = trackColor)

        // Bottom-to-top liquid fill
        if (animatedFraction > 0f) {
            val topY = h * (1f - animatedFraction)
            clipPath(casePath) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(fillColor, fillColor.copy(alpha = 0.82f)),
                        startY = topY,
                        endY = h
                    ),
                    topLeft = Offset(0f, topY),
                    size = Size(w, h - topY)
                )
            }
        }

        // Subtle lid seam across upper third
        val seamY = 0.35f * h
        drawLine(
            color = seamColor,
            start = Offset(0.10f * w, seamY),
            end = Offset(0.90f * w, seamY),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Front LED indicator dot
        val ledColor = when {
            isCharging -> semanticColors.connected
            level != null && level <= 20 -> semanticColors.warning
            level != null -> Color.White.copy(alpha = 0.9f)
            else -> seamColor
        }
        drawCircle(
            color = ledColor,
            radius = 0.045f * w,
            center = Offset(0.50f * w, 0.47f * h)
        )

        // Crisp outer silhouette border
        drawPath(
            path = casePath,
            color = outlineColor,
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
}

@Composable
fun SingleHeadphoneBatteryGraphic(
    level: Int?,
    isCharging: Boolean,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val fillColor = batterySemanticColor(level, isCharging)

    val targetFraction = ((level ?: 0).coerceIn(0, 100)) / 100f
    val animatedFraction by animateFloatAsState(
        targetValue = if (level != null) targetFraction else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "headphone_fill"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Over-ear headphone silhouette: arched headband + left/right cushioned earcups
        val headphonePath = Path().apply {
            val bandOuter = Path().apply {
                addArc(
                    oval = Rect(0.14f * w, 0.08f * h, 0.86f * w, 0.90f * h),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 180f
                )
                lineTo(0.76f * w, 0.49f * h)
                arcTo(
                    rect = Rect(0.24f * w, 0.19f * h, 0.76f * w, 0.79f * h),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = -180f,
                    forceMoveTo = false
                )
                close()
            }

            val leftCup = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(0.08f * w, 0.44f * h, 0.30f * w, 0.88f * h),
                        cornerRadius = CornerRadius(0.11f * w, 0.11f * w)
                    )
                )
            }

            val rightCup = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(0.70f * w, 0.44f * h, 0.92f * w, 0.88f * h),
                        cornerRadius = CornerRadius(0.11f * w, 0.11f * w)
                    )
                )
            }

            val withLeft = Path().apply { op(bandOuter, leftCup, PathOperation.Union) }
            op(withLeft, rightCup, PathOperation.Union)
        }

        drawPath(path = headphonePath, color = trackColor)

        if (animatedFraction > 0f) {
            val topY = h * (1f - animatedFraction)
            clipPath(headphonePath) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(fillColor, fillColor.copy(alpha = 0.82f)),
                        startY = topY,
                        endY = h
                    ),
                    topLeft = Offset(0f, topY),
                    size = Size(w, h - topY)
                )
            }
        }

        drawPath(
            path = headphonePath,
            color = outlineColor,
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}
