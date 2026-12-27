package com.signalmonitor.app.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.signalmonitor.app.model.ChannelRecommendation
import com.signalmonitor.app.model.WifiBand
import com.signalmonitor.app.model.WifiNetworkInfo
import com.signalmonitor.app.ui.i18n.LocalAppStrings
import com.signalmonitor.app.ui.theme.SignalExcellentColor
import com.signalmonitor.app.ui.theme.SignalFairColor
import com.signalmonitor.app.ui.theme.SignalGoodColor
import com.signalmonitor.app.ui.theme.SignalPoorColor
import com.signalmonitor.app.wifi.WifiDecoder
import kotlin.math.abs

private val WifiSpectrumPalette = listOf(
    Color(0xFF00B894),
    Color(0xFF0984E3),
    Color(0xFF6C5CE7),
    Color(0xFFE17055),
    Color(0xFFFDCB6E),
    Color(0xFF00CEC9),
    Color(0xFFE84393),
    Color(0xFF2ECC71),
    Color(0xFFFF7675),
    Color(0xFF74B9FF)
)

fun wifiApColor(bssid: String, isConnected: Boolean, primaryColor: Color): Color {
    if (isConnected) return primaryColor
    val idx = abs(bssid.hashCode()) % WifiSpectrumPalette.size
    return WifiSpectrumPalette[idx]
}

