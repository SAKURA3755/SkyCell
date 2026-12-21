package com.signalmonitor.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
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
import com.signalmonitor.app.model.AppSettings
import com.signalmonitor.app.ui.components.HyperOsScrollContainer
import com.signalmonitor.app.ui.components.hyperOsCardMotion
import com.signalmonitor.app.ui.components.hyperOsPressScale
import com.signalmonitor.app.ui.components.hyperOsVerticalOverscroll
import com.signalmonitor.app.ui.components.rememberHyperOsOverscrollState
import com.signalmonitor.app.ui.theme.isMonetSupported

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onDarkModeChange: (Boolean) -> Unit,
    onMonetChange: (Boolean) -> Unit,
    onRefreshIntervalChange: (Int) -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    val listState = rememberLazyListState()
    val overscrollState = rememberHyperOsOverscrollState()
    val monetSupported = isMonetSupported()
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { 52.dp.toPx() }

    // Smooth HyperOS 4 collapsing large title progress (0f = expanded, 1f = collapsed into TopBar)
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
                        // Compact title smoothly glides up & fades in as the large title collapses
                        Text(
                            text = "设置",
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
                                contentDescription = "返回"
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
                // Item 0: HyperOS 4 signature Large Title that glides with spring bounce & collapses smoothly
                item(key = "settings_large_title") {
                    Text(
                        text = "设置",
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

                // Item 1: Appearance (Dark mode + Monet Dynamic Color)
                item(key = "settings_appearance") {
                    Column(
                        modifier = Modifier.hyperOsCardMotion(
                            listState = listState,
                            itemIndex = 1,
                            overscrollState = overscrollState
                        )
                    ) {
                        SectionLabel("外观与主题")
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
                                    icon = Icons.Rounded.DarkMode,
                                    title = "暗色模式",
                                    subtitle = if (settings.isDarkMode) "已开启深色主题" else "已使用浅色主题",
                                    checked = settings.isDarkMode,
                                    onCheckedChange = onDarkModeChange
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )

                                SettingSwitchRow(
                                    icon = Icons.Rounded.Palette,
                                    title = "莫奈取色",
                                    subtitle = when {
                                        !monetSupported -> "需要 Android 12 及以上系统，当前使用默认主题"
                                        settings.isMonetEnabled -> "已开启 Material You 壁纸动态取色"
                                        else -> "已关闭，使用默认 Material 3 翡翠配色"
                                    },
                                    checked = settings.isMonetEnabled && monetSupported,
                                    enabled = monetSupported,
                                    onCheckedChange = onMonetChange
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )

                                ThemePalettePreviewRow()
                            }
                        }
                    }
                }

                // Item 2: Signal Monitoring preferences
                item(key = "settings_monitoring") {
                    Column(
                        modifier = Modifier.hyperOsCardMotion(
                            listState = listState,
                            itemIndex = 2,
                            overscrollState = overscrollState
                        )
                    ) {
                        SectionLabel("信号采集")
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
                                                text = "自动刷新间隔",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "控制实时采集基站频段与 RSRP 数据的频率",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(1, 2, 5).forEach { seconds ->
                                            FilterChip(
                                                selected = settings.refreshIntervalSeconds == seconds,
                                                onClick = { onRefreshIntervalChange(seconds) },
                                                label = { Text("${seconds} 秒") }
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )

                                SettingSwitchRow(
                                    icon = Icons.Rounded.Science,
                                    title = "演示模式",
                                    subtitle = "模拟卡 1 (5G SA)、卡 2 (5G NSA) 及多国卫星（北斗/GPS/伽利略等）实时数据",
                                    checked = settings.isDemoMode,
                                    onCheckedChange = onDemoModeChange
                                )
                            }
                        }
                    }
                }

                // Item 3: About
                item(key = "settings_about") {
                    Column(
                        modifier = Modifier.hyperOsCardMotion(
                            listState = listState,
                            itemIndex = 3,
                            overscrollState = overscrollState
                        )
                    ) {
                        SectionLabel("关于")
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
                                        text = "SkyCell v1.4.1 · Material Design 3",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "支持双卡 4G/5G 频段解析、多国 GNSS 卫星监控与随动指南针方位图，内置类澎湃 OS 物理弹簧动效。",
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
private fun ThemePalettePreviewRow() {
    val colors = listOf(
        "主色" to MaterialTheme.colorScheme.primary,
        "主容器" to MaterialTheme.colorScheme.primaryContainer,
        "辅色" to MaterialTheme.colorScheme.secondary,
        "强调色" to MaterialTheme.colorScheme.tertiary,
        "表面" to MaterialTheme.colorScheme.surfaceContainerHighest
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "当前调色板",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            colors.forEach { (_, color) ->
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
