package com.signalmonitor.app.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ScreenRotationAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signalmonitor.app.gnss.GnssDecoder
import com.signalmonitor.app.model.CompassAccuracy
import com.signalmonitor.app.model.SatelliteConstellation
import com.signalmonitor.app.model.SatelliteInfo
import com.signalmonitor.app.ui.i18n.LocalAppStrings
import com.signalmonitor.app.ui.theme.SignalExcellentColor
import com.signalmonitor.app.ui.theme.SignalFairColor
import com.signalmonitor.app.ui.theme.SignalGoodColor
import com.signalmonitor.app.ui.theme.SignalPoorColor
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun constellationColor(constellation: SatelliteConstellation): Color = when (constellation) {
    SatelliteConstellation.BEIDOU -> Color(0xFFE53935)
    SatelliteConstellation.GPS -> Color(0xFF1E88E5)
    SatelliteConstellation.GLONASS -> Color(0xFF2E9E6B)
    SatelliteConstellation.GALILEO -> Color(0xFF8E24AA)
    SatelliteConstellation.QZSS -> Color(0xFF00ACC1)
    SatelliteConstellation.NAVIC -> Color(0xFFF57C00)
    SatelliteConstellation.SBAS -> Color(0xFF546E7A)
    SatelliteConstellation.UNKNOWN -> Color(0xFF757575)
}

fun cn0QualityColor(cn0DbHz: Float): Color = when {
    cn0DbHz >= 35f -> SignalExcellentColor
    cn0DbHz >= 25f -> SignalGoodColor
    cn0DbHz >= 15f -> SignalFairColor
    else -> SignalPoorColor
}

@Immutable
private data class PlottedSatellite(
    val unitX: Float,
    val unitY: Float,
    val color: Color,
    val shortId: String,
    val usedInFix: Boolean,
    val highlighted: Boolean
)

/**
 * Circular satellite sky-plot radar card featuring:
 * - Tilt-compensated True-North / Magnetic-North live compass rotation
 * - 1-tap toggle between Heading-Up (rotating) and North-Up (fixed North)
 * - Magnetic interference calibration warning when accuracy drops
 */
