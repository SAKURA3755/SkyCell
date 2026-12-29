package com.signalmonitor.app.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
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
    Color(0xFF0D9488),
    Color(0xFF2563EB),
    Color(0xFF7C3AED),
    Color(0xFFEA580C),
    Color(0xFFD97706),
    Color(0xFF0891B2),
    Color(0xFFDB2777),
    Color(0xFF16A34A),
    Color(0xFFE11D48),
    Color(0xFF4F46E5)
)

fun wifiApColor(bssid: String, isConnected: Boolean, primaryColor: Color): Color {
    if (isConnected) return primaryColor
    val idx = abs(bssid.hashCode()) % WifiSpectrumPalette.size
    return WifiSpectrumPalette[idx]
}

/**
 * Clean minimalist Cellular-Z style Wi-Fi channel spectrum card:
 * - Pure hairline CleanCard with transparent uncluttered plot area
 * - Sleek inline segmented band toggle (2.4G / 5G / 6G)
 * - Smooth parabolic RF domes + calm congestion-ranked recommended channel strip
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
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val bandAps = remember(networks, selectedBand) {
        networks
            .filter { it.band == selectedBand }
            .sortedByDescending { it.rssiDbm }
            .take(24)
    }

    val (minFreqMHz, maxFreqMHz, channelTicks) = remember(selectedBand) {
        when (selectedBand) {
            WifiBand.BAND_2_4_GHZ -> Triple(2396f, 2494f, listOf(1, 3, 6, 9, 11, 13))
            WifiBand.BAND_5_GHZ -> Triple(5145f, 5895f, listOf(36, 48, 64, 100, 120, 140, 149, 165))
            WifiBand.BAND_6_GHZ -> Triple(5925f, 7125f, listOf(5, 37, 69, 101, 133, 165, 197, 229))
            WifiBand.UNKNOWN -> Triple(2396f, 2494f, listOf(1, 6, 11))
        }
    }

    val axisPaint = remember(density, onSurfaceVariant) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onSurfaceVariant.toArgb()
            textSize = with(density) { 10.dp.toPx() }
            textAlign = Paint.Align.CENTER
        }
    }
    val yAxisPaint = remember(density, onSurfaceVariant) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onSurfaceVariant.toArgb()
            textSize = with(density) { 9.5.dp.toPx() }
            textAlign = Paint.Align.RIGHT
        }
    }
    val labelPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = with(density) { 9.5.dp.toPx() }
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val domePath = remember { Path() }
    val fillPath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f) }

    CleanCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.wifiChannelGraphTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Compact sleek segmented band switcher
                val bands = if (has6GNetworks || selectedBand == WifiBand.BAND_6_GHZ) {
                    listOf(WifiBand.BAND_2_4_GHZ, WifiBand.BAND_5_GHZ, WifiBand.BAND_6_GHZ)
                } else {
                    listOf(WifiBand.BAND_2_4_GHZ, WifiBand.BAND_5_GHZ)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        bands.forEach { band ->
                            val selected = selectedBand == band
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.surfaceContainerLow
                                        else Color.Transparent
                                    )
                                    .clickable { onSelectBand(band) }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = band.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.primary else onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Uncluttered transparent spectrum plot (no nested grey box)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(176.dp)) {
                    val leftMargin = 30.dp.toPx()
                    val rightMargin = 6.dp.toPx()
                    val topMargin = 14.dp.toPx()
                    val bottomMargin = 18.dp.toPx()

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

                    listOf(-40, -60, -80, -100).forEach { dbm ->
                        val y = rssiToY(dbm)
                        drawLine(
                            color = gridColor,
                            start = Offset(leftMargin, y),
                            end = Offset(leftMargin + plotW, y),
                            strokeWidth = if (dbm == -100) 1.dp.toPx() else 0.7.dp.toPx(),
                            pathEffect = if (dbm == -100) null else dashEffect
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            "$dbm",
                            leftMargin - 6.dp.toPx(),
                            y + 3.dp.toPx(),
                            yAxisPaint
                        )
                    }

                    channelTicks.forEach { ch ->
                        val freq = WifiDecoder.channelToFrequencyMHz(ch, selectedBand).toFloat()
                        if (freq in minFreqMHz..maxFreqMHz) {
                            val x = freqToX(freq)
                            drawLine(
                                color = gridColor.copy(alpha = 0.35f),
                                start = Offset(x, topMargin),
                                end = Offset(x, baseY),
                                strokeWidth = 0.6.dp.toPx()
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                "$ch",
                                x,
                                baseY + 13.dp.toPx(),
                                axisPaint
                            )
                        }
                    }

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
                            color = apColor.copy(alpha = if (ap.isConnected) 0.16f else 0.08f)
                        )
                        drawPath(
                            path = domePath,
                            color = apColor.copy(alpha = if (ap.isConnected) 0.95f else 0.78f),
                            style = Stroke(
                                width = if (ap.isConnected) 2.2.dp.toPx() else 1.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        if (ap.isConnected) {
                            drawCircle(
                                color = apColor,
                                radius = 3.dp.toPx(),
                                center = Offset(centerX, peakY)
                            )
                        }
                    }

                    val placedBoxes = mutableListOf<Pair<Float, Float>>()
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
                            val shortName = if (rawName.length > 12) rawName.take(11) + "…" else rawName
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

            // Clean recommended channels strip
            val topRecs = remember(recommendations) {
                recommendations
                    .sortedWith(compareBy<ChannelRecommendation> { it.congestionScore }.thenBy { it.channel })
                    .take(4)
            }
            if (topRecs.isNotEmpty()) {
                CleanDivider(alpha = 0.4f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.wifiBestChannelLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        topRecs.forEach { rec ->
                            val tint = when {
                                rec.ratingStars >= 5 -> SignalExcellentColor
                                rec.ratingStars == 4 -> SignalGoodColor
                                rec.ratingStars == 3 -> SignalFairColor
                                else -> SignalPoorColor
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(tint)
                                )
                                Text(
                                    text = "CH ${rec.channel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "${rec.ratingStars}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
