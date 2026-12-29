package com.signalmonitor.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.signalmonitor.app.ui.i18n.LocalAppStrings

/**
 * Clean minimalist RSRP waveform card with ultra-fine 1.8dp stroke, subtle gradient wash,
 * and pre-allocated Path objects for zero-jank live sampling.
 */
@Composable
fun SignalHistoryChartCard(
    history: List<Int>,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val fillTop = lineColor.copy(alpha = 0.14f)
    val fillBottom = lineColor.copy(alpha = 0.0f)

    val strokePath = remember { Path() }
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
                    text = strings.rsrpChartTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (history.isNotEmpty()) {
                    val min = history.min()
                    val max = history.max()
                    val avg = history.average().toInt()
                    Text(
                        text = strings.rsrpChartStats(max, avg, min),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (history.size < 2) {
                Text(
                    text = strings.rsrpChartCollecting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 22.dp)
                )
            } else {
                val minDbm = -130f
                val maxDbm = -60f
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(98.dp)
                ) {
                    val width = size.width
                    val height = size.height

                    listOf(-80f, -100f, -120f).forEach { ref ->
                        val ratio = ((ref - minDbm) / (maxDbm - minDbm)).coerceIn(0f, 1f)
                        val y = height * (1f - ratio)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 0.7.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    val stepX = width / (history.size - 1).coerceAtLeast(1)
                    strokePath.reset()
                    var prevX = 0f
                    var prevY = 0f
                    var firstX = 0f
                    var lastX = 0f
                    var lastY = 0f

                    history.forEachIndexed { index, value ->
                        val clamped = value.toFloat().coerceIn(minDbm, maxDbm)
                        val yRatio = (clamped - minDbm) / (maxDbm - minDbm)
                        val x = index * stepX
                        val y = height * (1f - yRatio)
                        if (index == 0) {
                            firstX = x
                            strokePath.moveTo(x, y)
                        } else {
                            val midX = (prevX + x) / 2f
                            strokePath.cubicTo(midX, prevY, midX, y, x, y)
                        }
                        prevX = x
                        prevY = y
                        lastX = x
                        lastY = y
                    }

                    fillPath.reset()
                    fillPath.addPath(strokePath)
                    fillPath.lineTo(lastX, height)
                    fillPath.lineTo(firstX, height)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(fillTop, fillBottom),
                            startY = 0f,
                            endY = height
                        )
                    )

                    drawPath(
                        path = strokePath,
                        color = lineColor,
                        style = Stroke(
                            width = 1.9.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    val latest = Offset(lastX, lastY)
                    drawCircle(
                        color = lineColor.copy(alpha = 0.18f),
                        radius = 6.dp.toPx(),
                        center = latest
                    )
                    drawCircle(
                        color = lineColor,
                        radius = 2.8.dp.toPx(),
                        center = latest
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "-130 dBm",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                    Text(
                        text = strings.rsrpChartRef,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                    Text(
                        text = "-60 dBm",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}
