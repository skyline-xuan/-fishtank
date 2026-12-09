package com.example.fishtank.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fishtank.R
import com.example.fishtank.data.AppSettings
import com.example.fishtank.data.CapsuleColorDefaults
import com.example.fishtank.data.ThemeMode
import com.example.fishtank.ui.PermissionSummary
import com.example.fishtank.ui.components.AdaptiveLayoutSpec
import com.example.fishtank.ui.components.LiquidGlassCard
import com.example.fishtank.ui.components.PageHeader
import com.example.fishtank.ui.components.UnifiedCardShape
import kotlin.math.roundToInt

private enum class CustomColorTarget {
    BATTERY, NOTE
}

@Composable
fun SettingsScreen(
    layoutSpec: AdaptiveLayoutSpec,
    settings: AppSettings,
    permissions: PermissionSummary,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAmbientMotionChange: (Boolean) -> Unit,
    onBatteryCapsuleColorChange: (Int) -> Unit,
    onNoteCapsuleColorChange: (Int) -> Unit,
    onDisconnectDelayChange: (Int) -> Unit,
    onRefreshWidgets: () -> Unit,
    onOpenPromotedNotificationSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit
) {
    var editingColorTarget by remember { mutableStateOf<CustomColorTarget?>(null) }

    editingColorTarget?.let { target ->
        val isBattery = target == CustomColorTarget.BATTERY
        CustomCapsuleColorDialog(
            title = if (isBattery) "自定义电量胶囊颜色" else "自定义便签胶囊颜色",
            previewIcon = if (isBattery) {
                painterResource(id = R.drawable.ic_headset)
            } else {
                rememberVectorPainter(Icons.Default.Edit)
            },
            previewText = if (isBattery) "88%" else "胶囊便签",
            initialColor = if (isBattery) settings.batteryCapsuleColor else settings.noteCapsuleColor,
            defaultColor = if (isBattery) {
                CapsuleColorDefaults.DEFAULT_BATTERY_COLOR
            } else {
                CapsuleColorDefaults.DEFAULT_NOTE_COLOR
            },
            onDismiss = { editingColorTarget = null },
            onConfirm = { chosenColor ->
                if (isBattery) {
                    onBatteryCapsuleColorChange(chosenColor)
                } else {
                    onNoteCapsuleColorChange(chosenColor)
                }
                editingColorTarget = null
            }
        )
    }

    val contentMaxWidth = if (layoutSpec.useTwoPaneLayout) 1100.dp else 640.dp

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
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = contentMaxWidth)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = layoutSpec.contentStartPadding,
                end = layoutSpec.contentEndPadding,
                top = layoutSpec.contentTopPadding,
                bottom = if (layoutSpec.useSideRail) 36.dp else 120.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "header") {
                PageHeader(
                    title = "设置",
                    subtitle = "外观、胶囊配色与系统权限管理"
                )
            }

            if (layoutSpec.useTwoPaneLayout) {
                item(key = "tablet_two_column") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            AppearanceSettingsSection(
                                settings = settings,
                                onThemeModeChange = onThemeModeChange,
                                onAmbientMotionChange = onAmbientMotionChange
                            )
                            CapsuleColorsSettingsSection(
                                settings = settings,
                                onBatteryCapsuleColorChange = onBatteryCapsuleColorChange,
                                onNoteCapsuleColorChange = onNoteCapsuleColorChange,
                                onEditBatteryCustom = { editingColorTarget = CustomColorTarget.BATTERY },
                                onEditNoteCustom = { editingColorTarget = CustomColorTarget.NOTE }
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            MonitorWidgetSettingsSection(
                                settings = settings,
                                onDisconnectDelayChange = onDisconnectDelayChange,
                                onRefreshWidgets = onRefreshWidgets
                            )
                            PermissionsSettingsSection(
                                permissions = permissions,
                                onOpenPromotedNotificationSettings = onOpenPromotedNotificationSettings,
                                onOpenNotificationSettings = onOpenNotificationSettings,
                                onOpenAppDetailsSettings = onOpenAppDetailsSettings
                            )
                            AboutSettingsSection()
                        }
                    }
                }
            } else {
                item(key = "appearance") {
                    AppearanceSettingsSection(
                        settings = settings,
                        onThemeModeChange = onThemeModeChange,
                        onAmbientMotionChange = onAmbientMotionChange
                    )
                }

                item(key = "capsule_colors") {
                    CapsuleColorsSettingsSection(
                        settings = settings,
                        onBatteryCapsuleColorChange = onBatteryCapsuleColorChange,
                        onNoteCapsuleColorChange = onNoteCapsuleColorChange,
                        onEditBatteryCustom = { editingColorTarget = CustomColorTarget.BATTERY },
                        onEditNoteCustom = { editingColorTarget = CustomColorTarget.NOTE }
                    )
                }

                item(key = "monitor_widget") {
                    MonitorWidgetSettingsSection(
                        settings = settings,
                        onDisconnectDelayChange = onDisconnectDelayChange,
                        onRefreshWidgets = onRefreshWidgets
                    )
                }

                item(key = "permissions") {
                    PermissionsSettingsSection(
                        permissions = permissions,
                        onOpenPromotedNotificationSettings = onOpenPromotedNotificationSettings,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onOpenAppDetailsSettings = onOpenAppDetailsSettings
                    )
                }

                item(key = "about") {
                    AboutSettingsSection()
                }
            }
        }
    }
}

