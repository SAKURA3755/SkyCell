package com.signalmonitor.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signalmonitor.app.model.ConnectedWifiInfo
import com.signalmonitor.app.model.WifiBand
import com.signalmonitor.app.model.WifiNetworkInfo
import com.signalmonitor.app.model.WifiScanSnapshot
import com.signalmonitor.app.ui.components.CleanCard
import com.signalmonitor.app.ui.components.CleanDivider
import com.signalmonitor.app.ui.components.CleanKeyValueGrid
import com.signalmonitor.app.ui.components.CleanTag
import com.signalmonitor.app.ui.components.WifiChannelChartCard
import com.signalmonitor.app.ui.components.hyperOsCardMotion
import com.signalmonitor.app.ui.components.hyperOsPressScale
import com.signalmonitor.app.ui.components.hyperOsVerticalOverscroll
import com.signalmonitor.app.ui.components.qualityColor
import com.signalmonitor.app.ui.components.rememberHyperOsOverscrollState
import com.signalmonitor.app.ui.components.wifiApColor
import com.signalmonitor.app.ui.i18n.LocalAppStrings
import com.signalmonitor.app.wifi.WifiDecoder
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class WifiSortMode { SIGNAL, CHANNEL }

/**
 * Clean minimalist Cellular-Z style Wi-Fi Scanner & Channel Analyzer page:
 * - Pure hairline CleanCard hero (zero nested boxes)
 * - Overlapping 2.4G / 5G / 6G channel spectrum graph + cleanest channel recommender
 * - Virtualized nearby AP list with flat filter pills, Signal/Channel sort, and detail modal
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WifiTelemetryPage(
    wifiFlow: StateFlow<WifiScanSnapshot>,
    isDemoMode: Boolean,
    onTriggerScan: () -> Unit,
    onCopyApDetail: (String) -> Unit,
    onEnableDemoMode: () -> Unit,
    onScrolledChanged: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val snapshot by wifiFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val overscrollState = rememberHyperOsOverscrollState()

    var chartBand by remember { mutableStateOf(WifiBand.BAND_5_GHZ) }
    var filterBand by remember { mutableStateOf<WifiBand?>(null) }
    var sortMode by remember { mutableStateOf(WifiSortMode.SIGNAL) }
    var selectedAp by remember { mutableStateOf<WifiNetworkInfo?>(null) }

    LaunchedEffect(snapshot.connectedWifi?.band, snapshot.count5G, snapshot.count24G) {
        if (chartBand == WifiBand.BAND_5_GHZ && snapshot.count5G == 0 && snapshot.count24G > 0) {
            chartBand = WifiBand.BAND_2_4_GHZ
        }
    }

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 14
        }
    }
    LaunchedEffect(isScrolled) {
        onScrolledChanged(isScrolled)
    }

    val displayedNetworks = remember(snapshot.networks, filterBand, sortMode) {
        val filtered = if (filterBand == null) {
            snapshot.networks
        } else {
            snapshot.networks.filter { it.band == filterBand }
        }
        when (sortMode) {
            WifiSortMode.SIGNAL -> filtered.sortedWith(
                compareByDescending<WifiNetworkInfo> { it.isConnected }
                    .thenByDescending { it.rssiDbm }
            )
            WifiSortMode.CHANNEL -> filtered.sortedWith(
                compareBy<WifiNetworkInfo> { it.band.ordinal }
                    .thenBy { it.channel }
                    .thenByDescending { it.rssiDbm }
            )
        }
    }

    val chartRecommendations = remember(snapshot, chartBand) {
        when (chartBand) {
            WifiBand.BAND_2_4_GHZ -> snapshot.recommendations24G
            WifiBand.BAND_5_GHZ -> snapshot.recommendations5G
            WifiBand.BAND_6_GHZ -> WifiDecoder.computeChannelRecommendations(snapshot.networks, WifiBand.BAND_6_GHZ)
            WifiBand.UNKNOWN -> emptyList()
        }
    }

    val listCardContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
    val hairlineBorder = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .hyperOsVerticalOverscroll(overscrollState),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        item(key = "wifi_hero", contentType = "wifi_hero") {
            Box(
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 0,
                        overscrollState = overscrollState
                    )
            ) {
                ConnectedWifiHeroCard(
                    snapshot = snapshot,
                    onTriggerScan = onTriggerScan,
                    onOpenWifiSettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                        }
                    }
                )
            }
        }

        if (snapshot.isWifiEnabled || snapshot.networks.isNotEmpty()) {
            item(key = "wifi_channel_chart", contentType = "wifi_chart") {
                Box(
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .hyperOsCardMotion(
                            listState = listState,
                            itemIndex = 1,
                            overscrollState = overscrollState
                        )
                ) {
                    WifiChannelChartCard(
                        networks = snapshot.networks,
                        selectedBand = chartBand,
                        onSelectBand = { chartBand = it },
                        recommendations = chartRecommendations,
                        has6GNetworks = snapshot.count6G > 0
                    )
                }
            }
        }

        item(key = "wifi_list_header", contentType = "wifi_list_header") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 2,
                        overscrollState = overscrollState
                    ),
                shape = if (displayedNetworks.isEmpty()) {
                    RoundedCornerShape(18.dp)
                } else {
                    RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                },
                color = listCardContainerColor,
                border = if (displayedNetworks.isEmpty()) hairlineBorder else null
            ) {
                Column(
                    modifier = Modifier.padding(
                        start = 18.dp,
                        end = 18.dp,
                        top = 16.dp,
                        bottom = if (displayedNetworks.isEmpty()) 18.dp else 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.wifiNearbyTotal(displayedNetworks.size),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    sortMode = if (sortMode == WifiSortMode.SIGNAL) {
                                        WifiSortMode.CHANNEL
                                    } else {
                                        WifiSortMode.SIGNAL
                                    }
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (sortMode == WifiSortMode.SIGNAL) {
                                        strings.wifiSortSignal
                                    } else {
                                        strings.wifiSortChannel
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Minimalist band filter pills
                    if (snapshot.networks.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CleanFilterPill(
                                text = "${strings.wifiFilterAll} ${snapshot.totalCount}",
                                selected = filterBand == null,
                                onClick = { filterBand = null }
                            )
                            CleanFilterPill(
                                text = "2.4G · ${snapshot.count24G}",
                                selected = filterBand == WifiBand.BAND_2_4_GHZ,
                                onClick = {
                                    filterBand = if (filterBand == WifiBand.BAND_2_4_GHZ) null else WifiBand.BAND_2_4_GHZ
                                }
                            )
                            CleanFilterPill(
                                text = "5G · ${snapshot.count5G}",
                                selected = filterBand == WifiBand.BAND_5_GHZ,
                                onClick = {
                                    filterBand = if (filterBand == WifiBand.BAND_5_GHZ) null else WifiBand.BAND_5_GHZ
                                }
                            )
                            if (snapshot.count6G > 0) {
                                CleanFilterPill(
                                    text = "6G · ${snapshot.count6G}",
                                    selected = filterBand == WifiBand.BAND_6_GHZ,
                                    onClick = {
                                        filterBand = if (filterBand == WifiBand.BAND_6_GHZ) null else WifiBand.BAND_6_GHZ
                                    }
                                )
                            }
                        }
                    }

                    if (snapshot.isThrottled && !isDemoMode && snapshot.isWifiEnabled) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = strings.wifiThrottleNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (displayedNetworks.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (!snapshot.isWifiEnabled) Icons.Rounded.WifiOff else Icons.Rounded.Wifi,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = if (!snapshot.isWifiEnabled) strings.wifiDisabledTitle else strings.wifiNoApInBand,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (!snapshot.isWifiEnabled) strings.wifiDisabledBody else strings.wifiEmptyBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (!snapshot.isWifiEnabled) {
                                    Button(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(strings.wifiBtnOpenSettings)
                                    }
                                } else {
                                    Button(
                                        onClick = onTriggerScan,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(strings.wifiBtnScanNow)
                                    }
                                }
                                if (!isDemoMode) {
                                    FilledTonalButton(
                                        onClick = onEnableDemoMode,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(strings.btnPreviewDemo)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        itemsIndexed(
            items = displayedNetworks,
            key = { _, ap -> ap.uniqueKey },
            contentType = { _, _ -> "wifi_ap_row" }
        ) { index, ap ->
            val isLast = index == displayedNetworks.lastIndex
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = if (isLast) {
                    RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
                } else {
                    RectangleShape
                },
                color = listCardContainerColor
            ) {
                Column {
                    CleanDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        alpha = 0.4f
                    )
                    WifiApListRow(
                        ap = ap,
                        onClick = { selectedAp = ap },
                        modifier = Modifier.padding(
                            start = 18.dp,
                            end = 18.dp,
                            top = 11.dp,
                            bottom = if (isLast) 16.dp else 11.dp
                        )
                    )
                }
            }
        }

        item(key = "wifi_bottom_spacer", contentType = "spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    selectedAp?.let { ap ->
        WifiApDetailBottomSheet(
            ap = ap,
            onCopy = {
                val name = if (ap.isHiddenSsid) strings.wifiHiddenSsid else ap.ssid
                val summary = buildString {
                    appendLine("$name (${ap.bssid})")
                    appendLine("${ap.band.label} · ${ap.channelSummary} (${ap.frequencyMHz} MHz, ${ap.bandwidthMHz} MHz) · ${ap.standard.label}")
                    appendLine("RSSI: ${ap.rssiDbm} dBm (${WifiDecoder.formatDistance(ap.estimatedDistanceMeters)}) | ${ap.security.label}")
                    ap.vendorName?.let { appendLine("Vendor: $it") }
                    if (ap.rawCapabilities.isNotBlank()) appendLine("Capabilities: ${ap.rawCapabilities}")
                }.trimEnd()
                onCopyApDetail(summary)
                selectedAp = null
            },
            onDismiss = { selectedAp = null }
        )
    }
}

@Composable
private fun CleanFilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = if (selected) {
            BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        } else null
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ConnectedWifiHeroCard(
    snapshot: WifiScanSnapshot,
    onTriggerScan: () -> Unit,
    onOpenWifiSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val timeText = remember(snapshot.lastUpdatedMillis) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(snapshot.lastUpdatedMillis))
    }
    val connected: ConnectedWifiInfo? = snapshot.connectedWifi

    CleanCard {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = when {
                            !snapshot.isWifiEnabled -> strings.wifiDisabledTitle
                            connected != null -> connected.ssid.ifBlank { strings.wifiHiddenSsid }
                            else -> strings.wifiNotConnectedTitle
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = when {
                        connected != null -> buildString {
                            append(connected.band.label)
                            append(" · CH ")
                            append(connected.channel)
                            connected.bandwidthMHz?.let { append(" · ${it}MHz") }
                            append(" · ")
                            append(timeText)
                        }
                        else -> "${strings.wifiNearbyTotal(snapshot.totalCount)} · $timeText"
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (connected != null) {
                    val qColor = qualityColor(WifiDecoder.classifyRssi(connected.rssiDbm))
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = connected.rssiDbm.toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            color = qColor
                        )
                        Text(
                            text = "dBm",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                } else {
                    TextButton(
                        onClick = if (snapshot.isWifiEnabled) onTriggerScan else onOpenWifiSettings,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = when {
                                !snapshot.isWifiEnabled -> strings.wifiBtnOpenSettings
                                snapshot.isScanning -> strings.wifiScanningLabel
                                else -> strings.wifiBtnScanNow
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Swiss-grid connected AP metrics (zero nested boxes)
            if (connected != null) {
                CleanDivider(alpha = 0.45f)
                val speedText = when {
                    connected.rxLinkSpeedMbps != null && connected.txLinkSpeedMbps != null ->
                        "↓${connected.rxLinkSpeedMbps} / ↑${connected.txLinkSpeedMbps} Mbps"
                    connected.linkSpeedMbps != null -> "${connected.linkSpeedMbps} Mbps"
                    else -> "--"
                }
                val bssidVendor = if (connected.vendorName != null) {
                    "${connected.vendorName} · ${connected.bssid}"
                } else {
                    connected.bssid
                }
                CleanKeyValueGrid(
                    items = listOf(
                        strings.wifiDetailStandard to connected.standard.label,
                        strings.wifiLinkSpeedLabel to speedText,
                        strings.wifiIpAddressLabel to (connected.ipAddress ?: "--"),
                        "BSSID" to bssidVendor
                    ),
                    rowVerticalPadding = 6.dp
                )
            }

            CleanDivider(alpha = 0.45f)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val countsText = buildString {
                    append("2.4G: ${snapshot.count24G}  ·  5G: ${snapshot.count5G}")
                    if (snapshot.count6G > 0) append("  ·  6G: ${snapshot.count6G}")
                }
                Text(
                    text = countsText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (connected != null && snapshot.isWifiEnabled) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onTriggerScan)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (snapshot.isScanning) strings.wifiScanningLabel else strings.wifiBtnScanNow,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WifiApListRow(
    ap: WifiNetworkInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val apTint = wifiApColor(ap.bssid, ap.isConnected, primaryColor)
    val qColor = qualityColor(WifiDecoder.classifyRssi(ap.rssiDbm))
    val rssiFraction = WifiDecoder.rssiToProgress(ap.rssiDbm)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .hyperOsPressScale(0.985f)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Minimalist channel column with subtle vertical accent bar
        Row(
            modifier = Modifier.width(46.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(apTint)
            )
            Column {
                Text(
                    text = ap.band.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${ap.channel}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (ap.isHiddenSsid) strings.wifiHiddenSsid else ap.ssid,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (ap.isConnected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (ap.isHiddenSsid) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (ap.isConnected) {
                    CleanTag(
                        text = strings.wifiConnectedBadge,
                        tint = primaryColor
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (ap.security.isOpen) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (ap.security.isOpen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "${ap.standard.label} · ${ap.bandwidthMHz}MHz · ${ap.security.label}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val vendorPrefix = ap.vendorName?.let { "$it · " } ?: ""
            val distSuffix = WifiDecoder.formatDistance(ap.estimatedDistanceMeters)
            Text(
                text = "$vendorPrefix${ap.bssid} · $distSuffix",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            modifier = Modifier.width(60.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "${ap.rssiDbm} dBm",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = qColor
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(rssiFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(qColor)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WifiApDetailBottomSheet(
    ap: WifiNetworkInfo,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (ap.isHiddenSsid) strings.wifiHiddenSsid else ap.ssid,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${strings.wifiDetailTitle} · ${ap.bssid}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            CleanDivider(alpha = 0.5f)

            WifiDetailRow("RSSI", "${ap.rssiDbm} dBm (${strings.qualityLabel(WifiDecoder.classifyRssi(ap.rssiDbm))})")
            WifiDetailRow(strings.wifiDetailStandard, "${ap.standard.label} (${ap.standard.ieeeName})")
            WifiDetailRow(strings.wifiDetailBandFreq, "${ap.band.label} · ${ap.frequencyMHz} MHz (Center ${ap.centerFreqMHz} MHz)")
            WifiDetailRow(strings.wifiDetailChannelWidth, "${ap.channelSummary} · ${ap.bandwidthMHz} MHz")
            WifiDetailRow(strings.wifiDetailSecurity, ap.security.label)
            WifiDetailRow(strings.wifiDetailVendor, ap.vendorName ?: "--")
            WifiDetailRow(strings.wifiDetailDistance, WifiDecoder.formatDistance(ap.estimatedDistanceMeters))
            WifiDetailRow(
                strings.wifiDetailRttPasspoint,
                "RTT: ${if (ap.is80211mcResponder) strings.yesLabel else strings.noLabel} · Passpoint: ${if (ap.isPasspoint) strings.yesLabel else strings.noLabel}"
            )
            if (ap.rawCapabilities.isNotBlank()) {
                CleanDivider(alpha = 0.4f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.wifiDetailCapabilities,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = ap.rawCapabilities,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            FilledTonalButton(
                onClick = onCopy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.wifiCopyApButton)
            }
        }
    }
}

@Composable
private fun WifiDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.95f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.3f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
