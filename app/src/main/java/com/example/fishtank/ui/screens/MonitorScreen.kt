package com.example.fishtank.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fishtank.R
import com.example.fishtank.data.EarbudState
import com.example.fishtank.ui.components.AdaptiveLayoutSpec
import com.example.fishtank.ui.components.LiquidGlassActionButton
import com.example.fishtank.ui.components.LiquidGlassButton
import com.example.fishtank.ui.components.LiquidGlassCard
import com.example.fishtank.ui.components.LiquidGlassSurface
import com.example.fishtank.ui.components.PageHeader
import com.example.fishtank.ui.components.UnifiedCardShape
import com.kyant.backdrop.Backdrop

@Composable
fun MonitorScreen(
    backdrop: Backdrop,
    layoutSpec: AdaptiveLayoutSpec,
    earbudState: EarbudState,
    showPromotedHint: Boolean,
    onForceRefresh: () -> Unit,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onDismissPromotedHint: () -> Unit
) {
    if (layoutSpec.useTwoPaneLayout) {
        MonitorTwoPaneLayout(
            backdrop = backdrop,
            layoutSpec = layoutSpec,
            earbudState = earbudState,
            showPromotedHint = showPromotedHint,
            onForceRefresh = onForceRefresh,
            onStartService = onStartService,
            onStopService = onStopService,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onDismissPromotedHint = onDismissPromotedHint
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .then(
                    if (layoutSpec.useSideRail) {
                        Modifier.displayCutoutPadding().navigationBarsPadding()
                    } else {
                        Modifier
                    }
                )
                .padding(
                    start = layoutSpec.contentStartPadding,
                    end = layoutSpec.contentEndPadding,
                    top = layoutSpec.contentTopPadding,
                    bottom = layoutSpec.contentBottomPadding
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PageHeader(
                    title = "设备监控",
                    subtitle = "点按中间玻璃球可强制刷新电量"
                )

                if (showPromotedHint) {
                    Spacer(modifier = Modifier.height(14.dp))
                    PromotedHintBanner(
                        backdrop = backdrop,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onDismissPromotedHint = onDismissPromotedHint
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                BatteryDialCluster(
                    backdrop = backdrop,
                    earbudState = earbudState,
                    orbSize = if (layoutSpec.useSideRail) 244.dp else 228.dp,
                    onForceRefresh = onForceRefresh
                )

                Spacer(modifier = Modifier.weight(1f))

                MonitorActionRow(
                    backdrop = backdrop,
                    onStartService = onStartService,
                    onStopService = onStopService
                )
            }
        }
    }
}

@Composable
private fun MonitorTwoPaneLayout(
    backdrop: Backdrop,
    layoutSpec: AdaptiveLayoutSpec,
    earbudState: EarbudState,
    showPromotedHint: Boolean,
    onForceRefresh: () -> Unit,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onDismissPromotedHint: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(
                start = layoutSpec.contentStartPadding,
                end = layoutSpec.contentEndPadding,
                top = layoutSpec.contentTopPadding,
                bottom = layoutSpec.contentBottomPadding
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left pane: Hero Liquid Glass battery dial & device pill
            Box(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                BatteryDialCluster(
                    backdrop = backdrop,
                    earbudState = earbudState,
                    orbSize = if (layoutSpec.isCompactHeight) 176.dp else 248.dp,
                    onForceRefresh = onForceRefresh
                )
            }

            // Right pane: Header, status summary card & service actions
            Column(
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                PageHeader(
                    title = "设备监控",
                    subtitle = "点按左侧玻璃球可强制刷新蓝牙耳机电量"
                )

                if (showPromotedHint) {
                    Spacer(modifier = Modifier.height(14.dp))
                    PromotedHintBanner(
                        backdrop = backdrop,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onDismissPromotedHint = onDismissPromotedHint
                    )
                }

                if (!layoutSpec.isCompactHeight) {
                    Spacer(modifier = Modifier.height(22.dp))
                    LiquidGlassCard(
                        shape = UnifiedCardShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "连接状态概览",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                            Text(
                                text = when {
                                    earbudState.hasBatteryLevel ->
                                        "${earbudState.displayDeviceName} 已连接，当前电量 ${earbudState.batteryLevel}%"
                                    earbudState.isConnected ->
                                        "${earbudState.displayDeviceName} 已连接，正在读取实时电量..."
                                    else ->
                                        "当前未检测到已连接的蓝牙音频设备"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "耳机切换至其他设备或断开连接后，实况胶囊会在防抖延迟后自动清理并同步桌面小组件。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (layoutSpec.isCompactHeight) 18.dp else 24.dp))

                MonitorActionRow(
                    backdrop = backdrop,
                    onStartService = onStartService,
                    onStopService = onStopService
                )
            }
        }
    }
}

@Composable
private fun BatteryDialCluster(
    backdrop: Backdrop,
    earbudState: EarbudState,
    orbSize: Dp,
    onForceRefresh: () -> Unit
) {
    val dialFontSize = if (orbSize < 200.dp) 62.sp else 84.sp
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LiquidGlassButton(
            backdrop = backdrop,
            shape = CircleShape,
            onClick = onForceRefresh,
            refractionHeight = 20.dp,
            refractionAmount = 34.dp,
            chromaticAberration = true,
            pressScale = 1.05f,
            modifier = Modifier.size(orbSize)
        ) {
            val displayBattery = if (earbudState.hasBatteryLevel) {
                "${earbudState.batteryLevel}%"
            } else {
                "--"
            }
            Text(
                text = displayBattery,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = dialFontSize,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-2).sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(if (orbSize < 200.dp) 14.dp else 22.dp))

        LiquidGlassSurface(
            backdrop = backdrop,
            shape = CircleShape,
            refractionHeight = 12.dp,
            refractionAmount = 22.dp,
            chromaticAberration = false
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_headset),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                val statusLabel = when {
                    !earbudState.isConnected -> "未连接设备"
                    earbudState.hasBatteryLevel -> earbudState.displayDeviceName
                    else -> "${earbudState.displayDeviceName} · 读取电量中"
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun PromotedHintBanner(
    backdrop: Backdrop,
    onOpenNotificationSettings: () -> Unit,
    onDismissPromotedHint: () -> Unit
) {
    LiquidGlassSurface(
        backdrop = backdrop,
        shape = RoundedCornerShape(18.dp),
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        tintOverride = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenNotificationSettings)
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "未开启实时通知权限，点此前往（若已在开发者选项开启可忽略）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismissPromotedHint,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "忽略提示",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MonitorActionRow(
    backdrop: Backdrop,
    onStartService: () -> Unit,
    onStopService: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LiquidGlassActionButton(
            backdrop = backdrop,
            text = "启动服务",
            icon = rememberVectorPainter(Icons.Default.Check),
            isPrimary = true,
            onClick = onStartService,
            modifier = Modifier.weight(1f)
        )

        LiquidGlassActionButton(
            backdrop = backdrop,
            text = "彻底关闭",
            icon = rememberVectorPainter(Icons.Default.Close),
            isPrimary = false,
            contentColor = MaterialTheme.colorScheme.error,
            onClick = onStopService,
            modifier = Modifier.weight(1f)
        )
    }
}