@Composable
private fun AppearanceSettingsSection(
    settings: AppSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAmbientMotionChange: (Boolean) -> Unit
) {
    SettingsGroup(title = "外观与显示") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "主题模式",
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    OptionChip(
                        label = mode.label,
                        selected = settings.themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        SettingsDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onAmbientMotionChange(!settings.ambientMotionEnabled) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "流动水光背景",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "关闭后使用极简静态渐变背景更省电",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = settings.ambientMotionEnabled,
                onCheckedChange = onAmbientMotionChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

@Composable
private fun CapsuleColorsSettingsSection(
    settings: AppSettings,
    onBatteryCapsuleColorChange: (Int) -> Unit,
    onNoteCapsuleColorChange: (Int) -> Unit,
    onEditBatteryCustom: () -> Unit,
    onEditNoteCustom: () -> Unit
) {
    SettingsGroup(title = "实况通知颜色") {
        CapsuleColorPickerBlock(
            title = "蓝牙电量胶囊",
            previewIcon = painterResource(id = R.drawable.ic_headset),
            previewText = "88%",
            selectedColor = settings.batteryCapsuleColor,
            onSelectColor = onBatteryCapsuleColorChange,
            onOpenCustomPicker = onEditBatteryCustom
        )

        SettingsDivider()

        CapsuleColorPickerBlock(
            title = "胶囊便签",
            previewIcon = rememberVectorPainter(Icons.Default.Edit),
            previewText = "便签",
            selectedColor = settings.noteCapsuleColor,
            onSelectColor = onNoteCapsuleColorChange,
            onOpenCustomPicker = onEditNoteCustom
        )
    }
}

@Composable
private fun MonitorWidgetSettingsSection(
    settings: AppSettings,
    onDisconnectDelayChange: (Int) -> Unit,
    onRefreshWidgets: () -> Unit
) {
    SettingsGroup(title = "蓝牙监控与小组件") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "断开连接防抖延迟",
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "蓝牙瞬断重连时保留胶囊，超时后再自动清除",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(3, 5, 10).forEach { seconds ->
                    OptionChip(
                        label = "${seconds} 秒",
                        selected = settings.disconnectDelaySeconds == seconds,
                        onClick = { onDisconnectDelayChange(seconds) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        SettingsDivider()

        SettingsActionRow(
            title = "立即刷新桌面小组件",
            subtitle = "手动同步当前耳机电量与胶囊便签内容",
            trailingText = "刷新",
            onClick = onRefreshWidgets
        )
    }
}

@Composable
private fun PermissionsSettingsSection(
    permissions: PermissionSummary,
    onOpenPromotedNotificationSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit
) {
    SettingsGroup(title = "实况通知与权限") {
        SettingsActionRow(
            title = "实况通知（实时窗）设置",
            subtitle = "One UI 9 需在开发者选项开启“适用于所有应用的实时通知”",
            trailingText = if (permissions.promotedNotificationsAllowed) "已允许" else "去设置",
            trailingAccent = !permissions.promotedNotificationsAllowed,
            onClick = onOpenPromotedNotificationSettings
        )

        SettingsDivider()

        SettingsActionRow(
            title = "通知权限",
            subtitle = "用于显示状态栏电量与便签胶囊",
            trailingText = if (permissions.notificationGranted) "已授权" else "未授权",
            trailingAccent = !permissions.notificationGranted,
            onClick = onOpenNotificationSettings
        )

        SettingsDivider()

        SettingsActionRow(
            title = "附近设备（蓝牙）权限",
            subtitle = "用于读取蓝牙耳机连接状态与实时电量",
            trailingText = if (permissions.bluetoothGranted) "已授权" else "未授权",
            trailingAccent = !permissions.bluetoothGranted,
            onClick = onOpenAppDetailsSettings
        )

        SettingsDivider()

        SettingsActionRow(
            title = "电池与后台运行",
            subtitle = "建议在应用详情中将电池设为“不受限制”防止断连",
            trailingText = "前往",
            onClick = onOpenAppDetailsSettings
        )
    }
}

@Composable
private fun AboutSettingsSection() {
    SettingsGroup(title = "关于") {
        SettingsInfoRow(
            title = "电子鱼缸 (skyline)",
            value = "v1.0.2"
        )
        SettingsDivider()
        SettingsInfoRow(
            title = "运行环境",
            value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        )
    }
}

@Composable
private fun CapsuleColorPickerBlock(
    title: String,
    previewIcon: Painter,
    previewText: String,
    selectedColor: Int,
    onSelectColor: (Int) -> Unit,
    onOpenCustomPicker: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            LiveCapsuleMiniPreview(
                colorInt = selectedColor,
                icon = previewIcon,
                text = previewText
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = onOpenCustomPicker,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "自定义",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CapsuleColorDefaults.PRESET_COLORS.forEach { (_, colorInt) ->
                val isSelected = (colorInt and 0x00FFFFFF) == (selectedColor and 0x00FFFFFF)
                val swatchColor = Color(colorInt)
                val checkTint = if (swatchColor.luminance() > 0.6f) Color(0xFF1A1D22) else Color.White

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .then(
                            if (isSelected) {
                                Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), CircleShape)
                            } else {
                                Modifier.border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            }
                        )
                        .clickable { onSelectColor(colorInt) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = checkTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCapsuleMiniPreview(
    colorInt: Int,
    icon: Painter,
    text: String
) {
    val bgColor = Color(colorInt)
    val contentTint = if (bgColor.luminance() > 0.62f) Color(0xFF1A1D22) else Color.White

    Surface(
        shape = CircleShape,
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = contentTint,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CustomCapsuleColorDialog(
    title: String,
    previewIcon: Painter,
    previewText: String,
    initialColor: Int,
    defaultColor: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var red by remember { mutableIntStateOf((initialColor shr 16) and 0xFF) }
    var green by remember { mutableIntStateOf((initialColor shr 8) and 0xFF) }
    var blue by remember { mutableIntStateOf(initialColor and 0xFF) }

    val currentColor = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
    var hexInput by remember { mutableStateOf(CapsuleColorDefaults.formatHexColor(currentColor)) }
    var hexError by remember { mutableStateOf(false) }

    fun applyColorInt(colorInt: Int) {
        red = (colorInt shr 16) and 0xFF
        green = (colorInt shr 8) and 0xFF
        blue = colorInt and 0xFF
        hexInput = CapsuleColorDefaults.formatHexColor(colorInt)
        hexError = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = UnifiedCardShape,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                LiveCapsuleMiniPreview(
                    colorInt = currentColor,
                    icon = previewIcon,
                    text = previewText
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RgbSliderRow(
                    label = "R",
                    value = red,
                    activeColor = Color(0xFFFF453A),
                    onValueChange = {
                        red = it
                        hexInput = CapsuleColorDefaults.formatHexColor((0xFF shl 24) or (red shl 16) or (green shl 8) or blue)
                        hexError = false
                    }
                )
                RgbSliderRow(
                    label = "G",
                    value = green,
                    activeColor = Color(0xFF34C759),
                    onValueChange = {
                        green = it
                        hexInput = CapsuleColorDefaults.formatHexColor((0xFF shl 24) or (red shl 16) or (green shl 8) or blue)
                        hexError = false
                    }
                )
                RgbSliderRow(
                    label = "B",
                    value = blue,
                    activeColor = Color(0xFF007AFF),
                    onValueChange = {
                        blue = it
                        hexInput = CapsuleColorDefaults.formatHexColor((0xFF shl 24) or (red shl 16) or (green shl 8) or blue)
                        hexError = false
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { value ->
                        hexInput = value.uppercase().take(7)
                        val parsed = CapsuleColorDefaults.parseHexColorOrNull(hexInput)
                        if (parsed != null) {
                            red = (parsed shr 16) and 0xFF
                            green = (parsed shr 8) and 0xFF
                            blue = parsed and 0xFF
                            hexError = false
                        } else {
                            hexError = hexInput.isNotBlank()
                        }
                    },
                    label = { Text("十六进制色值 (#RRGGBB)") },
                    isError = hexError,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(currentColor) },
                enabled = !hexError
            ) {
                Text("应用", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { applyColorInt(defaultColor) }) {
                    Text("恢复默认")
                }
                TextButton(onClick = onDismiss) {
                    Text("取消")
                }
            }
        }
    )
}

@Composable
private fun RgbSliderRow(
    label: String,
    value: Int,
    activeColor: Color,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = activeColor,
            modifier = Modifier.width(20.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = activeColor,
                activeTrackColor = activeColor
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.width(32.dp)
        )
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        LiquidGlassCard(
            shape = UnifiedCardShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    }
    val textColor = if (selected) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bgColor,
        modifier = modifier.height(36.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    trailingText: String,
    trailingAccent: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = trailingText,
            style = MaterialTheme.typography.labelLarge,
            color = if (trailingAccent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingsInfoRow(
    title: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    )
}