@Composable
fun SatelliteSkyPlotCard(
    satellites: List<SatelliteInfo>,
    azimuthFlow: StateFlow<Float>,
    compassAccuracyFlow: StateFlow<CompassAccuracy>,
    isTrueNorthFlow: StateFlow<Boolean>,
    hasCompassSensor: Boolean,
    selectedConstellation: SatelliteConstellation?,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var lockNorthUp by remember { mutableStateOf(false) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    val plottedSatellites = remember(satellites, selectedConstellation) {
        val sorted = satellites.sortedBy { it.usedInFix }
        ArrayList<PlottedSatellite>(sorted.size).apply {
            for (sat in sorted) {
                val rFrac = 1f - sat.elevationDegrees.coerceIn(0f, 90f) / 90f
                val azimRad = Math.toRadians((sat.azimuthDegrees - 90f).toDouble())
                val highlighted = selectedConstellation == null || sat.constellation == selectedConstellation
                add(
                    PlottedSatellite(
                        unitX = (rFrac * cos(azimRad)).toFloat(),
                        unitY = (rFrac * sin(azimRad)).toFloat(),
                        color = constellationColor(sat.constellation),
                        shortId = sat.shortId,
                        usedInFix = sat.usedInFix,
                        highlighted = highlighted
                    )
                )
            }
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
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
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = null,
                        tint = primaryColor
                    )
                    Text(
                        text = strings.skyPlotTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = onSurfaceColor
                    )
                }

                // 1-tap toggle between Heading-Up (rotating) and North-Up (fixed)
                if (hasCompassSensor) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { lockNorthUp = !lockNorthUp },
                        shape = RoundedCornerShape(50),
                        color = if (lockNorthUp) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (lockNorthUp) Icons.Rounded.Lock else Icons.Rounded.ScreenRotationAlt,
                                contentDescription = null,
                                tint = if (lockNorthUp) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (lockNorthUp) strings.northUpLockLabel else strings.headingUpLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (lockNorthUp) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            CompassHeadingRow(
                azimuthFlow = azimuthFlow,
                isTrueNorthFlow = isTrueNorthFlow,
                compassAccuracyFlow = compassAccuracyFlow,
                hasCompassSensor = hasCompassSensor
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                SkyPlotCanvas(
                    plottedSatellites = plottedSatellites,
                    azimuthFlow = azimuthFlow,
                    lockNorthUp = lockNorthUp || !hasCompassSensor,
                    northLabel = strings.northShort,
                    eastLabel = strings.eastShort,
                    southLabel = strings.southShort,
                    westLabel = strings.westShort
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(primaryColor)
                        )
                        Text(
                            text = strings.legendUsed,
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(outlineVariant)
                        )
                        Text(
                            text = strings.legendTracking,
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = strings.legendElevation,
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CompassHeadingRow(
    azimuthFlow: StateFlow<Float>,
    isTrueNorthFlow: StateFlow<Boolean>,
    compassAccuracyFlow: StateFlow<CompassAccuracy>,
    hasCompassSensor: Boolean
) {
    val strings = LocalAppStrings.current
    val azimuth by azimuthFlow.collectAsStateWithLifecycle()
    val isTrueNorth by isTrueNorthFlow.collectAsStateWithLifecycle()
    val accuracy by compassAccuracyFlow.collectAsStateWithLifecycle()

    val normHeading = (((azimuth % 360f) + 360f) % 360f).roundToInt() % 360
    val cardinalLabel = strings.azimuthToCardinal(azimuth)
    val needsCalibration = hasCompassSensor &&
        (accuracy == CompassAccuracy.LOW || accuracy == CompassAccuracy.UNRELIABLE)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = if (hasCompassSensor) {
                        strings.headingReadout(normHeading, cardinalLabel)
                    } else {
                        strings.noCompassSensor
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            if (hasCompassSensor) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isTrueNorth) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = if (isTrueNorth) strings.trueNorthTag else strings.magneticNorthTag,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isTrueNorth) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (needsCalibration) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = strings.compassCalibrateWarning,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun SkyPlotCanvas(
    plottedSatellites: List<PlottedSatellite>,
    azimuthFlow: StateFlow<Float>,
    lockNorthUp: Boolean,
    northLabel: String,
    eastLabel: String,
    southLabel: String,
    westLabel: String
) {
    val azimuthDegrees by azimuthFlow.collectAsStateWithLifecycle()
    val targetAngle = if (lockNorthUp) 0f else azimuthDegrees

    var continuousHeading by remember { mutableFloatStateOf(targetAngle) }
    LaunchedEffect(targetAngle) {
        val currentWrapped = ((continuousHeading % 360f) + 360f) % 360f
        continuousHeading += GnssDecoder.shortestAngleDelta(currentWrapped, targetAngle)
    }
    val smoothHeadingState = animateFloatAsState(
        targetValue = continuousHeading,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 260f
        ),
        label = "skyplot_compass_rotation"
    )

    val density = LocalDensity.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceContainerHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val surfaceContainerLowest = MaterialTheme.colorScheme.surfaceContainerLowest
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val northAccentColor = Color(0xFFE53935)

    val tickCosSin = remember {
        Array(72) { i ->
            val deg = i * 5
            val rad = Math.toRadians((deg - 90).toDouble())
            cos(rad).toFloat() to sin(rad).toFloat()
        }
    }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }
    val pointerPath = remember { Path() }

    val cardinalPaint = remember(onSurfaceColor, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = with(density) { 14.dp.toPx() }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = onSurfaceColor.toArgb()
        }
    }
    val northPaint = remember(northAccentColor, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = with(density) { 15.dp.toPx() }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = northAccentColor.toArgb()
        }
    }
    val elevLabelPaint = remember(onSurfaceVariant, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = with(density) { 9.5.dp.toPx() }
            color = onSurfaceVariant.copy(alpha = 0.72f).toArgb()
        }
    }
    val satLabelPaint = remember(onSurfaceColor, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = with(density) { 9.dp.toPx() }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = onSurfaceColor.toArgb()
        }
    }

    val showAllLabels = plottedSatellites.size <= 28

    Canvas(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .aspectRatio(1f)
    ) {
        val smoothHeading = smoothHeadingState.value

        val center = Offset(size.width / 2f, size.height / 2f)
        val outerBezelRadius = size.minDimension / 2f - 10.dp.toPx()
        val labelRingRadius = outerBezelRadius - 17.dp.toPx()
        val radarRadius = outerBezelRadius - 32.dp.toPx()

        val pointerTipY = center.y - outerBezelRadius - 8.dp.toPx()
        val pointerBaseY = center.y - outerBezelRadius - 1.dp.toPx()
        val pointerHalfW = 5.5.dp.toPx()
        pointerPath.reset()
        pointerPath.moveTo(center.x, pointerTipY)
        pointerPath.lineTo(center.x - pointerHalfW, pointerBaseY)
        pointerPath.lineTo(center.x + pointerHalfW, pointerBaseY)
        pointerPath.close()
        drawPath(path = pointerPath, color = northAccentColor)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.08f),
                    surfaceContainerHigh.copy(alpha = 0.65f)
                ),
                center = center,
                radius = outerBezelRadius
            ),
            radius = outerBezelRadius,
            center = center
        )

        drawCircle(
            color = outlineVariant.copy(alpha = 0.7f),
            radius = outerBezelRadius,
            center = center,
            style = Stroke(width = 1.4.dp.toPx())
        )

        rotate(degrees = -smoothHeading, pivot = center) {
            val majorTick = 7.dp.toPx()
            val mediumTick = 5.dp.toPx()
            val minorTick = 2.8.dp.toPx()
            val majorStroke = 2.dp.toPx()
            val minorStroke = 1.dp.toPx()

            for (i in 0 until 72) {
                val deg = i * 5
                val isMajor = deg % 90 == 0
                val isMedium = deg % 30 == 0
                val tickLen = when {
                    isMajor -> majorTick
                    isMedium -> mediumTick
                    else -> minorTick
                }
                val startR = outerBezelRadius - tickLen
                val (cosR, sinR) = tickCosSin[i]
                drawLine(
                    color = when {
                        deg == 0 -> northAccentColor
                        isMajor -> onSurfaceColor.copy(alpha = 0.75f)
                        isMedium -> onSurfaceVariant.copy(alpha = 0.55f)
                        else -> outlineVariant.copy(alpha = 0.5f)
                    },
                    start = Offset(center.x + startR * cosR, center.y + startR * sinR),
                    end = Offset(center.x + outerBezelRadius * cosR, center.y + outerBezelRadius * sinR),
                    strokeWidth = if (isMajor) majorStroke else minorStroke
                )
            }

            drawCircle(
                color = outlineVariant.copy(alpha = 0.75f),
                radius = radarRadius,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = outlineVariant.copy(alpha = 0.55f),
                radius = radarRadius * (2f / 3f),
                center = center,
                style = Stroke(width = 1.dp.toPx(), pathEffect = dashEffect)
            )
            drawCircle(
                color = outlineVariant.copy(alpha = 0.55f),
                radius = radarRadius * (1f / 3f),
                center = center,
                style = Stroke(width = 1.dp.toPx(), pathEffect = dashEffect)
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.45f),
                radius = 2.8.dp.toPx(),
                center = center
            )

            drawLine(
                color = outlineVariant.copy(alpha = 0.6f),
                start = Offset(center.x - radarRadius, center.y),
                end = Offset(center.x + radarRadius, center.y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
            drawLine(
                color = outlineVariant.copy(alpha = 0.6f),
                start = Offset(center.x, center.y - radarRadius),
                end = Offset(center.x, center.y + radarRadius),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
            val diag = radarRadius * 0.70710677f
            drawLine(
                color = outlineVariant.copy(alpha = 0.28f),
                start = Offset(center.x - diag, center.y - diag),
                end = Offset(center.x + diag, center.y + diag),
                strokeWidth = 0.8.dp.toPx(),
                pathEffect = dashEffect
            )
            drawLine(
                color = outlineVariant.copy(alpha = 0.28f),
                start = Offset(center.x + diag, center.y - diag),
                end = Offset(center.x - diag, center.y + diag),
                strokeWidth = 0.8.dp.toPx(),
                pathEffect = dashEffect
            )

            val northOffY = -(northPaint.descent() + northPaint.ascent()) / 2f
            val cardOffY = -(cardinalPaint.descent() + cardinalPaint.ascent()) / 2f
            val nativeCanvas = drawContext.canvas.nativeCanvas

            rotate(degrees = smoothHeading, pivot = Offset(center.x, center.y - labelRingRadius)) {
                nativeCanvas.drawText(northLabel, center.x, center.y - labelRingRadius + northOffY, northPaint)
            }
            rotate(degrees = smoothHeading, pivot = Offset(center.x + labelRingRadius, center.y)) {
                nativeCanvas.drawText(eastLabel, center.x + labelRingRadius, center.y + cardOffY, cardinalPaint)
            }
            rotate(degrees = smoothHeading, pivot = Offset(center.x, center.y + labelRingRadius)) {
                nativeCanvas.drawText(southLabel, center.x, center.y + labelRingRadius + cardOffY, cardinalPaint)
            }
            rotate(degrees = smoothHeading, pivot = Offset(center.x - labelRingRadius, center.y)) {
                nativeCanvas.drawText(westLabel, center.x - labelRingRadius, center.y + cardOffY, cardinalPaint)
            }

            val e30y = center.y - radarRadius * (2f / 3f) + 10.dp.toPx()
            rotate(degrees = smoothHeading, pivot = Offset(center.x, e30y)) {
                nativeCanvas.drawText("30°", center.x, e30y, elevLabelPaint)
            }
            val e60y = center.y - radarRadius * (1f / 3f) + 10.dp.toPx()
            rotate(degrees = smoothHeading, pivot = Offset(center.x, e60y)) {
                nativeCanvas.drawText("60°", center.x, e60y, elevLabelPaint)
            }

            val usedRadius = 6.dp.toPx()
            val trackRadius = 4.8.dp.toPx()
            val haloExtra = 3.5.dp.toPx()
            val innerWhiteRadius = 1.8.dp.toPx()
            val hollowStroke = Stroke(width = 1.8.dp.toPx())
            val labelOffsetPx = 9.5.dp.toPx()

            for (i in plottedSatellites.indices) {
                val sat = plottedSatellites[i]
                val itemAlpha = if (sat.highlighted) 1f else 0.16f
                val baseColor = sat.color.copy(alpha = itemAlpha)
                val pos = Offset(
                    center.x + sat.unitX * radarRadius,
                    center.y + sat.unitY * radarRadius
                )
                val dotR = if (sat.usedInFix) usedRadius else trackRadius

                if (sat.usedInFix) {
                    drawCircle(
                        color = baseColor.copy(alpha = 0.22f * itemAlpha),
                        radius = dotR + haloExtra,
                        center = pos
                    )
                    drawCircle(
                        color = baseColor,
                        radius = dotR,
                        center = pos
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f * itemAlpha),
                        radius = innerWhiteRadius,
                        center = pos
                    )
                } else {
                    drawCircle(
                        color = surfaceContainerLowest.copy(alpha = itemAlpha),
                        radius = dotR,
                        center = pos
                    )
                    drawCircle(
                        color = baseColor,
                        radius = dotR,
                        center = pos,
                        style = hollowStroke
                    )
                }

                if (sat.highlighted && (showAllLabels || sat.usedInFix)) {
                    rotate(degrees = smoothHeading, pivot = pos) {
                        satLabelPaint.alpha = (230 * itemAlpha).toInt()
                        nativeCanvas.drawText(
                            sat.shortId,
                            pos.x,
                            pos.y + dotR + labelOffsetPx,
                            satLabelPaint
                        )
                    }
                }
            }
        }
    }
}
