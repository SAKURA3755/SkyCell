package com.signalmonitor.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SimCardAlert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signalmonitor.app.gnss.GnssDecoder
import com.signalmonitor.app.model.CarrierAggregationInfo
import com.signalmonitor.app.model.CarrierAggregationType
import com.signalmonitor.app.model.ImsiStatus
import com.signalmonitor.app.model.LteCellParams
import com.signalmonitor.app.model.NeighborCellInfo
import com.signalmonitor.app.model.NrCellParams
import com.signalmonitor.app.model.RadioGeneration
import com.signalmonitor.app.model.SatelliteSnapshot
import com.signalmonitor.app.model.SimIdentityInfo
import com.signalmonitor.app.model.SimSignalSnapshot
import com.signalmonitor.app.model.TrafficSpeed
import com.signalmonitor.app.model.WifiScanSnapshot
import com.signalmonitor.app.telephony.BandDecoder
import com.signalmonitor.app.telephony.CarrierAggregationDecoder
import com.signalmonitor.app.telephony.SimIdentityDecoder
import com.signalmonitor.app.ui.SignalViewModel
import com.signalmonitor.app.ui.components.CleanCard
import com.signalmonitor.app.ui.components.CleanDivider
import com.signalmonitor.app.ui.components.CleanKeyValueGrid
import com.signalmonitor.app.ui.components.CleanOutlineTag
import com.signalmonitor.app.ui.components.CleanTag
import com.signalmonitor.app.ui.components.HyperOsScrollContainer
import com.signalmonitor.app.ui.components.RfMetricGauge
import com.signalmonitor.app.ui.components.SignalBarsIndicator
import com.signalmonitor.app.ui.components.SignalHistoryChartCard
import com.signalmonitor.app.ui.components.SimSwitcher
import com.signalmonitor.app.ui.components.hyperOsCardMotion
import com.signalmonitor.app.ui.components.hyperOsVerticalOverscroll
import com.signalmonitor.app.ui.components.qualityColor
import com.signalmonitor.app.ui.components.rememberHyperOsOverscrollState
import com.signalmonitor.app.ui.i18n.LocalAppStrings
import com.signalmonitor.app.wifi.WifiDecoder
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: SignalViewModel,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settingsFlow.collectAsStateWithLifecycle()
    val hasPermissions by viewModel.hasPermissionsFlow.collectAsStateWithLifecycle()
    val isPaused by viewModel.isPausedFlow.collectAsStateWithLifecycle()

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    var showGlossarySheet by remember { mutableStateOf(false) }

    val refreshRotation = remember { Animatable(0f) }

    var page0Scrolled by remember { mutableStateOf(false) }
    var page1Scrolled by remember { mutableStateOf(false) }
    var page2Scrolled by remember { mutableStateOf(false) }
    var page3Scrolled by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(
        initialPage = viewModel.selectedTabFlow.value.coerceIn(0, 3),
        pageCount = { 4 }
    )

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                viewModel.selectTab(settled)
            }
    }

    val isActivePageScrolled = when (pagerState.currentPage) {
        0 -> page0Scrolled
        1 -> page1Scrolled
        2 -> page2Scrolled
        else -> page3Scrolled
    }

    val headerContainerColor by animateColorAsState(
        targetValue = if (isActivePageScrolled) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(200),
        label = "clean_header_color"
    )
    val headerDividerAlpha by animateFloatAsState(
        targetValue = if (isActivePageScrolled) 0.75f else 0.45f,
        animationSpec = tween(200),
        label = "clean_header_divider"
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.appTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (settings.isDemoMode) {
                            CleanTag(
                                text = strings.demoBadge,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        if (isPaused) {
                            CleanTag(
                                text = strings.pausedBadge,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::togglePaused) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (isPaused) strings.cdResume else strings.cdPause,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val (report, toast) = when (pagerState.currentPage) {
                                0 -> BandDecoder.buildRfReport(viewModel.sim1Flow.value, strings) to strings.copiedSimReport(1)
                                1 -> BandDecoder.buildRfReport(viewModel.sim2Flow.value, strings) to strings.copiedSimReport(2)
                                2 -> WifiDecoder.buildWifiReport(viewModel.wifiFlow.value, strings) to strings.copiedWifiReport
                                else -> GnssDecoder.buildSatelliteReport(
                                    viewModel.satelliteFlow.value,
                                    viewModel.azimuthFlow.value,
                                    strings
                                ) to strings.copiedSatReport
                            }
                            clipboardManager.setText(AnnotatedString(report))
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(toast)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = strings.cdCopyReport,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.refreshNow()
                            coroutineScope.launch {
                                refreshRotation.animateTo(
                                    targetValue = refreshRotation.value + 360f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = strings.cdRefresh,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(21.dp)
                                .rotate(refreshRotation.value)
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = strings.cdSettings,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = headerContainerColor
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerContainerColor)
            ) {
                LiveSimSwitcherBar(
                    pagerProgressProvider = {
                        (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 3f)
                    },
                    sim1Flow = viewModel.sim1Flow,
                    sim2Flow = viewModel.sim2Flow,
                    wifiFlow = viewModel.wifiFlow,
                    satelliteFlow = viewModel.satelliteFlow,
                    onSelectTab = { targetTab ->
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(
                                page = targetTab,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = headerDividerAlpha)
                )
            }

            if (!hasPermissions && !settings.isDemoMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    PermissionRequiredCard(
                        onRequestPermissions = onRequestPermissions,
                        onEnableDemoMode = { viewModel.setDemoMode(true) }
                    )
                }
            } else {
                HyperOsScrollContainer {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 3,
                        modifier = Modifier.fillMaxSize()
                    ) { pageIndex ->
                        when (pageIndex) {
                            0 -> SimTelemetryPage(
                                simFlow = viewModel.sim1Flow,
                                trafficSpeedFlow = viewModel.trafficSpeedFlow,
                                isDemoMode = settings.isDemoMode,
                                onEnableDemoMode = { viewModel.setDemoMode(true) },
                                onRequestPermissions = onRequestPermissions,
                                onCopyValue = { value, toast ->
                                    clipboardManager.setText(AnnotatedString(value))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(toast)
                                    }
                                },
                                onOpenGlossary = { showGlossarySheet = true },
                                onScrolledChanged = { scrolled -> page0Scrolled = scrolled }
                            )
                            1 -> SimTelemetryPage(
                                simFlow = viewModel.sim2Flow,
                                trafficSpeedFlow = viewModel.trafficSpeedFlow,
                                isDemoMode = settings.isDemoMode,
                                onEnableDemoMode = { viewModel.setDemoMode(true) },
                                onRequestPermissions = onRequestPermissions,
                                onCopyValue = { value, toast ->
                                    clipboardManager.setText(AnnotatedString(value))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(toast)
                                    }
                                },
                                onOpenGlossary = { showGlossarySheet = true },
                                onScrolledChanged = { scrolled -> page1Scrolled = scrolled }
                            )
                            2 -> WifiTelemetryPage(
                                wifiFlow = viewModel.wifiFlow,
                                isDemoMode = settings.isDemoMode,
                                onTriggerScan = viewModel::triggerWifiScan,
                                onCopyApDetail = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(strings.copiedWifiApToast)
                                    }
                                },
                                onEnableDemoMode = { viewModel.setDemoMode(true) },
                                onScrolledChanged = { scrolled -> page2Scrolled = scrolled }
                            )
                            else -> SatelliteTelemetryPage(
                                satelliteFlow = viewModel.satelliteFlow,
                                azimuthFlow = viewModel.azimuthFlow,
                                compassAccuracyFlow = viewModel.compassAccuracyFlow,
                                isTrueNorthFlow = viewModel.isTrueNorthFlow,
                                hasCompassSensor = viewModel.hasCompassSensor,
                                isDemoMode = settings.isDemoMode,
                                onCopyCoords = { coords ->
                                    clipboardManager.setText(AnnotatedString(coords))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(strings.copiedCoordsToast)
                                    }
                                },
                                onEnableDemoMode = { viewModel.setDemoMode(true) },
                                onScrolledChanged = { scrolled -> page3Scrolled = scrolled }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGlossarySheet) {
        RfGlossaryBottomSheet(onDismiss = { showGlossarySheet = false })
    }
}

@Composable
private fun LiveSimSwitcherBar(
    pagerProgressProvider: () -> Float,
    sim1Flow: StateFlow<SimSignalSnapshot>,
    sim2Flow: StateFlow<SimSignalSnapshot>,
    wifiFlow: StateFlow<WifiScanSnapshot>,
    satelliteFlow: StateFlow<SatelliteSnapshot>,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val sim1 by sim1Flow.collectAsStateWithLifecycle()
    val sim2 by sim2Flow.collectAsStateWithLifecycle()
    val wifi by wifiFlow.collectAsStateWithLifecycle()
    val sat by satelliteFlow.collectAsStateWithLifecycle()

    SimSwitcher(
        pagerProgress = pagerProgressProvider(),
        sim1 = sim1,
        sim2 = sim2,
        wifiSnapshot = wifi,
        satelliteSnapshot = sat,
        onSelectTab = onSelectTab,
        modifier = modifier
    )
}

@Composable
private fun SimTelemetryPage(
    simFlow: StateFlow<SimSignalSnapshot>,
    trafficSpeedFlow: StateFlow<TrafficSpeed>,
    isDemoMode: Boolean,
    onEnableDemoMode: () -> Unit,
    onRequestPermissions: () -> Unit,
    onCopyValue: (String, String) -> Unit,
    onOpenGlossary: () -> Unit,
    onScrolledChanged: (Boolean) -> Unit
) {
    val sim by simFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val overscrollState = rememberHyperOsOverscrollState()

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 14
        }
    }
    LaunchedEffect(isScrolled) {
        onScrolledChanged(isScrolled)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .hyperOsVerticalOverscroll(overscrollState),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!sim.isInserted) {
            item(key = "empty_${sim.slotIndex}", contentType = "empty_sim") {
                Box(
                    modifier = Modifier.hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 0,
                        overscrollState = overscrollState
                    )
                ) {
                    EmptySimCard(
                        slotIndex = sim.slotIndex,
                        isDemoMode = isDemoMode,
                        onEnableDemoMode = onEnableDemoMode
                    )
                }
            }
        } else {
            item(key = "hero_${sim.slotIndex}", contentType = "hero") {
                Box(
                    modifier = Modifier.hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 0,
                        overscrollState = overscrollState
                    )
                ) {
                    HeroSignalCard(
                        sim = sim,
                        trafficSpeedFlow = trafficSpeedFlow
                    )
                }
            }

            if (sim.carrierAggregation.type != CarrierAggregationType.NONE) {
                item(key = "ca_${sim.slotIndex}", contentType = "ca") {
                    Box(
                        modifier = Modifier.hyperOsCardMotion(
                            listState = listState,
                            itemIndex = 1,
                            overscrollState = overscrollState
                        )
                    ) {
                        CarrierAggregationCard(ca = sim.carrierAggregation)
                    }
                }
            }

            item(key = "identity_${sim.slotIndex}", contentType = "identity") {
                Box(
                    modifier = Modifier.hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 2,
                        overscrollState = overscrollState
                    )
                ) {
                    SimIdentityCard(
                        subscriptionId = sim.subscriptionId,
                        identity = sim.simIdentity,
                        onRequestPermissions = onRequestPermissions,
                        onCopyValue = onCopyValue
                    )
                }
            }

            item(key = "chart_${sim.slotIndex}", contentType = "chart") {
                Box(
                    modifier = Modifier.hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 3,
                        overscrollState = overscrollState
                    )
                ) {
                    SignalHistoryChartCard(history = sim.rsrpHistory)
                }
            }

            item(key = "nr_${sim.slotIndex}", contentType = "nr_card") {
                Box(
                    modifier = Modifier.hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 4,
                        overscrollState = overscrollState
                    )
                ) {
                    NrBandParametersCard(
                        nrParams = sim.nrParams,
                        generation = sim.generation,
                        onOpenGlossary = onOpenGlossary
                    )
                }
            }

            item(key = "lte_${sim.slotIndex}", contentType = "lte_card") {
                Box(
                    modifier = Modifier.hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 5,
                        overscrollState = overscrollState
                    )
                ) {
                    LteBandParametersCard(
                        lteParams = sim.lteParams,
                        isNsaAnchor = sim.generation == RadioGeneration.NR_5G_NSA,
                        onOpenGlossary = onOpenGlossary
                    )
                }
            }

            if (sim.neighborCells.isNotEmpty()) {
                item(key = "neighbors_${sim.slotIndex}", contentType = "neighbors") {
                    Box(
                        modifier = Modifier.hyperOsCardMotion(
                            listState = listState,
                            itemIndex = 6,
                            overscrollState = overscrollState
                        )
                    ) {
                        NeighborCellsCard(neighbors = sim.neighborCells)
                    }
                }
            }
        }

        item(key = "bottom_spacer_${sim.slotIndex}", contentType = "spacer") {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

/**
 * Clean minimalist Carrier Aggregation (LTE-A / LTE-A Pro / 5G-A / EN-DC) card:
 * Displays active CA mode, CC count, per-carrier bandwidth pills + total aggregated MHz,
 * and observed band combinations using official non-root Android APIs.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CarrierAggregationCard(ca: CarrierAggregationInfo) {
    val strings = LocalAppStrings.current
    val accentTint = when (ca.type) {
        CarrierAggregationType.NR_5G_A -> MaterialTheme.colorScheme.primary
        CarrierAggregationType.NR_NSA_ENDC,
        CarrierAggregationType.LTE_A_PRO,
        CarrierAggregationType.LTE_A -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    CleanCard {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Title + active CA status tag (e.g. "5G-A (NR-CA) · 2CC")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (ca.isActive) accentTint
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            )
                    )
                    Text(
                        text = strings.caCardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val badgeText = if (ca.isActive && ca.carrierCount < 2) {
                    strings.caTypeLabel(ca.type)
                } else {
                    "${strings.caTypeLabel(ca.type)} · ${ca.ccLabel}"
                }
                CleanTag(
                    text = badgeText,
                    tint = accentTint,
                    backgroundAlpha = if (ca.isActive) 0.12f else 0.07f
                )
            }

            // Per-carrier bandwidth chain + aggregated total (e.g. 100 MHz + 60 MHz = 160 MHz)
            if (ca.bandwidthsKHz.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        ca.bandwidthsKHz.forEachIndexed { idx, bwKHz ->
                            if (idx > 0) {
                                Text(
                                    text = "+",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                            CleanOutlineTag(
                                text = CarrierAggregationDecoder.formatBandwidthMHz(bwKHz),
                                contentColor = if (idx == 0) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    accentTint
                                }
                            )
                        }
                    }

                    if (ca.totalBandwidthKHz > 0) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = strings.caTotalBwLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CarrierAggregationDecoder.formatBandwidthMHz(ca.totalBandwidthKHz),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = if (ca.isActive) accentTint else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Observed registered band combination row (e.g. "B40 + n41" or "n78 + n78")
            val comboText = CarrierAggregationDecoder.formatBandCombo(ca.bandComboLabels)
            if (comboText != null) {
                CleanDivider(alpha = 0.4f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.caBandComboLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = comboText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Calm explanatory caption (idle 1CC vs active CA with hidden SCell boundary)
            val hintText = when {
                ca.type == CarrierAggregationType.SINGLE_CARRIER -> strings.caIdleHint
                ca.isActive && ca.bandComboLabels.size < ca.carrierCount -> strings.caLimitedScellHint
                else -> null
            }
            if (hintText != null) {
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            }
        }
    }
}

/**
 * Clean minimalist SIM Identity Card displaying recognized Phone Number (MSISDN) & IMSI / HPLMN,
 * with 1-tap privacy masking for safe screenshots and 1-tap clipboard copy.
 */
@Composable
private fun SimIdentityCard(
    subscriptionId: Int,
    identity: SimIdentityInfo,
    onRequestPermissions: () -> Unit,
    onCopyValue: (String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var maskSensitive by remember { mutableStateOf(false) }

    val formattedNumber = identity.formattedPhoneNumber ?: identity.phoneNumber
    val displayNumber = formattedNumber?.let {
        if (maskSensitive) SimIdentityDecoder.maskPhoneNumber(it) else it
    }
    val imsiDisplay = SimIdentityDecoder.formatImsiDisplay(identity, masked = maskSensitive)
    val copyableImsi = identity.imsi ?: identity.imsiPrefix
    val countryBadge = SimIdentityDecoder.formatCountryBadge(identity.simCountryIso, identity.homePlmn)

    CleanCard {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.simIdentityTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (subscriptionId >= 0) {
                        Text(
                            text = "SubID #$subscriptionId",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = { maskSensitive = !maskSensitive },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (maskSensitive) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = strings.cdToggleMask,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // Row 1: Phone Number
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (formattedNumber != null) {
                            Modifier.clickable {
                                onCopyValue(identity.phoneNumber ?: formattedNumber, strings.copiedPhoneToast)
                            }
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.simPhoneNumberLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when {
                    displayNumber != null -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = displayNumber,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = strings.tapToCopyHint,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    !identity.hasPhoneNumberPermission -> {
                        Text(
                            text = strings.simGrantNumberPerm,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onRequestPermissions)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    else -> {
                        Text(
                            text = strings.simNumberUnavailable,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            CleanDivider(alpha = 0.42f)

            // Row 2: IMSI / HPLMN
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (copyableImsi != null) {
                            Modifier.clickable {
                                onCopyValue(copyableImsi, strings.copiedImsiToast)
                            }
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "IMSI",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        when (identity.imsiStatus) {
                            ImsiStatus.FULL -> CleanTag(
                                text = strings.simImsiFullTag,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            ImsiStatus.PREFIX_ONLY -> CleanTag(
                                text = strings.simImsiPrefixTag,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                backgroundAlpha = 0.08f
                            )
                            ImsiStatus.UNAVAILABLE -> Unit
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = imsiDisplay,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (copyableImsi != null) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = strings.tapToCopyHint,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                // Home operator + country + HPLMN caption
                val homeMeta = listOfNotNull(
                    countryBadge,
                    identity.homeOperatorName,
                    identity.homePlmn?.let { "HPLMN $it" }
                ).joinToString(" · ")
                if (homeMeta.isNotEmpty()) {
                    Text(
                        text = homeMeta,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (identity.imsiStatus == ImsiStatus.PREFIX_ONLY) {
                    Text(
                        text = strings.simImsiRestrictedHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRequiredCard(
    onRequestPermissions: () -> Unit,
    onEnableDemoMode: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    CleanCard {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = strings.permTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.permSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = strings.permBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRequestPermissions,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.btnGrantPerm)
                }
                FilledTonalButton(
                    onClick = onEnableDemoMode,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.btnViewDemo)
                }
            }
            TextButton(
                onClick = {
                    try {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    } catch (_: Exception) {
                    }
                },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(strings.btnOpenAppSettings)
            }
        }
    }
}

@Composable
private fun EmptySimCard(
    slotIndex: Int,
    isDemoMode: Boolean,
    onEnableDemoMode: () -> Unit
) {
    val strings = LocalAppStrings.current
    CleanCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SimCardAlert,
                contentDescription = null,
                modifier = Modifier.size(38.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Text(
                text = strings.emptySimTitle(slotIndex + 1),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = strings.emptySimBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isDemoMode) {
                Spacer(modifier = Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = onEnableDemoMode,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.btnEnableDemo)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroSignalCard(
    sim: SimSignalSnapshot,
    trafficSpeedFlow: StateFlow<TrafficSpeed>
) {
    val strings = LocalAppStrings.current
    val accent by animateColorAsState(
        targetValue = qualityColor(sim.quality),
        animationSpec = tween(300),
        label = "hero_quality_accent"
    )
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val updatedText = timeFormatter.format(Date(sim.lastUpdatedMillis))

    CleanCard {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top carrier & network generation header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = sim.carrierName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (sim.isDefaultDataSim) {
                            CleanTag(
                                text = strings.dataSimBadge,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (sim.isRoaming) {
                            CleanTag(
                                text = strings.roamingBadge,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    Text(
                        text = strings.simSlotMeta(sim.slotIndex + 1, sim.plmn, updatedText),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                CleanTag(
                    text = strings.generationLabel(sim.generation),
                    tint = MaterialTheme.colorScheme.primary,
                    backgroundAlpha = 0.12f
                )
            }

            // Primary RSRP numeric readout + clean bars & quality label
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = sim.primaryRsrpDbm?.toString() ?: "--",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "dBm RSRP",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 7.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = strings.signalQualityBadge(sim.quality),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = accent
                        )
                    }
                    SignalBarsIndicator(
                        level = sim.signalLevel,
                        activeColor = accent
                    )
                }
            }

            // Band summary outline tags (zero clunky AssistChip chrome)
            if (sim.nrParams?.band != null || sim.lteParams?.band != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sim.nrParams?.band?.let { band ->
                        CleanOutlineTag(
                            text = "5G ${band.bandName} · ${band.duplexMode} · ${BandDecoder.formatFrequency(sim.nrParams.frequencyMHz)}",
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    sim.lteParams?.band?.let { band ->
                        val bw = sim.lteParams.bandwidthMHzLabel
                        val bwSuffix = if (bw != "--") " · $bw" else ""
                        CleanOutlineTag(
                            text = "4G ${band.bandName} · ${band.duplexMode} · ${BandDecoder.formatFrequency(sim.lteParams.downlinkFreqMHz)}$bwSuffix",
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quiet inline mobile data throughput footer (no nested grey box)
            if (sim.isDefaultDataSim) {
                CleanDivider(alpha = 0.45f)
                TrafficSpeedRow(trafficSpeedFlow = trafficSpeedFlow)
            }
        }
    }
}

@Composable
private fun TrafficSpeedRow(trafficSpeedFlow: StateFlow<TrafficSpeed>) {
    val strings = LocalAppStrings.current
    val trafficSpeed by trafficSpeedFlow.collectAsStateWithLifecycle()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = strings.mobileSpeedTitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = BandDecoder.formatSpeed(trafficSpeed.downloadBytesPerSec),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = BandDecoder.formatSpeed(trafficSpeed.uploadBytesPerSec),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun NrBandParametersCard(
    nrParams: NrCellParams?,
    generation: RadioGeneration,
    onOpenGlossary: () -> Unit
) {
    val strings = LocalAppStrings.current
    CleanCard {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.nrCardTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val bandTag = nrParams?.band?.let { "${it.bandName} · ${it.duplexMode}" }
                        ?: if (nrParams != null) strings.nrActiveBadge else strings.notCampedBadge
                    CleanTag(
                        text = bandTag,
                        tint = if (nrParams != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        backgroundAlpha = if (nrParams != null) 0.1f else 0.07f
                    )
                    IconButton(
                        onClick = onOpenGlossary,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = strings.cdHelp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (nrParams == null) {
                Text(
                    text = strings.nrEmptyText(strings.generationLabel(generation)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val rsrpQuality = BandDecoder.classifyRsrp(nrParams.ssRsrpDbm)
                RfMetricGauge(
                    label = strings.labelSsRsrpLong,
                    valueText = nrParams.ssRsrpDbm?.let { "$it dBm" } ?: "--",
                    progress = BandDecoder.rsrpToProgress(nrParams.ssRsrpDbm),
                    accentColor = qualityColor(rsrpQuality)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    RfMetricGauge(
                        label = "SS-RSRQ",
                        valueText = nrParams.ssRsrqDb?.let { "$it dB" } ?: "--",
                        progress = nrParams.ssRsrqDb?.let { ((it.coerceIn(-20, -3) + 20) / 17f) } ?: 0f,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    RfMetricGauge(
                        label = "SS-SINR",
                        valueText = nrParams.ssSinrDb?.let { "$it dB" } ?: "--",
                        progress = nrParams.ssSinrDb?.let { ((it.coerceIn(-5, 30) + 5) / 35f) } ?: 0f,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }

                CleanDivider(alpha = 0.45f)

                val bandText = nrParams.band?.let { "${it.bandName} · ${it.commonName}" } ?: "--"
                val extraBands = if (nrParams.reportedBands.size > 1) {
                    nrParams.reportedBands.joinToString(" + ") { "n$it" }
                } else null

                CleanKeyValueGrid(
                    items = buildList {
                        add(strings.labelBand5g to (extraBands ?: bandText))
                        add(strings.labelCenterFreq to BandDecoder.formatFrequency(nrParams.frequencyMHz))
                        add(strings.labelNrArfcn to (nrParams.nrArfcn?.toString() ?: "--"))
                        add(strings.labelDuplex to (nrParams.band?.duplexMode ?: "--"))
                        add(strings.labelPci to (nrParams.pci?.toString() ?: "--"))
                        add(strings.labelTac to (nrParams.tac?.toString() ?: "--"))
                        add(strings.labelGnbId to (nrParams.gNodeBId?.toString() ?: "--"))
                        add(strings.labelNci to (nrParams.nci?.toString() ?: "--"))
                        if (nrParams.csiRsrpDbm != null || nrParams.csiSinrDb != null) {
                            add("CSI-RSRP" to (nrParams.csiRsrpDbm?.let { "$it dBm" } ?: "--"))
                            add("CSI-SINR" to (nrParams.csiSinrDb?.let { "$it dB" } ?: "--"))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun LteBandParametersCard(
    lteParams: LteCellParams?,
    isNsaAnchor: Boolean,
    onOpenGlossary: () -> Unit
) {
    val strings = LocalAppStrings.current
    CleanCard {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNsaAnchor) strings.lteCardNsaTitle else strings.lteCardTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val bandTag = lteParams?.band?.let { "${it.bandName} · ${it.duplexMode}" }
                        ?: if (lteParams != null) strings.lteActiveBadge else strings.notCampedBadge
                    CleanTag(
                        text = bandTag,
                        tint = if (lteParams != null) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        backgroundAlpha = if (lteParams != null) 0.1f else 0.07f
                    )
                    IconButton(
                        onClick = onOpenGlossary,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = strings.cdHelp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (lteParams == null) {
                Text(
                    text = strings.lteEmptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val rsrpQuality = BandDecoder.classifyRsrp(lteParams.rsrpDbm)
                RfMetricGauge(
                    label = strings.labelRsrpLong,
                    valueText = lteParams.rsrpDbm?.let { "$it dBm" } ?: "--",
                    progress = BandDecoder.rsrpToProgress(lteParams.rsrpDbm),
                    accentColor = qualityColor(rsrpQuality)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    RfMetricGauge(
                        label = "RSRQ",
                        valueText = lteParams.rsrqDb?.let { "$it dB" } ?: "--",
                        progress = lteParams.rsrqDb?.let { ((it.coerceIn(-20, -3) + 20) / 17f) } ?: 0f,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    RfMetricGauge(
                        label = "SINR / RSSNR",
                        valueText = lteParams.rssnrDb?.let { "$it dB" } ?: "--",
                        progress = lteParams.rssnrDb?.let { ((it.coerceIn(-5, 30) + 5) / 35f) } ?: 0f,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }

                CleanDivider(alpha = 0.45f)

                val bandText = lteParams.band?.let { "${it.bandName} · ${it.commonName}" } ?: "--"
                val enbText = if (lteParams.eNodeBId != null && lteParams.sectorId != null) {
                    "${lteParams.eNodeBId} / ${lteParams.sectorId}"
                } else {
                    lteParams.eNodeBId?.toString() ?: "--"
                }
                val taText = if (lteParams.timingAdvance != null) {
                    val dist = BandDecoder.formatDistance(lteParams.estimatedDistanceMeters)
                    if (dist != "--") "${lteParams.timingAdvance} ($dist)" else lteParams.timingAdvance.toString()
                } else {
                    "--"
                }

                CleanKeyValueGrid(
                    items = listOf(
                        strings.labelBand4g to bandText,
                        strings.labelDownlinkFreq to BandDecoder.formatFrequency(lteParams.downlinkFreqMHz),
                        strings.labelEarfcn to (lteParams.earfcn?.toString() ?: "--"),
                        strings.labelBandwidth to lteParams.bandwidthMHzLabel,
                        strings.labelPci to (lteParams.pci?.toString() ?: "--"),
                        strings.labelTac to (lteParams.tac?.toString() ?: "--"),
                        strings.labelEnbSector to enbText,
                        "RSSI" to (lteParams.rssiDbm?.let { "$it dBm" } ?: "--"),
                        strings.labelCqi to (lteParams.cqi?.toString() ?: "--"),
                        strings.labelTaDistance to taText
                    )
                )
            }
        }
    }
}

@Composable
private fun NeighborCellsCard(neighbors: List<NeighborCellInfo>) {
    val strings = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    val visibleNeighbors = if (expanded || neighbors.size <= 3) neighbors else neighbors.take(3)

    CleanCard(
        modifier = Modifier.animateContentSize(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.neighborsTitle(neighbors.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (neighbors.size > 3) {
                    TextButton(
                        onClick = { expanded = !expanded },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (expanded) strings.collapse else strings.expandAll,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            visibleNeighbors.forEachIndexed { index, cell ->
                val cellQualityColor = qualityColor(BandDecoder.classifyRsrp(cell.rsrpDbm))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(cellQualityColor)
                        )
                        CleanTag(
                            text = if (cell.is5g) "5G" else "4G",
                            tint = if (cell.is5g) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            }
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "${cell.bandLabel} · PCI ${cell.pci ?: "--"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "ARFCN ${cell.arfcn ?: "--"}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = cell.rsrpDbm?.let { "$it dBm" } ?: "--",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = cellQualityColor
                        )
                        Text(
                            text = "RSRQ ${cell.rsrqDb?.let { "$it dB" } ?: "--"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (index < visibleNeighbors.lastIndex) {
                    CleanDivider(alpha = 0.4f)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RfGlossaryBottomSheet(onDismiss: () -> Unit) {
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = strings.glossaryTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            strings.glossaryItems.forEachIndexed { idx, entry ->
                Column(
                    modifier = Modifier.padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = entry.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (idx < strings.glossaryItems.lastIndex) {
                    CleanDivider(alpha = 0.45f)
                }
            }
        }
    }
}
