package com.example.fishtank.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.example.fishtank.R
import com.example.fishtank.data.EarbudState
import com.example.fishtank.service.BatteryMonitorService
import com.example.fishtank.service.NoteService
// 🔥 第2步：这里自动引入了你写好的主题
import com.example.fishtank.ui.theme.FishTankTheme

class MainActivity : ComponentActivity() {

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val isNotifGranted = permissions[Manifest.permission.POST_NOTIFICATIONS] ?: false
        val isBluetoothGranted = permissions[Manifest.permission.BLUETOOTH_CONNECT] ?: false
        if (!isNotifGranted || !isBluetoothGranted) {
            Toast.makeText(this, "建议授予所有权限以获得最佳体验", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkAndRequestPermissions()

        setContent {
            // 🔥 第3步：这里使用了 FishTankTheme 来包裹界面
            FishTankTheme {
                val isDark = isSystemInDarkTheme()

                // 背景渐变逻辑保留在 UI 层
                val gradientColors = if (isDark) {
                    listOf(Color(0xFF050505), Color(0xFF0F1115), Color(0xFF1A1A1A))
                } else {
                    listOf(Color(0xFFD6EAF8), Color(0xFFEBF5FB), Color(0xFFFFFFFF))
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(gradientColors))
                ) {
                    MainScreen()
                }
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissionsToRequest = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
        if (permissionsToRequest.isNotEmpty()) {
            requestPermissionsLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }
}

// ... 下面的 MainScreen, MonitorPage, NotePage 等代码保持不变，直接用原来的即可 ...
// 为了节省篇幅，下面这部分你可以直接保留你原来的，或者需要我完整发出来也可以告诉我。
@Composable
fun MainScreen() {
    var currentTab by remember { mutableIntStateOf(0) }

    val deviceName by EarbudState.deviceName.collectAsStateWithLifecycle()
    val batteryLevel by EarbudState.batteryLevel.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = currentTab,
            animationSpec = tween(300),
            label = "TabSwitch",
            modifier = Modifier.fillMaxSize()
        ) { tabIndex ->
            if (tabIndex == 0) {
                MonitorPage(deviceName, batteryLevel)
            } else {
                NotePage()
            }
        }

        FloatingBottomBar(
            currentTab = currentTab,
            onTabSelected = { currentTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
        )
    }
}

@Composable
fun MonitorPage(deviceName: String, batteryLevel: Int) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(top = 60.dp, bottom = 100.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "设备监控",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )

        Text(
            text = "点按中间圆环可强制刷新",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(modifier = Modifier.weight(1f))

        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            if (isDark) {
                                listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), Color.Transparent)
                            } else {
                                listOf(Color.White.copy(alpha = 0.6f), Color.Transparent)
                            }
                        )
                    )
                    .clickable {
                        val intent = Intent(context, BatteryMonitorService::class.java)
                        intent.action = "ACTION_FORCE_REFRESH"
                        context.startForegroundService(intent)
                        Toast.makeText(context, "正在强制获取电量...", Toast.LENGTH_SHORT).show()
                    }
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val displayBattery = if (batteryLevel >= 0) "$batteryLevel%" else "--"
                Text(
                    text = displayBattery,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 96.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-2).sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_headset),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (batteryLevel >= 0) deviceName else "未连接设备",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            BigRoundButton(
                text = "启动服务",
                icon = rememberVectorPainter(Icons.Default.Check),
                color = MaterialTheme.colorScheme.primary,
                onClick = {
                    val intent = Intent(context, BatteryMonitorService::class.java)
                    context.startForegroundService(intent)
                    Toast.makeText(context, "服务已启动", Toast.LENGTH_SHORT).show()
                }
            )

            BigRoundButton(
                text = "彻底关闭",
                icon = rememberVectorPainter(Icons.Default.Close),
                color = MaterialTheme.colorScheme.error,
                onClick = {
                    val intent = Intent(context, BatteryMonitorService::class.java)
                    intent.action = "ACTION_STOP_ALL"
                    context.startForegroundService(intent)
                    Toast.makeText(context, "服务已关闭", Toast.LENGTH_SHORT).show()
                }
            )
        }
        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun NotePage() {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()

    val prefs = remember { context.getSharedPreferences("FishTankPrefs", Context.MODE_PRIVATE) }
    var textInput by remember { mutableStateOf(prefs.getString("KEY_NOTE", "") ?: "") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(top = 60.dp, bottom = 100.dp)
    ) {
        Text(
            text = "胶囊便签",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "设置显示在通知栏的内容",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )

        Spacer(modifier = Modifier.height(24.dp))

        val cardColor = if (isDark) Color(0xFF1E1E1E).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.7f)

        Card(
            modifier = Modifier.fillMaxWidth().weight(1f),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            TextField(
                value = textInput,
                onValueChange = { textInput = it },
                placeholder = {
                    Text(
                        "在此输入提醒事项...",
                        color = if(isDark) Color.Gray else Color.Gray.copy(alpha = 0.5f)
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(
                onClick = {
                    try {
                        val intent = Intent(context, NoteService::class.java)
                        intent.action = "ACTION_UPDATE_NOTE"
                        intent.putExtra("EXTRA_CONTENT", textInput)
                        context.startService(intent) // 注意：这里用 startService 即可，对应 NoteService
                        Toast.makeText(context, "便签已发送", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) { e.printStackTrace() }
                },
                modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("发送通知")
            }

            Button(
                onClick = {
                    val intent = Intent(context, NoteService::class.java)
                    intent.action = "ACTION_CLEAR_NOTE"
                    context.startService(intent)
                    textInput = ""
                    Toast.makeText(context, "已清除", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(0.4f).height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp)
            ) {
                Text("清除")
            }
        }
    }
}

@Composable
fun FloatingBottomBar(
    currentTab: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val barColor = if (isDark) Color(0xFF1E1E1E) else Color.White
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)

    Surface(
        modifier = modifier
            .height(64.dp)
            .shadow(16.dp, CircleShape, spotColor = shadowColor),
        shape = CircleShape,
        color = barColor,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabItem(
                text = "电量监控",
                icon = painterResource(id = R.drawable.ic_headset),
                isSelected = currentTab == 0,
                onClick = { onTabSelected(0) }
            )
            Spacer(modifier = Modifier.width(4.dp))
            TabItem(
                text = "便签设置",
                icon = rememberVectorPainter(Icons.Default.Edit),
                isSelected = currentTab == 1,
                onClick = { onTabSelected(1) }
            )
        }
    }
}

@Composable
fun TabItem(
    text: String,
    icon: Painter,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent
    val contentColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)

    Surface(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        color = backgroundColor,
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = icon,
                contentDescription = text,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            if (isSelected) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun BigRoundButton(
    text: String,
    icon: Painter,
    color: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = color.copy(alpha = 0.1f),
            contentColor = color
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painter = icon, contentDescription = text, modifier = Modifier.size(28.dp))
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
    }
}