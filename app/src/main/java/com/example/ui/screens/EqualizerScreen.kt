package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.audio.EqualizerEngineStatus
import com.example.data.CompanionSettings
import com.example.data.EqPreset
import com.example.ui.theme.LocalStudioColors

@Composable
fun EqualizerScreen(
    settings: CompanionSettings,
    engineStatus: EqualizerEngineStatus,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onUpdateBand: (Int, Int) -> Unit,
    onUpdateBassBoost: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, studioColors.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Equalizer,
                            contentDescription = "System-wide Equalizer",
                            tint = if (settings.eqEnabled) studioColors.cyanGlow else studioColors.mutedText
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Global 5-Band EQ",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = engineStatus.statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (engineStatus.isHardwareAttached) {
                                studioColors.emeraldActive
                            } else {
                                studioColors.amberWarning
                            }
                        )
                    }

                    Switch(
                        checked = settings.eqEnabled,
                        onCheckedChange = onToggleEq,
                        modifier = Modifier.testTag("eq_master_switch")
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SOUND PRESETS",
                    style = MaterialTheme.typography.labelMedium,
                    color = studioColors.mutedText
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqPreset.entries.forEach { preset ->
                        val selected = settings.eqPreset == preset
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectPreset(preset) },
                            label = { Text(preset.displayName) },
                            modifier = Modifier.testTag("eq_preset_${preset.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = studioColors.cyanGlow
                            )
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, studioColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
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
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Frequency Response Curve",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (settings.eqEnabled) "ACTIVE" else "BYPASSED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (settings.eqEnabled) studioColors.cyanGlow else studioColors.mutedText
                        )
                    }

                    FrequencyCurveVisualizer(
                        bandLevelsMb = settings.bandLevelsMb,
                        minMb = engineStatus.bands.firstOrNull()?.minLevelMb ?: -1500,
                        maxMb = engineStatus.bands.firstOrNull()?.maxLevelMb ?: 1500,
                        enabled = settings.eqEnabled
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        engineStatus.bands.forEachIndexed { index, spec ->
                            val currentMb = settings.bandLevelsMb.getOrElse(index) { 0 }
                            val dbString = String.format("%+.1f dB", currentMb / 100f)

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = dbString,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (settings.eqEnabled) studioColors.cyanGlow else studioColors.mutedText
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                VerticalEqSlider(
                                    value = currentMb.toFloat(),
                                    valueRange = spec.minLevelMb.toFloat()..spec.maxLevelMb.toFloat(),
                                    enabled = settings.eqEnabled,
                                    onValueChange = { newVal ->
                                        onUpdateBand(index, newVal.toInt())
                                    },
                                    modifier = Modifier
                                        .height(160.dp)
                                        .testTag("eq_band_slider_$index")
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = spec.frequencyLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, studioColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            Icon(
                                imageVector = Icons.Filled.Speaker,
                                contentDescription = "Bass Boost",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Sub-Bass Boost",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${settings.bassBoostStrength / 10}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (settings.eqEnabled) studioColors.cyanGlow else studioColors.mutedText
                        )
                    }

                    Slider(
                        value = settings.bassBoostStrength.toFloat(),
                        onValueChange = { onUpdateBassBoost(it.toInt()) },
                        valueRange = 0f..1000f,
                        enabled = settings.eqEnabled,
                        modifier = Modifier.testTag("bass_boost_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = studioColors.cyanGlow,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = studioColors.cardBorder
                        )
                    )
                    Text(
                        text = "Applies hardware low-frequency boost across Spotify, YouTube, and local players.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FrequencyCurveVisualizer(
    bandLevelsMb: List<Int>,
    minMb: Int,
    maxMb: Int,
    enabled: Boolean
) {
    val studioColors = LocalStudioColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val accentColor = if (enabled) studioColors.cyanGlow else studioColors.mutedText
    val gridColor = studioColors.cardBorder

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        val midY = size.height / 2f
        drawLine(
            color = gridColor,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        )

        val rangeSpan = (maxMb - minMb).coerceAtLeast(1).toFloat()
        val points = bandLevelsMb.mapIndexed { idx, mb ->
            val x = if (bandLevelsMb.size <= 1) size.width / 2f
            else (idx.toFloat() / (bandLevelsMb.size - 1)) * size.width
            val normalized = ((mb - minMb) / rangeSpan).coerceIn(0f, 1f)
            val y = size.height - (normalized * size.height)
            Offset(x, y)
        }

        if (points.size >= 2) {
            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.size - 1) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, size.height)
                lineTo(points.first().x, size.height)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (enabled) 0.28f else 0.08f),
                        Color.Transparent
                    )
                )
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
            points.forEach { pt ->
                drawCircle(color = primaryColor, radius = 4.dp.toPx(), center = pt)
                drawCircle(color = accentColor, radius = 2.dp.toPx(), center = pt)
            }
        }
    }
}

@Composable
private fun VerticalEqSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = studioColors.cyanGlow,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = studioColors.cardBorder
        ),
        modifier = modifier
            .graphicsLayer {
                rotationZ = 270f
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxWidth
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.place(
                        x = -(placeable.width / 2 - placeable.height / 2),
                        y = -(placeable.height / 2 - placeable.width / 2)
                    )
                }
            }
    )
}
