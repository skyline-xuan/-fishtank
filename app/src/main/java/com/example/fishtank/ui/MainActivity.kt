package com.example.fishtank.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fishtank.data.ThemeMode
import com.example.fishtank.ui.components.AquaAmbientBackdrop
import com.example.fishtank.ui.components.LiquidGlassBottomBar
import com.example.fishtank.ui.components.PageSlideEasing
import com.example.fishtank.ui.components.pageSlideDurationMs
import com.example.fishtank.ui.screens.MonitorScreen
import com.example.fishtank.ui.screens.NoteScreen
import com.example.fishtank.ui.screens.SettingsScreen
import com.example.fishtank.ui.theme.FishTankTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import kotlin.math.abs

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
            val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
            val darkTheme = when (appSettings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            FishTankTheme(darkTheme = darkTheme) {
                MainScreen(
                    viewModel = viewModel,
                    onShowToast = ::showToast,
                    onOpenPromotedNotificationSettings = ::openPromotedNotificationSettings,
                    onOpenNotificationSettings = ::openAppNotificationSettings,
                    onOpenAppDetailsSettings = ::openAppDetailsSettings
                )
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

    private fun openPromotedNotificationSettings() {
        if (Build.VERSION.SDK_INT >= 36) {
            val promotionIntent = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
            if (runCatching { startActivity(promotionIntent) }.isSuccess) {
                return
            }
        }
        openAppNotificationSettings()
    }

    private fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        runCatching { startActivity(intent) }
    }

    private fun openAppDetailsSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        runCatching { startActivity(intent) }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun MainScreen(
    viewModel: MainViewModel,
    onShowToast: (String) -> Unit,
    onOpenPromotedNotificationSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit
) {
    var currentTab by rememberSaveable { mutableIntStateOf(0) }
    val pagerState = rememberPagerState(initialPage = currentTab, pageCount = { 3 })
    val pagerScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val earbudState by viewModel.earbudState.collectAsStateWithLifecycle()
    val savedNote by viewModel.noteContent.collectAsStateWithLifecycle()
    val permissionSummary by viewModel.permissionSummary.collectAsStateWithLifecycle()
    val promotedHintDismissed by viewModel.promotedHintDismissed.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    val ambientBackdrop = rememberLayerBackdrop()
    val contentBackdrop = rememberLayerBackdrop()

    fun selectTab(index: Int) {
        if (index != 1) {
            focusManager.clearFocus()
        }
        val distance = abs(index - currentTab).coerceAtLeast(1)
        currentTab = index
        pagerScope.launch {
            pagerState.animateScrollToPage(
                page = index,
                animationSpec = tween(
                    durationMillis = pageSlideDurationMs(distance),
                    easing = PageSlideEasing
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
        ) {
            AquaAmbientBackdrop(
                animateOrbs = appSettings.ambientMotionEnabled,
                pauseAnimation = pagerState.isScrollInProgress,
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(ambientBackdrop)
            )

            // Pure hardware translation slide with zero extra offscreen saveLayers
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 2,
                userScrollEnabled = false,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> MonitorScreen(
                        backdrop = ambientBackdrop,
                        earbudState = earbudState,
                        showPromotedHint = !permissionSummary.promotedNotificationsAllowed && !promotedHintDismissed,
                        onForceRefresh = { onShowToast(viewModel.forceRefreshBattery()) },
                        onStartService = { onShowToast(viewModel.startMonitorService()) },
                        onStopService = { onShowToast(viewModel.stopMonitorService()) },
                        onOpenNotificationSettings = onOpenPromotedNotificationSettings,
                        onDismissPromotedHint = viewModel::dismissPromotedHint
                    )

                    1 -> NoteScreen(
                        backdrop = ambientBackdrop,
                        savedNote = savedNote,
                        onSendNote = { content -> onShowToast(viewModel.sendNote(content)) },
                        onClearNote = { onShowToast(viewModel.clearNote()) }
                    )

                    else -> SettingsScreen(
                        backdrop = ambientBackdrop,
                        settings = appSettings,
                        permissions = permissionSummary,
                        onThemeModeChange = viewModel::setThemeMode,
                        onAmbientMotionChange = viewModel::setAmbientMotionEnabled,
                        onBatteryCapsuleColorChange = { colorInt ->
                            viewModel.setBatteryCapsuleColor(colorInt)
                            onShowToast("电量胶囊颜色已更新")
                        },
                        onNoteCapsuleColorChange = { colorInt ->
                            viewModel.setNoteCapsuleColor(colorInt)
                            onShowToast("便签胶囊颜色已更新")
                        },
                        onDisconnectDelayChange = viewModel::setDisconnectDelaySeconds,
                        onRefreshWidgets = { onShowToast(viewModel.refreshWidgets()) },
                        onOpenPromotedNotificationSettings = onOpenPromotedNotificationSettings,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onOpenAppDetailsSettings = onOpenAppDetailsSettings
                    )
                }
            }
        }

        LiquidGlassBottomBar(
            backdrop = contentBackdrop,
            currentTab = currentTab,
            onTabSelected = ::selectTab,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        )
    }
}
