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
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NetworkCell
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SimCardAlert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signalmonitor.app.gnss.GnssDecoder
import com.signalmonitor.app.model.LteCellParams
import com.signalmonitor.app.model.NeighborCellInfo
import com.signalmonitor.app.model.NrCellParams
import com.signalmonitor.app.model.RadioGeneration
import com.signalmonitor.app.model.SatelliteSnapshot
import com.signalmonitor.app.model.SimSignalSnapshot
import com.signalmonitor.app.model.TrafficSpeed
import com.signalmonitor.app.model.WifiScanSnapshot
import com.signalmonitor.app.telephony.BandDecoder
import com.signalmonitor.app.ui.SignalViewModel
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
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(220),
        label = "hyperos_header_color"
    )
    val headerDividerAlpha by animateFloatAsState(
        targetValue = if (isActivePageScrolled) 0.45f else 0f,
        animationSpec = tween(200),
        label = "hyperos_header_divider"
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (settings.isDemoMode) {
                            BadgePill(
                                text = strings.demoBadge,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (isPaused) {
                            BadgePill(
                                text = strings.pausedBadge,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::togglePaused) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (isPaused) strings.cdResume else strings.cdPause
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
                            contentDescription = strings.cdCopyReport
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
                            modifier = Modifier.rotate(refreshRotation.value)
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = strings.cdSettings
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
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = headerDividerAlpha)
                )
            }

            if (!hasPermissions && !settings.isDemoMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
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
                                onOpenGlossary = { showGlossarySheet = true },
                                onScrolledChanged = { scrolled -> page0Scrolled = scrolled }
                            )
                            1 -> SimTelemetryPage(
                                simFlow = viewModel.sim2Flow,
                                trafficSpeedFlow = viewModel.trafficSpeedFlow,
                                isDemoMode = settings.isDemoMode,
                                onEnableDemoMode = { viewModel.setDemoMode(true) },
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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

            item(key = "chart_${sim.slotIndex}", contentType = "chart") {
                Box(
                    modifier = Modifier.hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 1,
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
                        itemIndex = 2,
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
                        itemIndex = 3,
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
                            itemIndex = 4,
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

@Composable
private fun PermissionRequiredCard(
    onRequestPermissions: () -> Unit,
    onEnableDemoMode: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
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
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column {
                    Text(
                        text = strings.permTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = strings.permSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
            Text(
                text = strings.permBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRequestPermissions,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.btnGrantPerm)
                }
                FilledTonalButton(
                    onClick = onEnableDemoMode,
                    modifier = Modifier.weight(1f)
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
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
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = strings.emptySimTitle(slotIndex + 1),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = strings.emptySimBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isDemoMode) {
                Spacer(modifier = Modifier.height(4.dp))
                FilledTonalButton(onClick = onEnableDemoMode) {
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
        animationSpec = tween(350),
        label = "hero_quality_accent"
    )
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val updatedText = timeFormatter.format(Date(sim.lastUpdatedMillis))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = sim.carrierName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (sim.isDefaultDataSim) {
                            BadgePill(
                                text = strings.dataSimBadge,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        if (sim.isRoaming) {
                            BadgePill(
                                text = strings.roamingBadge,
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            )
                        }
                    }
                    Text(
                        text = strings.simSlotMeta(sim.slotIndex + 1, sim.plmn, updatedText),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = strings.generationLabel(sim.generation),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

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
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "dBm RSRP",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = strings.signalQualityBadge(sim.quality),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    SignalBarsIndicator(
                        level = sim.signalLevel,
                        activeColor = accent
                    )
                }
            }

            if (sim.isDefaultDataSim) {
                TrafficSpeedBar(trafficSpeedFlow = trafficSpeedFlow)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sim.nrParams?.band?.let { band ->
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                text = "5G ${band.bandName} · ${band.duplexMode} · ${BandDecoder.formatFrequency(sim.nrParams.frequencyMHz)}"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.SignalCellularAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
                sim.lteParams?.band?.let { band ->
                    val bw = sim.lteParams.bandwidthMHzLabel
                    val bwSuffix = if (bw != "--") " · $bw" else ""
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                text = "4G ${band.bandName} · ${band.duplexMode} · ${BandDecoder.formatFrequency(sim.lteParams.downlinkFreqMHz)}$bwSuffix"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.NetworkCell,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TrafficSpeedBar(trafficSpeedFlow: StateFlow<TrafficSpeed>) {
    val strings = LocalAppStrings.current
    val trafficSpeed by trafficSpeedFlow.collectAsStateWithLifecycle()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.mobileSpeedTitle,
                style = MaterialTheme.typography.labelMedium,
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
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = BandDecoder.formatSpeed(trafficSpeed.downloadBytesPerSec),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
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
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = BandDecoder.formatSpeed(trafficSpeed.uploadBytesPerSec),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        imageVector = Icons.Rounded.CellTower,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.nrCardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val bandTag = nrParams?.band?.let { "${it.bandName} (${it.duplexMode})" }
                        ?: if (nrParams != null) strings.nrActiveBadge else strings.notCampedBadge
                    BadgePill(
                        text = bandTag,
                        containerColor = if (nrParams != null) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (nrParams != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    IconButton(
                        onClick = onOpenGlossary,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = strings.cdHelp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (nrParams == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.nrEmptyText(strings.generationLabel(generation)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                val bandText = nrParams.band?.let { "${it.bandName} · ${it.commonName}" } ?: "--"
                val extraBands = if (nrParams.reportedBands.size > 1) {
                    nrParams.reportedBands.joinToString(" + ") { "n$it" }
                } else null

                ParameterGrid(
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        imageVector = Icons.Rounded.NetworkCell,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = if (isNsaAnchor) strings.lteCardNsaTitle else strings.lteCardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val bandTag = lteParams?.band?.let { "${it.bandName} (${it.duplexMode})" }
                        ?: if (lteParams != null) strings.lteActiveBadge else strings.notCampedBadge
                    BadgePill(
                        text = bandTag,
                        containerColor = if (lteParams != null) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (lteParams != null) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    IconButton(
                        onClick = onOpenGlossary,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = strings.cdHelp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (lteParams == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.lteEmptyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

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

                ParameterGrid(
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
        shape = RoundedCornerShape(24.dp),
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
                Text(
                    text = strings.neighborsTitle(neighbors.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (neighbors.size > 3) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) strings.collapse else strings.expandAll)
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            visibleNeighbors.forEachIndexed { index, cell ->
                val cellQualityColor = qualityColor(BandDecoder.classifyRsrp(cell.rsrpDbm))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(cellQualityColor)
                        )
                        BadgePill(
                            text = if (cell.is5g) "5G" else "4G",
                            containerColor = if (cell.is5g) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (cell.is5g) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        )
                        Column {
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
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.glossaryTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            strings.glossaryItems.forEach { entry ->
                GlossaryItem(title = entry.title, body = entry.body)
            }
        }
    }
}

@Composable
private fun GlossaryItem(title: String, body: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ParameterGrid(items: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { (label, value) ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BadgePill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
