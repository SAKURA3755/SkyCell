package com.signalmonitor.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signalmonitor.app.model.AppLanguage
import com.signalmonitor.app.model.AppSettings
import com.signalmonitor.app.ui.components.HyperOsScrollContainer
import com.signalmonitor.app.ui.components.hyperOsCardMotion
import com.signalmonitor.app.ui.components.hyperOsPressScale
import com.signalmonitor.app.ui.components.hyperOsVerticalOverscroll
import com.signalmonitor.app.ui.components.rememberHyperOsOverscrollState
import com.signalmonitor.app.ui.i18n.LocalAppStrings
import com.signalmonitor.app.ui.theme.isMonetSupported

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    isSystemDark: Boolean,
    effectiveDarkTheme: Boolean,
    onFollowSystemThemeChange: (Boolean) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onMonetChange: (Boolean) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onRefreshIntervalChange: (Int) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val listState = rememberLazyListState()
    val overscrollState = rememberHyperOsOverscrollState()
    val monetSupported = isMonetSupported()
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { 52.dp.toPx() }

    val collapseProgress by remember {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                else -> (listState.firstVisibleItemScrollOffset / collapseThresholdPx).coerceIn(0f, 1f)
            }
        }
    }

    val topBarContainerColor by animateColorAsState(
        targetValue = if (collapseProgress > 0.6f) {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(220),
        label = "settings_topbar_color"
    )
    val dividerAlpha by animateFloatAsState(
        targetValue = if (collapseProgress > 0.7f) 0.45f else 0f,
        animationSpec = tween(200),
        label = "settings_topbar_divider"
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = strings.settingsTitle,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.graphicsLayer {
                                val t = ((collapseProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                                alpha = t
                                translationY = (1f - t) * 14.dp.toPx()
                            }
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.cdBack
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = topBarContainerColor
                    )
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = dividerAlpha)
                )
            }
        }
    ) { innerPadding ->
        HyperOsScrollContainer {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .hyperOsVerticalOverscroll(overscrollState),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "settings_large_title") {
                    Text(
                        text = strings.settingsTitle,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(start = 6.dp, top = 4.dp, bottom = 6.dp)
                            .hyperOsCardMotion(
                                listState = listState,
                                itemIndex = 0,
                                overscrollState = overscrollState
                            )
                            .graphicsLayer {
                                val fade = (1f - collapseProgress * 1.35f).coerceIn(0f, 1f)
                                alpha = fade
                                val scale = 1f - 0.06f * collapseProgress
                                scaleX = scale
                                scaleY = scale
                            }
                    )
                }

                // Section 1: Appearance & Language (Follow System Dark Mode, Dark Mode, Monet, Language)
                item(key = "settings_appearance") {
                    Column(
                        modifier = Modifier.hyperOsCardMotion(
                            listState = listState,
                            itemIndex = 1,
                            overscrollState = overscrollState
                        )
                    ) {
                        SectionLabel(strings.sectionAppearance)
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Column {
                                SettingSwitchRow(
                                    icon = Icons.Rounded.BrightnessAuto,
                                    title = strings.followSystemTitle,
                                    subtitle = if (settings.followSystemTheme) {
                                        strings.followSystemOnSub(isSystemDark)
                                    } else {
                                        strings.followSystemOffSub
                                    },
                                    checked = settings.followSystemTheme,
                                    onCheckedChange = onFollowSystemThemeChange
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )

                                SettingSwitchRow(
                                    icon = Icons.Rounded.DarkMode,
                                    title = strings.darkModeTitle,
                                    subtitle = when {
                                        settings.followSystemTheme -> strings.darkModeSystemSub(isSystemDark)
                                        effectiveDarkTheme -> strings.darkModeOnSub
                                        else -> strings.darkModeOffSub
                                    },
                                    checked = effectiveDarkTheme,
                                    onCheckedChange = onDarkModeChange
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )

                                SettingSwitchRow(
                                    icon = Icons.Rounded.Palette,
                                    title = strings.monetTitle,
                                    subtitle = when {
                                        !monetSupported -> strings.monetUnsupportedSub
                                        settings.isMonetEnabled -> strings.monetOnSub
                                        else -> strings.monetOffSub
                                    },
                                    checked = settings.isMonetEnabled && monetSupported,
                                    enabled = monetSupported,
                                    onCheckedChange = onMonetChange
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )

                                ThemePalettePreviewRow(label = strings.currentPaletteLabel)

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )

                                // Multi-language picker (Follow System / 简体中文 / 繁體中文 / English / 日本語)
                                val currentLangName = if (settings.language == AppLanguage.SYSTEM) {
                                    strings.languageFollowSystemLabel
                                } else {
                                    settings.language.nativeLabel
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Language,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column {
                                            Text(
                                                text = strings.languageTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = strings.languageSub(currentLangName),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        AppLanguage.entries.forEach { lang ->
                                            val chipLabel = if (lang == AppLanguage.SYSTEM) {
                                                strings.languageFollowSystemLabel
                                            } else {
                                                lang.nativeLabel
                                            }
                                            FilterChip(
                                                selected = settings.language == lang,
                                                onClick = { onLanguageChange(lang) },
                                                label = { Text(chipLabel) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 2: Signal Monitoring preferences
                item(key = "settings_monitoring") {
                    Column(
                        modifier = Modifier.hyperOsCardMotion(
                            listState = listState,
                            itemIndex = 2,
                            overscrollState = overscrollState
                        )
                    ) {
                        SectionLabel(strings.sectionMonitoring)
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Column {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Speed,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column {
                                            Text(
                                                text = strings.refreshIntervalTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = strings.refreshIntervalSub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(1, 2, 5).forEach { seconds ->
                                            FilterChip(
                                                selected = settings.refreshIntervalSeconds == seconds,
                                                onClick = { onRefreshIntervalChange(seconds) },
                                                label = { Text(strings.secondsUnit(seconds)) }
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )

                                SettingSwitchRow(
                                    icon = Icons.Rounded.BrightnessHigh,
                                    title = strings.keepScreenOnTitle,
                                    subtitle = if (settings.keepScreenOn) {
                                        strings.keepScreenOnSubOn
                                    } else {
                                        strings.keepScreenOnSubOff
                                    },
                                    checked = settings.keepScreenOn,
                                    onCheckedChange = onKeepScreenOnChange
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )

                                SettingSwitchRow(
                                    icon = Icons.Rounded.Science,
                                    title = strings.demoModeTitle,
                                    subtitle = strings.demoModeSub,
                                    checked = settings.isDemoMode,
                                    onCheckedChange = onDemoModeChange
                                )
                            }
                        }
                    }
                }

                // Section 3: About
                item(key = "settings_about") {
                    Column(
                        modifier = Modifier.hyperOsCardMotion(
                            listState = listState,
                            itemIndex = 3,
                            overscrollState = overscrollState
                        )
                    ) {
                        SectionLabel(strings.sectionAbout)
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "SkyCell v1.7.0 · Material Design 3",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = strings.aboutDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "settings_bottom_spacer") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.hyperOsPressScale(0.985f) else Modifier)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                }
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    }
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun ThemePalettePreviewRow(label: String) {
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.surfaceContainerHighest
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            colors.forEach { color ->
                SwatchDot(color = color)
            }
        }
    }
}

@Composable
private fun SwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(color)
    )
}
