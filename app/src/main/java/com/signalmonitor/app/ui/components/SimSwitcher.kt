package com.signalmonitor.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signalmonitor.app.model.SatelliteSnapshot
import com.signalmonitor.app.model.SimSignalSnapshot
import com.signalmonitor.app.model.WifiScanSnapshot
import com.signalmonitor.app.ui.i18n.AppStrings
import com.signalmonitor.app.ui.i18n.LocalAppStrings
import com.signalmonitor.app.ui.theme.SignalExcellentColor
import com.signalmonitor.app.ui.theme.SignalFairColor
import com.signalmonitor.app.wifi.WifiDecoder
import kotlin.math.abs
import kotlin.math.roundToInt

private data class SwitcherTabItem(
    val title: String,
    val subtitle: String,
    val statusDotColor: Color
)

/**
 * Clean minimalist 4-tab underline switcher: SIM 1 · SIM 2 · Wi-Fi · Satellites.
 * Borderless flush layout with a smooth pager-linked sliding accent underline.
 */
@Composable
fun SimSwitcher(
    pagerProgress: Float,
    sim1: SimSignalSnapshot,
    sim2: SimSignalSnapshot,
    wifiSnapshot: WifiScanSnapshot,
    satelliteSnapshot: SatelliteSnapshot,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val outlineDim = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    val wifiSubtitle = when {
        !wifiSnapshot.isWifiEnabled -> strings.wifiOffShort
        wifiSnapshot.connectedWifi != null -> "${wifiSnapshot.connectedWifi.rssiDbm} dBm"
        wifiSnapshot.totalCount > 0 -> strings.wifiCountShort(wifiSnapshot.totalCount)
        else -> "--"
    }
    val wifiDotColor = when {
        !wifiSnapshot.isWifiEnabled -> outlineDim
        wifiSnapshot.connectedWifi != null -> qualityColor(WifiDecoder.classifyRssi(wifiSnapshot.connectedWifi.rssiDbm))
        wifiSnapshot.totalCount > 0 -> SignalFairColor
        else -> outlineDim
    }

    val tabs = listOf(
        SwitcherTabItem(
            title = strings.simTabLabel(1),
            subtitle = formatSimSubtitle(sim1, strings),
            statusDotColor = if (sim1.isInserted) qualityColor(sim1.quality) else outlineDim
        ),
        SwitcherTabItem(
            title = strings.simTabLabel(2),
            subtitle = formatSimSubtitle(sim2, strings),
            statusDotColor = if (sim2.isInserted) qualityColor(sim2.quality) else outlineDim
        ),
        SwitcherTabItem(
            title = strings.wifiTabLabel,
            subtitle = wifiSubtitle,
            statusDotColor = wifiDotColor
        ),
        SwitcherTabItem(
            title = strings.satelliteTabLabel,
            subtitle = if (satelliteSnapshot.totalCount > 0) {
                strings.satCountShort(satelliteSnapshot.usedInFixCount, satelliteSnapshot.totalCount)
            } else {
                strings.searchingLabel
            },
            statusDotColor = when {
                satelliteSnapshot.hasFix -> SignalExcellentColor
                satelliteSnapshot.totalCount > 0 -> SignalFairColor
                else -> outlineDim
            }
        )
    )

    val clampedProgress = pagerProgress.coerceIn(0f, (tabs.size - 1).toFloat())

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        val tabCount = tabs.size
        val tabWidth = maxWidth / tabCount
        val indicatorWidth = tabWidth * 0.44f
        val tabWidthPx = constraints.maxWidth.toFloat() / tabCount
        val indicatorOffsetPx = ((tabWidthPx - (tabWidthPx * 0.44f)) / 2f) + clampedProgress * tabWidthPx

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = abs(clampedProgress - index) < 0.5f
                val titleColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(180),
                    label = "switcher_title_color_$index"
                )
                val subtitleColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    },
                    animationSpec = tween(180),
                    label = "switcher_sub_color_$index"
                )
                val dotColor by animateColorAsState(
                    targetValue = tab.statusDotColor,
                    animationSpec = tween(250),
                    label = "switcher_dot_color_$index"
                )

                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) { onSelectTab(index) }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = tab.subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Smooth sliding minimalist underline indicator
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset { IntOffset(indicatorOffsetPx.roundToInt(), 0) }
                .width(indicatorWidth)
                .height(2.5.dp)
                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

private fun formatSimSubtitle(sim: SimSignalSnapshot, strings: AppStrings): String {
    if (!sim.isInserted) return strings.noSimLabel
    return when {
        sim.primaryBandShort != null && sim.primaryRsrpDbm != null -> "${sim.primaryBandShort} · ${sim.primaryRsrpDbm}"
        sim.primaryRsrpDbm != null -> "${sim.primaryRsrpDbm} dBm"
        else -> strings.generationLabel(sim.generation)
    }
}
