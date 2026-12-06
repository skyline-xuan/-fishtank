package com.example.fishtank.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fishtank.ui.components.FloatingBottomBar
import com.example.fishtank.ui.screens.MonitorScreen
import com.example.fishtank.ui.screens.NoteScreen
import com.example.fishtank.ui.theme.FishTankTheme
import com.example.fishtank.ui.theme.GradientDark1
import com.example.fishtank.ui.theme.GradientDark2
import com.example.fishtank.ui.theme.GradientDark3
import com.example.fishtank.ui.theme.GradientLight1
import com.example.fishtank.ui.theme.GradientLight2
import com.example.fishtank.ui.theme.GradientLight3

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (!hasAllRequiredPermissions()) {
            showToast("建议授予通知与蓝牙权限以获得完整体验")
        }
        viewModel.refreshSystemStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        viewModel = ViewModelProvider(this)[MainViewModel::class.java]
        checkAndRequestPermissions()

        setContent {
            FishTankTheme {
                val isDark = isSystemInDarkTheme()
                val gradientColors = if (isDark) {
                    listOf(GradientDark1, GradientDark2, GradientDark3)
                } else {
                    listOf(GradientLight1, GradientLight2, GradientLight3)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(gradientColors))
                ) {
                    MainScreen(
                        viewModel = viewModel,
                        onShowToast = ::showToast,
                        onOpenNotificationSettings = ::openAppNotificationSettings
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemStatus()
    }

    private fun requiredPermissions(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    private fun hasAllRequiredPermissions(): Boolean {
        return requiredPermissions().all { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun checkAndRequestPermissions() {
        val missing = requiredPermissions().filter { permission ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    private fun openAppNotificationSettings() {
        if (Build.VERSION.SDK_INT >= 36) {
            val promotionIntent = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
            if (runCatching { startActivity(promotionIntent) }.isSuccess) {
                return
            }
        }
        val fallbackIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        runCatching { startActivity(fallbackIntent) }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun MainScreen(
    viewModel: MainViewModel,
    onShowToast: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    var currentTab by rememberSaveable { mutableIntStateOf(0) }

    val earbudState by viewModel.earbudState.collectAsStateWithLifecycle()
    val savedNote by viewModel.noteContent.collectAsStateWithLifecycle()
    val canPostPromoted by viewModel.canPostPromotedNotifications.collectAsStateWithLifecycle()
    val promotedHintDismissed by viewModel.promotedHintDismissed.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = currentTab,
            animationSpec = tween(300),
            label = "TabSwitch",
            modifier = Modifier.fillMaxSize()
        ) { tabIndex ->
            if (tabIndex == 0) {
                MonitorScreen(
                    earbudState = earbudState,
                    showPromotedHint = !canPostPromoted && !promotedHintDismissed,
                    onForceRefresh = { onShowToast(viewModel.forceRefreshBattery()) },
                    onStartService = { onShowToast(viewModel.startMonitorService()) },
                    onStopService = { onShowToast(viewModel.stopMonitorService()) },
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onDismissPromotedHint = viewModel::dismissPromotedHint
                )
            } else {
                NoteScreen(
                    savedNote = savedNote,
                    onSendNote = { content -> onShowToast(viewModel.sendNote(content)) },
                    onClearNote = { onShowToast(viewModel.clearNote()) }
                )
            }
        }

        FloatingBottomBar(
            currentTab = currentTab,
            onTabSelected = { currentTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        )
    }
}
