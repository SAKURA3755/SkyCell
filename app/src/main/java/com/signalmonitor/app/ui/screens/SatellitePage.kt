package com.signalmonitor.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.SatelliteAlt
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signalmonitor.app.gnss.GnssDecoder
import com.signalmonitor.app.model.CompassAccuracy
import com.signalmonitor.app.model.ConstellationGroupSummary
import com.signalmonitor.app.model.GnssFixLocation
import com.signalmonitor.app.model.SatelliteConstellation
import com.signalmonitor.app.model.SatelliteInfo
import com.signalmonitor.app.model.SatelliteSnapshot
import com.signalmonitor.app.ui.components.SatelliteSkyPlotCard
import com.signalmonitor.app.ui.components.cn0QualityColor
import com.signalmonitor.app.ui.components.constellationColor
import com.signalmonitor.app.ui.components.hyperOsCardMotion
import com.signalmonitor.app.ui.components.hyperOsPressScale
import com.signalmonitor.app.ui.components.hyperOsVerticalOverscroll
import com.signalmonitor.app.ui.components.rememberHyperOsOverscrollState
import com.signalmonitor.app.ui.i18n.LocalAppStrings
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Third tab page: GNSS Satellite Monitor.
 * - Top: Total count, live GPS position/altitude/speed/TTFF, and clickable flag-labeled country tiles
 * - Middle: Tilt-compensated True-North circular Sky Plot with North-Up lock & calibration alerts
 * - Bottom: Virtualized 60+ satellite list with "In Fix Only" chip and tap-for-detail modal sheet
 */
