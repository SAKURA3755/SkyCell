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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
    val icon: ImageVector,
    val statusDotColor: Color
)

/**
 * Material Design 3 4-tab sliding-pill switcher: SIM 1 · SIM 2 · Wi-Fi · Satellites.
 * Fully localized via [LocalAppStrings] with compact typography for narrow phones.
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
    val outlineDim = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    val wifiSubtitle = when {
        !wifiSnapshot.isWifiEnabled -> strings.wifiOffShort
        wifiSnapshot.connectedWifi != null -> "${wifiSnapshot.connectedWifi.rssiDbm}dBm · ${wifiSnapshot.totalCount}"
        wifiSnapshot.totalCount > 0 -> strings.wifiCountShort(wifiSnapshot.totalCount)
        else -> strings.searchingLabel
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
            icon = Icons.Rounded.SimCard,
            statusDotColor = if (sim1.isInserted) qualityColor(sim1.quality) else outlineDim
        ),
        SwitcherTabItem(
            title = strings.simTabLabel(2),
            subtitle = formatSimSubtitle(sim2, strings),
            icon = Icons.Rounded.SimCard,
            statusDotColor = if (sim2.isInserted) qualityColor(sim2.quality) else outlineDim
        ),
        SwitcherTabItem(
            title = strings.wifiTabLabel,
            subtitle = wifiSubtitle,
            icon = Icons.Rounded.Wifi,
            statusDotColor = wifiDotColor
        ),
        SwitcherTabItem(
            title = strings.satelliteTabLabel,
            subtitle = if (satelliteSnapshot.totalCount > 0) {
                strings.satCountShort(satelliteSnapshot.usedInFixCount, satelliteSnapshot.totalCount)
            } else {
                strings.searchingLabel
            },
            icon = Icons.Rounded.SatelliteAlt,
            statusDotColor = when {
                satelliteSnapshot.hasFix -> SignalExcellentColor
                satelliteSnapshot.totalCount > 0 -> SignalFairColor
                else -> outlineDim
            }
        )
    )

    val clampedProgress = pagerProgress.coerceIn(0f, (tabs.size - 1).toFloat())

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .height(58.dp)
        ) {
            val tabCount = tabs.size
            val tabWidth = maxWidth / tabCount
            val tabWidthPx = constraints.maxWidth.toFloat() / tabCount

            Box(
                modifier = Modifier
                    .offset { IntOffset((clampedProgress * tabWidthPx).roundToInt(), 0) }
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = abs(clampedProgress - index) < 0.5f
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(200),
                        label = "switcher_tab_color_$index"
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
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) { onSelectTab(index) }
                            .padding(horizontal = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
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
                            color = contentColor.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun formatSimSubtitle(sim: SimSignalSnapshot, strings: AppStrings): String {
    if (!sim.isInserted) return strings.noSimLabel
    val rsrp = sim.primaryRsrpDbm?.let { "${it}dBm" }
    return when {
        sim.primaryBandShort != null && rsrp != null -> "${sim.primaryBandShort}·$rsrp"
        rsrp != null -> rsrp
        else -> strings.generationLabel(sim.generation)
    }
}