/**
 * Cellular-Z style overlapping Wi-Fi channel spectrum curve graph:
 * - Renders smooth parabolic RF channel domes sized to exact 20/40/80/160/320 MHz bandwidths
 * - Highlights the currently connected AP with bolder stroke & zenith dot
 * - Displays band switcher (2.4G / 5G / 6G) and congestion-ranked recommended channels below
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WifiChannelChartCard(
    networks: List<WifiNetworkInfo>,
    selectedBand: WifiBand,
    onSelectBand: (WifiBand) -> Unit,
    recommendations: List<ChannelRecommendation>,
    has6GNetworks: Boolean,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val density = LocalDensity.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val bandAps = remember(networks, selectedBand) {
        networks
            .filter { it.band == selectedBand }
            .sortedByDescending { it.rssiDbm }
            .take(24) // Cap drawn domes to 24 strongest APs for crisp readability & 60fps
    }

    val (minFreqMHz, maxFreqMHz, channelTicks) = remember(selectedBand) {
        when (selectedBand) {
            WifiBand.BAND_2_4_GHZ -> Triple(
                2396f,
                2494f,
                listOf(1, 3, 6, 9, 11, 13)
            )
            WifiBand.BAND_5_GHZ -> Triple(
                5145f,
                5895f,
                listOf(36, 48, 64, 100, 120, 140, 149, 165)
            )
            WifiBand.BAND_6_GHZ -> Triple(
                5925f,
                7125f,
                listOf(5, 37, 69, 101, 133, 165, 197, 229)
            )
            WifiBand.UNKNOWN -> Triple(2396f, 2494f, listOf(1, 6, 11))
        }
    }

    val axisPaint = remember(density, axisTextColor) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = axisTextColor.toArgb()
            textSize = with(density) { 10.dp.toPx() }
            textAlign = Paint.Align.CENTER
        }
    }
    val yAxisPaint = remember(density, axisTextColor) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = axisTextColor.toArgb()
            textSize = with(density) { 9.5.dp.toPx() }
            textAlign = Paint.Align.RIGHT
        }
    }
    val labelPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = with(density) { 10.dp.toPx() }
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val domePath = remember { Path() }
    val fillPath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.wifiChannelGraphTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Band selector strip: 2.4 GHz | 5 GHz | 6 GHz
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val bands = if (has6GNetworks || selectedBand == WifiBand.BAND_6_GHZ) {
                    listOf(WifiBand.BAND_2_4_GHZ, WifiBand.BAND_5_GHZ, WifiBand.BAND_6_GHZ)
                } else {
                    listOf(WifiBand.BAND_2_4_GHZ, WifiBand.BAND_5_GHZ)
                }
                bands.forEach { band ->
                    val count = networks.count { it.band == band }
                    FilterChip(
                        selected = selectedBand == band,
                        onClick = { onSelectBand(band) },
                        label = {
                            Text(
                                text = "${band.label} ($count)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }

            // Spectrum Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(198.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(top = 10.dp, bottom = 6.dp, start = 4.dp, end = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(182.dp)) {
                    val leftMargin = 34.dp.toPx()
                    val rightMargin = 8.dp.toPx()
                    val topMargin = 16.dp.toPx()
                    val bottomMargin = 20.dp.toPx()

                    val plotW = (size.width - leftMargin - rightMargin).coerceAtLeast(1f)
                    val plotH = (size.height - topMargin - bottomMargin).coerceAtLeast(1f)
                    val baseY = topMargin + plotH

                    fun freqToX(freq: Float): Float {
                        val ratio = ((freq - minFreqMHz) / (maxFreqMHz - minFreqMHz)).coerceIn(0f, 1f)
                        return leftMargin + ratio * plotW
                    }

                    fun rssiToY(rssi: Int): Float {
                        val clamped = rssi.coerceIn(-100, -30)
                        val ratio = (clamped - (-100)).toFloat() / (-30 - (-100)).toFloat()
                        return baseY - ratio * plotH
                    }

                    // 1. Horizontal dBm reference gridlines (-40, -60, -80, -100 dBm)
                    listOf(-40, -60, -80, -100).forEach { dbm ->
                        val y = rssiToY(dbm)
                        drawLine(
                            color = gridColor,
                            start = Offset(leftMargin, y),
                            end = Offset(leftMargin + plotW, y),
                            strokeWidth = if (dbm == -100) 1.5f else 1f,
                            pathEffect = if (dbm == -100) null else dashEffect
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            "$dbm",
                            leftMargin - 6.dp.toPx(),
                            y + 3.dp.toPx(),
                            yAxisPaint
                        )
                    }

                    // 2. X-axis channel tick lines & numbers
                    channelTicks.forEach { ch ->
                        val freq = WifiDecoder.channelToFrequencyMHz(ch, selectedBand).toFloat()
                        if (freq in minFreqMHz..maxFreqMHz) {
                            val x = freqToX(freq)
                            drawLine(
                                color = gridColor.copy(alpha = 0.45f),
                                start = Offset(x, topMargin),
                                end = Offset(x, baseY),
                                strokeWidth = 1f
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                "$ch",
                                x,
                                baseY + 14.dp.toPx(),
                                axisPaint
                            )
                        }
                    }

                    // 3. Draw spectral domes from weakest to strongest so strong/connected APs sit on top
                    val drawOrder = bandAps.asReversed()
                    for (ap in drawOrder) {
                        val halfBw = (ap.bandwidthMHz.coerceAtLeast(20) / 2f)
                        val leftX = freqToX(ap.centerFreqMHz - halfBw)
                        val rightX = freqToX(ap.centerFreqMHz + halfBw)
                        val centerX = freqToX(ap.centerFreqMHz.toFloat())
                        val peakY = rssiToY(ap.rssiDbm)

                        val span = (rightX - leftX).coerceAtLeast(6f)
                        val shoulder = span * 0.22f
                        val apColor = wifiApColor(ap.bssid, ap.isConnected, primaryColor)

                        domePath.reset()
                        domePath.moveTo(leftX, baseY)
                        domePath.cubicTo(
                            leftX + shoulder * 0.55f, baseY,
                            leftX + shoulder * 0.65f, peakY,
                            leftX + shoulder * 1.35f, peakY
                        )
                        domePath.lineTo(rightX - shoulder * 1.35f, peakY)
                        domePath.cubicTo(
                            rightX - shoulder * 0.65f, peakY,
                            rightX - shoulder * 0.55f, baseY,
                            rightX, baseY
                        )

                        fillPath.reset()
                        fillPath.addPath(domePath)
                        fillPath.lineTo(leftX, baseY)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            color = apColor.copy(alpha = if (ap.isConnected) 0.28f else 0.14f)
                        )
                        drawPath(
                            path = domePath,
                            color = apColor.copy(alpha = if (ap.isConnected) 1f else 0.86f),
                            style = Stroke(
                                width = if (ap.isConnected) 2.6.dp.toPx() else 1.7.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        if (ap.isConnected) {
                            drawCircle(
                                color = apColor,
                                radius = 3.5.dp.toPx(),
                                center = Offset(centerX, peakY)
                            )
                        }
                    }

                    // 4. Non-overlapping SSID labels above the strongest peaks (up to 7 labels)
                    val placedBoxes = mutableListOf<Pair<Float, Float>>() // (centerX, labelY)
                    val minDistX = 56.dp.toPx()
                    val minDistY = 12.dp.toPx()

                    for (ap in bandAps.take(8)) {
                        val centerX = freqToX(ap.centerFreqMHz.toFloat())
                            .coerceIn(leftMargin + 22.dp.toPx(), leftMargin + plotW - 22.dp.toPx())
                        val peakY = rssiToY(ap.rssiDbm)
                        val labelY = (peakY - 4.dp.toPx()).coerceAtLeast(topMargin - 2.dp.toPx())

                        val collides = placedBoxes.any { (px, py) ->
                            abs(px - centerX) < minDistX && abs(py - labelY) < minDistY
                        }
                        if (!collides || ap.isConnected) {
                            placedBoxes.add(centerX to labelY)
                            val rawName = if (ap.isHiddenSsid) strings.wifiHiddenSsid else ap.ssid
                            val shortName = if (rawName.length > 13) rawName.take(12) + "…" else rawName
                            labelPaint.color = wifiApColor(ap.bssid, ap.isConnected, primaryColor).toArgb()
                            drawContext.canvas.nativeCanvas.drawText(
                                shortName,
                                centerX,
                                labelY,
                                labelPaint
                            )
                        }
                    }
                }

                if (bandAps.isEmpty()) {
                    Text(
                        text = strings.wifiNoApInBand,
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariant
                    )
                }
            }

            // Cellular-Z style cleanest channel recommendation chips
            val topRecs = remember(recommendations) {
                recommendations
                    .sortedWith(compareBy<ChannelRecommendation> { it.congestionScore }.thenBy { it.channel })
                    .take(4)
            }
            if (topRecs.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.wifiBestChannelLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        topRecs.forEach { rec ->
                            val tint = when {
                                rec.ratingStars >= 5 -> SignalExcellentColor
                                rec.ratingStars == 4 -> SignalGoodColor
                                rec.ratingStars == 3 -> SignalFairColor
                                else -> SignalPoorColor
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tint.copy(alpha = 0.13f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(tint)
                                    )
                                    Text(
                                        text = "CH ${rec.channel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tint
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "${rec.ratingStars}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tint
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