@Composable
fun SatelliteTelemetryPage(
    satelliteFlow: StateFlow<SatelliteSnapshot>,
    azimuthFlow: StateFlow<Float>,
    compassAccuracyFlow: StateFlow<CompassAccuracy>,
    isTrueNorthFlow: StateFlow<Boolean>,
    hasCompassSensor: Boolean,
    isDemoMode: Boolean,
    onCopyCoords: (String) -> Unit,
    onEnableDemoMode: () -> Unit,
    onScrolledChanged: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val snapshot by satelliteFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val overscrollState = rememberHyperOsOverscrollState()

    var selectedConstellation by remember { mutableStateOf<SatelliteConstellation?>(null) }
    var filterUsedOnly by remember { mutableStateOf(false) }
    var selectedSatellite by remember { mutableStateOf<SatelliteInfo?>(null) }

    LaunchedEffect(snapshot.satellites) {
        if (selectedConstellation != null &&
            snapshot.satellites.none { it.constellation == selectedConstellation }
        ) {
            selectedConstellation = null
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

    val displayedSatellites = remember(snapshot.satellites, selectedConstellation, filterUsedOnly) {
        snapshot.satellites.filter { sat ->
            val matchConstellation = selectedConstellation == null || sat.constellation == selectedConstellation
            val matchUsed = !filterUsedOnly || sat.usedInFix
            matchConstellation && matchUsed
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
        item(key = "sat_overview", contentType = "overview") {
            Box(
                modifier = Modifier
                    .padding(bottom = 14.dp)
                    .hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 0,
                        overscrollState = overscrollState
                    )
            ) {
                SatelliteOverviewCard(
                    snapshot = snapshot,
                    selectedConstellation = selectedConstellation,
                    onCopyCoords = onCopyCoords,
                    onSelectConstellation = { tapped ->
                        selectedConstellation = if (selectedConstellation == tapped) null else tapped
                    }
                )
            }
        }

        item(key = "sat_skyplot", contentType = "skyplot") {
            Box(
                modifier = Modifier
                    .padding(bottom = 14.dp)
                    .hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 1,
                        overscrollState = overscrollState
                    )
            ) {
                SatelliteSkyPlotCard(
                    satellites = snapshot.satellites,
                    azimuthFlow = azimuthFlow,
                    compassAccuracyFlow = compassAccuracyFlow,
                    isTrueNorthFlow = isTrueNorthFlow,
                    hasCompassSensor = hasCompassSensor,
                    selectedConstellation = selectedConstellation
                )
            }
        }

        item(key = "sat_list_header", contentType = "list_header") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .hyperOsCardMotion(
                        listState = listState,
                        itemIndex = 2,
                        overscrollState = overscrollState
                    ),
                shape = if (displayedSatellites.isEmpty()) {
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
                        bottom = if (displayedSatellites.isEmpty()) 18.dp else 6.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val title = if (selectedConstellation != null) {
                            strings.satListTitleFiltered(
                                strings.constellationTitle(selectedConstellation!!),
                                displayedSatellites.size
                            )
                        } else {
                            strings.satListTitleAll(displayedSatellites.size)
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedConstellation != null) {
                            TextButton(onClick = { selectedConstellation = null }) {
                                Text(strings.showAll)
                            }
                        }
                    }

                    // Quick "In Fix Only" toggle chip when satellites are available
                    if (snapshot.satellites.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = filterUsedOnly,
                                onClick = { filterUsedOnly = !filterUsedOnly },
                                label = { Text("${strings.filterUsedOnly} (${snapshot.usedInFixCount})") }
                            )
                        }
                    }

                    if (displayedSatellites.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (!snapshot.isGnssEnabled) {
                                    strings.gpsDisabledTitle
                                } else {
                                    strings.gpsSearchingTitle
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.gpsEmptyBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!snapshot.isGnssEnabled) {
                                    Button(
                                        onClick = {
                                            try {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                                )
                                            } catch (_: Exception) {
                                            }
                                        }
                                    ) {
                                        Text(strings.btnOpenLocationSettings)
                                    }
                                }
                                if (!isDemoMode) {
                                    FilledTonalButton(onClick = onEnableDemoMode) {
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
            items = displayedSatellites,
            key = { _, sat -> sat.uniqueKey },
            contentType = { _, _ -> "sat_row" }
        ) { index, sat ->
            val isLast = index == displayedSatellites.lastIndex
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .hyperOsCardMotion(
                        listState = listState,
                        itemIndex = index + 3,
                        overscrollState = overscrollState
                    ),
                shape = if (isLast) {
                    RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                } else {
                    RectangleShape
                },
                color = listCardContainerColor
            ) {
                Column(
                    modifier = Modifier
                        .clickable { selectedSatellite = sat }
                        .padding(
                            start = 18.dp,
                            end = 18.dp,
                            bottom = if (isLast) 14.dp else 0.dp
                        )
                ) {
                    SatelliteListItemRow(sat = sat)
                    if (!isLast) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }

        item(key = "sat_bottom_spacer", contentType = "spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    selectedSatellite?.let { sat ->
        SatelliteDetailBottomSheet(
            satellite = sat,
            onDismiss = { selectedSatellite = null }
        )
    }
}

@Composable
private fun SatelliteOverviewCard(
    snapshot: SatelliteSnapshot,
    selectedConstellation: SatelliteConstellation?,
    onCopyCoords: (String) -> Unit,
    onSelectConstellation: (SatelliteConstellation) -> Unit
) {
    val strings = LocalAppStrings.current
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val updatedText = timeFormatter.format(Date(snapshot.lastUpdatedMillis))
    val groups = snapshot.groupedByConstellation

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
                        Icon(
                            imageVector = Icons.Rounded.SatelliteAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.gnssOverviewTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = strings.gnssUpdatedMeta(updatedText, snapshot.fixAccuracyMeters),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (snapshot.hasFix) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (snapshot.hasFix) Icons.Rounded.GpsFixed else Icons.Rounded.GpsNotFixed,
                            contentDescription = null,
                            tint = if (snapshot.hasFix) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (snapshot.hasFix) strings.fixLocked else strings.fixSearching,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (snapshot.hasFix) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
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
                        text = snapshot.totalCount.toString(),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.visibleSatUnit,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricPill(
                        label = strings.usedInFixLabel,
                        value = strings.countSatUnit(snapshot.usedInFixCount)
                    )
                    MetricPill(
                        label = strings.avgCn0Label,
                        value = if (snapshot.averageCn0DbHz > 0f) {
                            "${String.format(Locale.US, "%.1f", snapshot.averageCn0DbHz)} dB"
                        } else "--"
                    )
                }
            }

            // Live GPS Coordinates, Altitude, Speed & TTFF strip (tap to copy coordinates)
            snapshot.fixLocation?.let { loc ->
                GpsFixTelemetryStrip(
                    location = loc,
                    ttffSeconds = snapshot.ttffSeconds,
                    onCopyCoords = onCopyCoords
                )
            }

            if (groups.isNotEmpty()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.groupSectionHint,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (selectedConstellation != null) {
                        Text(
                            text = strings.showAll,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectConstellation(selectedConstellation) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    groups.chunked(2).forEach { rowGroups ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowGroups.forEach { group ->
                                ConstellationCategoryTile(
                                    group = group,
                                    selected = selectedConstellation == group.constellation,
                                    onClick = { onSelectConstellation(group.constellation) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowGroups.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GpsFixTelemetryStrip(
    location: GnssFixLocation,
    ttffSeconds: Float?,
    onCopyCoords: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val coordsText = GnssDecoder.formatCoordinates(location)
    val plainLatLon = String.format(Locale.US, "%.6f, %.6f", location.latitude, location.longitude)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .hyperOsPressScale(0.985f)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onCopyCoords(plainLatLon) },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = coordsText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = strings.tapToCopyHint,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                location.altitudeMeters?.let { alt ->
                    Text(
                        text = "${strings.altitudeLabel} ${String.format(Locale.US, "%.1f m", alt)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                location.speedKmh?.let { kmh ->
                    Text(
                        text = "${strings.speedLabel} ${String.format(Locale.US, "%.1f km/h", kmh)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ttffSeconds?.let { ttff ->
                    Text(
                        text = "${strings.ttffLabel} ${String.format(Locale.US, "%.1f s", ttff)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SatelliteDetailBottomSheet(
    satellite: SatelliteInfo,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val groupColor = constellationColor(satellite.constellation)
    val azimInt = satellite.azimuthDegrees.roundToInt() % 360
    val elevInt = satellite.elevationDegrees.roundToInt()
    val cardinal = strings.azimuthToCardinal(satellite.azimuthDegrees)

    val freqText = when {
        satellite.carrierBandLabel != null && satellite.carrierFrequencyMHz != null ->
            "${satellite.carrierBandLabel} (${String.format(Locale.US, "%.2f MHz", satellite.carrierFrequencyMHz)})"
        satellite.carrierBandLabel != null -> satellite.carrierBandLabel
        satellite.carrierFrequencyMHz != null -> String.format(Locale.US, "%.2f MHz", satellite.carrierFrequencyMHz)
        else -> "--"
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(groupColor.copy(alpha = 0.18f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = satellite.shortId,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = groupColor
                    )
                }
                Column {
                    Text(
                        text = strings.constellationTitle(satellite.constellation),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "SVID / PRN #${satellite.svid} · ${strings.satDetailTitle}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val rows = listOf(
                strings.satDetailFixStatus to if (satellite.usedInFix) strings.satUsedTag else strings.satTrackTag,
                strings.satDetailCn0 to if (satellite.cn0DbHz > 0f) {
                    String.format(Locale.US, "%.1f dB-Hz", satellite.cn0DbHz)
                } else "--",
                strings.satDetailCarrierFreq to freqText,
                strings.satDetailElev to "${elevInt}°",
                strings.satDetailAzim to "${azimInt}° ($cardinal)",
                strings.satDetailEphemeris to if (satellite.hasEphemeris) strings.yesLabel else strings.noLabel,
                strings.satDetailAlmanac to if (satellite.hasAlmanac) strings.yesLabel else strings.noLabel
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    rows.forEachIndexed { idx, (k, v) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = k,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = v,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (idx < rows.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ConstellationCategoryTile(
    group: ConstellationGroupSummary,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val dotColor = constellationColor(group.constellation)
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        },
        animationSpec = tween(200),
        label = "constellation_tile_bg"
    )

    Surface(
        modifier = modifier
            .hyperOsPressScale(0.975f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = if (selected) BorderStroke(1.5.dp, dotColor) else null
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = strings.constellationTitle(group.constellation),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = strings.groupUsedTotal(group.usedCount, group.totalCount),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SatelliteListItemRow(sat: SatelliteInfo) {
    val strings = LocalAppStrings.current
    val groupColor = constellationColor(sat.constellation)
    val sigColor = cn0QualityColor(sat.cn0DbHz)
    val cn0Progress = (sat.cn0DbHz / 50f).coerceIn(0f, 1f)
    val azimInt = sat.azimuthDegrees.roundToInt() % 360
    val elevInt = sat.elevationDegrees.roundToInt()
    val cardinal = strings.azimuthToCardinal(sat.azimuthDegrees)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(groupColor.copy(alpha = if (sat.usedInFix) 0.18f else 0.10f))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = sat.shortId,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = groupColor
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.constellationTitle(sat.constellation),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    sat.carrierBandLabel?.let { band ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = band,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Text(
                    text = strings.satElevAzim(elevInt, azimInt, cardinal),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier.width(102.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (sat.cn0DbHz > 0f) {
                        "${String.format(Locale.US, "%.1f", sat.cn0DbHz)} dB"
                    } else "--",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = sigColor
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (sat.usedInFix) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (sat.usedInFix) strings.satUsedTag else strings.satTrackTag,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (sat.usedInFix) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                if (cn0Progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(cn0Progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(sigColor)
                    )
                }
            }
        }
    }
}
