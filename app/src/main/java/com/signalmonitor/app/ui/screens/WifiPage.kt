package com.signalmonitor.app.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
 * Cellular-Z inspired Nearby Wi-Fi Scanner & Channel Analyzer tab:
 * - Top: Connected AP hero card (RSSI, Wi-Fi 7/6E/6/5/4, Band/CH/Width, Tx/Rx Mbps, IPv4, Vendor)
 * - Middle: Overlapping Wi-Fi channel spectrum graph (2.4G / 5G / 6G) + cleanest channel ratings
 * - Bottom: Virtualized nearby AP list with band filters, Signal/Channel sorting, and AP detail sheet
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

    // Default chart band to connected Wi-Fi band on first valid snapshot if 5G has no APs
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

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .hyperOsVerticalOverscroll(overscrollState),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // 1. Connected Wi-Fi Overview Hero Card
        item(key = "wifi_hero", contentType = "wifi_hero") {
            Box(
                modifier = Modifier
                    .padding(bottom = 14.dp)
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

        // 2. Cellular-Z Style Channel Spectrum Graph
        if (snapshot.isWifiEnabled || snapshot.networks.isNotEmpty()) {
            item(key = "wifi_channel_chart", contentType = "wifi_chart") {
                Box(
                    modifier = Modifier
                        .padding(bottom = 14.dp)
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

        // 3. Nearby Wi-Fi List Header + Filters + Sort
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
                    RoundedCornerShape(24.dp)
                } else {
                    RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                },
                color = listCardContainerColor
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
                        FilterChip(
                            selected = sortMode == WifiSortMode.CHANNEL,
                            onClick = {
                                sortMode = if (sortMode == WifiSortMode.SIGNAL) {
                                    WifiSortMode.CHANNEL
                                } else {
                                    WifiSortMode.SIGNAL
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (sortMode == WifiSortMode.SIGNAL) {
                                        strings.wifiSortSignal
                                    } else {
                                        strings.wifiSortChannel
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }

                    // Band filter chips
                    if (snapshot.networks.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = filterBand == null,
                                onClick = { filterBand = null },
                                label = { Text("${strings.wifiFilterAll} (${snapshot.totalCount})") }
                            )
                            FilterChip(
                                selected = filterBand == WifiBand.BAND_2_4_GHZ,
                                onClick = {
                                    filterBand = if (filterBand == WifiBand.BAND_2_4_GHZ) null else WifiBand.BAND_2_4_GHZ
                                },
                                label = { Text("2.4G (${snapshot.count24G})") }
                            )
                            FilterChip(
                                selected = filterBand == WifiBand.BAND_5_GHZ,
                                onClick = {
                                    filterBand = if (filterBand == WifiBand.BAND_5_GHZ) null else WifiBand.BAND_5_GHZ
                                },
                                label = { Text("5G (${snapshot.count5G})") }
                            )
                            if (snapshot.count6G > 0) {
                                FilterChip(
                                    selected = filterBand == WifiBand.BAND_6_GHZ,
                                    onClick = {
                                        filterBand = if (filterBand == WifiBand.BAND_6_GHZ) null else WifiBand.BAND_6_GHZ
                                    },
                                    label = { Text("6G (${snapshot.count6G})") }
                                )
                            }
                        }
                    }

                    // Subtle Android scan-throttling notice (just like Cellular-Z)
                    if (snapshot.isThrottled && !isDemoMode && snapshot.isWifiEnabled) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.wifiThrottleNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    // Empty / Wi-Fi Off state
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = if (!snapshot.isWifiEnabled) strings.wifiDisabledTitle else strings.wifiNoApInBand,
                                style = MaterialTheme.typography.titleMedium,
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
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text(strings.wifiBtnOpenSettings)
                                    }
                                } else {
                                    Button(
                                        onClick = onTriggerScan,
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text(strings.wifiBtnScanNow)
                                    }
                                }
                                if (!isDemoMode) {
                                    FilledTonalButton(
                                        onClick = onEnableDemoMode,
                                        shape = RoundedCornerShape(14.dp)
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

        // 4. Virtualized Nearby AP Rows (60fps even with 50+ nearby APs)
        itemsIndexed(
            items = displayedNetworks,
            key = { _, ap -> ap.uniqueKey },
            contentType = { _, _ -> "wifi_ap_row" }
        ) { index, ap ->
            val isLast = index == displayedNetworks.lastIndex
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = if (isLast) {
                    RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                } else {
                    RectangleShape
                },
                color = listCardContainerColor
            ) {
                Column {
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                    }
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

@OptIn(ExperimentalLayoutApi::class)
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (!snapshot.isWifiEnabled) Icons.Rounded.WifiOff else Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when {
                                !snapshot.isWifiEnabled -> strings.wifiDisabledTitle
                                connected != null -> connected.ssid.ifBlank { strings.wifiHiddenSsid }
                                else -> strings.wifiNotConnectedTitle
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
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
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // RSSI pill or Scan button
                if (connected != null) {
                    val qColor = qualityColor(WifiDecoder.classifyRssi(connected.rssiDbm))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = qColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${connected.rssiDbm} dBm",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = qColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    FilledTonalButton(
                        onClick = if (snapshot.isWifiEnabled) onTriggerScan else onOpenWifiSettings,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(14.dp)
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

            // Connected AP Telemetry Grid (Standard, Link Speed, IP, BSSID/Vendor)
            if (connected != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            WifiHeroMetric(
                                label = strings.wifiDetailStandard,
                                value = connected.standard.label,
                                modifier = Modifier.weight(1f)
                            )
                            val speedText = when {
                                connected.rxLinkSpeedMbps != null && connected.txLinkSpeedMbps != null ->
                                    "↓${connected.rxLinkSpeedMbps} / ↑${connected.txLinkSpeedMbps} Mbps"
                                connected.linkSpeedMbps != null -> "${connected.linkSpeedMbps} Mbps"
                                else -> "--"
                            }
                            WifiHeroMetric(
                                label = strings.wifiLinkSpeedLabel,
                                value = speedText,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            WifiHeroMetric(
                                label = strings.wifiIpAddressLabel,
                                value = connected.ipAddress ?: "--",
                                modifier = Modifier.weight(1f)
                            )
                            val bssidVendor = if (connected.vendorName != null) {
                                "${connected.vendorName} · ${connected.bssid}"
                            } else {
                                connected.bssid
                            }
                            WifiHeroMetric(
                                label = "BSSID",
                                value = bssidVendor,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }
            }

            // Bottom quick summary & Scan Now action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    BandCountPill("2.4G", snapshot.count24G)
                    BandCountPill("5G", snapshot.count5G)
                    if (snapshot.count6G > 0) {
                        BandCountPill("6G", snapshot.count6G)
                    }
                }
                if (connected != null && snapshot.isWifiEnabled) {
                    Surface(
                        onClick = onTriggerScan,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WifiHeroMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BandCountPill(bandLabel: String, count: Int) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
    ) {
        Text(
            text = "$bandLabel: $count",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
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
    val quality = WifiDecoder.classifyRssi(ap.rssiDbm)
    val qColor = qualityColor(quality)
    val rssiFraction = WifiDecoder.rssiToProgress(ap.rssiDbm)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .hyperOsPressScale(0.985f)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left channel badge matching spectrum dome color
        Column(
            modifier = Modifier
                .width(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(apTint.copy(alpha = if (ap.isConnected) 0.22f else 0.13f))
                .padding(vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = ap.band.shortLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = apTint
            )
            Text(
                text = "CH${ap.channel}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = apTint,
                maxLines = 1
            )
        }

        // Center metadata (SSID, standard/width/security pills, BSSID + vendor + distance)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (ap.isHiddenSsid) strings.wifiHiddenSsid else ap.ssid,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (ap.isConnected) FontWeight.Bold else FontWeight.SemiBold,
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
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = primaryColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = strings.wifiConnectedBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = primaryColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (ap.security.isOpen) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (ap.security.isOpen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "${ap.standard.label} · ${ap.bandwidthMHz}MHz · ${ap.security.label} · ${ap.frequencyMHz} MHz",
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
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right RSSI dBm + visual bar
        Column(
            modifier = Modifier.width(64.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${ap.rssiDbm} dBm",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = qColor
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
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
    val qColor = qualityColor(WifiDecoder.classifyRssi(ap.rssiDbm))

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(qColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Router,
                        contentDescription = null,
                        tint = qColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (ap.isHiddenSsid) strings.wifiHiddenSsid else ap.ssid,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${strings.wifiDetailTitle} · ${ap.bssid}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            WifiDetailRow("RSSI", "${ap.rssiDbm} dBm (${strings.qualityLabel(WifiDecoder.classifyRssi(ap.rssiDbm))})")
            WifiDetailRow(strings.wifiDetailStandard, "${ap.standard.label} (${ap.standard.ieeeName})")
            WifiDetailRow(strings.wifiDetailBandFreq, "${ap.band.label} · ${ap.frequencyMHz} MHz (Center ${ap.centerFreqMHz} MHz)")
            WifiDetailRow(strings.wifiDetailChannelWidth, "${ap.channelSummary} · ${ap.bandwidthMHz} MHz")
            WifiDetailRow(strings.wifiDetailSecurity, ap.security.label)
            WifiDetailRow(strings.wifiDetailVendor, ap.vendorName ?: "--")
            WifiDetailRow(strings.wifiDetailDistance, WifiDecoder.formatDistance(ap.estimatedDistanceMeters))
            WifiDetailRow(
                strings.wifiDetailRttPasspoint,
                "802.11mc RTT: ${if (ap.is80211mcResponder) strings.yesLabel else strings.noLabel} · Passpoint: ${if (ap.isPasspoint) strings.yesLabel else strings.noLabel}"
            )
            if (ap.rawCapabilities.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.wifiDetailCapabilities,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = ap.rawCapabilities,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            FilledTonalButton(
                onClick = onCopy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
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
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.95f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.3f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
