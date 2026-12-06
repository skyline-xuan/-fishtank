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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.example.fishtank.ui.components.AdaptiveLayoutSpec
import com.example.fishtank.ui.components.AquaAmbientBackdrop
import com.example.fishtank.ui.components.LiquidGlassBottomBar
import com.example.fishtank.ui.components.LiquidGlassSideRail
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
    private var requestedTabState by mutableStateOf<Pair<Int, Long>?>(null)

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
        handleTabIntent(intent)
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
                    requestedTab = requestedTabState,
                    onShowToast = ::showToast,
                    onOpenPromotedNotificationSettings = ::openPromotedNotificationSettings,
                    onOpenNotificationSettings = ::openAppNotificationSettings,
                    onOpenAppDetailsSettings = ::openAppDetailsSettings
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTabIntent(intent)
    }

    private fun handleTabIntent(intent: Intent?) {
        val targetTab = when (intent?.action) {
            ACTION_OPEN_MONITOR -> 0
            ACTION_OPEN_NOTE -> 1
            else -> intent?.getIntExtra(EXTRA_INITIAL_TAB, -1) ?: -1
        }
        if (targetTab in 0..2) {
            requestedTabState = targetTab to System.nanoTime()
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

    companion object {
        const val EXTRA_INITIAL_TAB = "com.example.fishtank.EXTRA_INITIAL_TAB"
        const val ACTION_OPEN_MONITOR = "com.example.fishtank.action.OPEN_MONITOR"
        const val ACTION_OPEN_NOTE = "com.example.fishtank.action.OPEN_NOTE"
    }
}

@Composable
private fun MainScreen(
    viewModel: MainViewModel,
    requestedTab: Pair<Int, Long>?,
    onShowToast: (String) -> Unit,
    onOpenPromotedNotificationSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit
) {
    var currentTab by rememberSaveable { mutableIntStateOf(requestedTab?.first ?: 0) }
    val pagerState = rememberPagerState(initialPage = currentTab, pageCount = { 3 })
    val pagerScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    LaunchedEffect(requestedTab) {
        val target = requestedTab?.first ?: return@LaunchedEffect
        if (target in 0..2 && target != currentTab) {
            if (target != 1) {
                focusManager.clearFocus()
            }
            currentTab = target
            pagerState.scrollToPage(target)
        }
    }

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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val layoutSpec = AdaptiveLayoutSpec.fromDimensions(
            widthDp = maxWidth.value.toInt(),
            heightDp = maxHeight.value.toInt()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
        ) {
            AmbientBackdropHost(
                viewModel = viewModel,
                pauseAnimation = { pagerState.isScrollInProgress },
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(ambientBackdrop)
            )

            val pageContent: @Composable (Int) -> Unit = { page ->
                when (page) {
                    0 -> {
                        val earbudState by viewModel.earbudState.collectAsStateWithLifecycle()
                        val permissionSummary by viewModel.permissionSummary.collectAsStateWithLifecycle()
                        val promotedHintDismissed by viewModel.promotedHintDismissed.collectAsStateWithLifecycle()
                        MonitorScreen(
                            backdrop = ambientBackdrop,
                            layoutSpec = layoutSpec,
                            earbudState = earbudState,
                            showPromotedHint = !permissionSummary.promotedNotificationsAllowed && !promotedHintDismissed,
                            onForceRefresh = { onShowToast(viewModel.forceRefreshBattery()) },
                            onStartService = { onShowToast(viewModel.startMonitorService()) },
                            onStopService = { onShowToast(viewModel.stopMonitorService()) },
                            onOpenNotificationSettings = onOpenPromotedNotificationSettings,
                            onDismissPromotedHint = viewModel::dismissPromotedHint
                        )
                    }

                    1 -> {
                        val savedNote by viewModel.noteContent.collectAsStateWithLifecycle()
                        val noteHistory by viewModel.noteHistory.collectAsStateWithLifecycle()
                        NoteScreen(
                            backdrop = ambientBackdrop,
                            layoutSpec = layoutSpec,
                            savedNote = savedNote,
                            noteHistory = noteHistory,
                            onSendNote = { content -> onShowToast(viewModel.sendNote(content)) },
                            onClearNote = { onShowToast(viewModel.clearNote()) },
                            onDeleteHistoryEntry = viewModel::deleteNoteHistoryEntry,
                            onClearHistory = { onShowToast(viewModel.clearNoteHistory()) }
                        )
                    }

                    else -> {
                        val settings by viewModel.appSettings.collectAsStateWithLifecycle()
                        val permissionSummary by viewModel.permissionSummary.collectAsStateWithLifecycle()
                        SettingsScreen(
                            layoutSpec = layoutSpec,
                            settings = settings,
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

            // On tablets/landscape, VerticalPager glides up/down in sync with the vertical side rail;
            // on phones, HorizontalPager glides left/right in sync with the bottom dock.
            if (layoutSpec.useSideRail) {
                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 2,
                    userScrollEnabled = false,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    pageContent(page)
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 2,
                    userScrollEnabled = false,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    pageContent(page)
                }
            }
        }

        if (layoutSpec.useSideRail) {
            LiquidGlassSideRail(
                backdrop = contentBackdrop,
                currentTab = currentTab,
                onTabSelected = ::selectTab,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .displayCutoutPadding()
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 20.dp)
            )
        } else {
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
}

@Composable
private fun AmbientBackdropHost(
    viewModel: MainViewModel,
    pauseAnimation: () -> Boolean,
    modifier: Modifier = Modifier
) {
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    AquaAmbientBackdrop(
        animateOrbs = appSettings.ambientMotionEnabled,
        pauseAnimation = pauseAnimation,
        modifier = modifier
    )
}
