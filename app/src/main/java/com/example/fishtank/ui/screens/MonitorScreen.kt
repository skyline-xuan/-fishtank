package com.example.fishtank.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fishtank.R
import com.example.fishtank.data.EarbudState
import com.example.fishtank.ui.components.LiquidGlassActionButton
import com.example.fishtank.ui.components.LiquidGlassButton
import com.example.fishtank.ui.components.LiquidGlassSurface
import com.example.fishtank.ui.components.PageHeader
import com.example.fishtank.ui.components.UnifiedPageHorizontalPadding
import com.kyant.backdrop.Backdrop

@Composable
fun MonitorScreen(
    backdrop: Backdrop,
    earbudState: EarbudState,
    showPromotedHint: Boolean,
    onForceRefresh: () -> Unit,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onDismissPromotedHint: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = UnifiedPageHorizontalPadding)
            .padding(top = 24.dp, bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PageHeader(
            title = "设备监控",
            subtitle = "点按中间玻璃球可强制刷新电量"
        )

        if (showPromotedHint) {
            Spacer(modifier = Modifier.height(14.dp))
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

        Spacer(modifier = Modifier.weight(1f))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Crystal Liquid Glass battery dial orb
            LiquidGlassButton(
                backdrop = backdrop,
                shape = CircleShape,
                onClick = onForceRefresh,
                refractionHeight = 20.dp,
                refractionAmount = 34.dp,
                pressScale = 1.05f,
                modifier = Modifier.size(228.dp)
            ) {
                val displayBattery = if (earbudState.hasBatteryLevel) {
                    "${earbudState.batteryLevel}%"
                } else {
                    "--"
                }
                Text(
                    text = displayBattery,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 84.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-2).sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Separate crystal Liquid Glass device pill
            LiquidGlassSurface(
                backdrop = backdrop,
                shape = CircleShape,
                refractionHeight = 12.dp,
                refractionAmount = 22.dp,
                chromaticAberration = true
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

        Spacer(modifier = Modifier.weight(1f))

        // Unified full-capsule action row matching NoteScreen's button geometry & baseline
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
}
