package com.example.fishtank.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import com.example.fishtank.bluetooth.BluetoothUtils
import com.example.fishtank.data.AppSettings
import com.example.fishtank.data.EarbudState
import com.example.fishtank.data.FishTankRepository
import com.example.fishtank.data.NoteHistoryEntry
import com.example.fishtank.data.ThemeMode
import com.example.fishtank.notification.LiveCapsuleNotifications
import com.example.fishtank.service.BatteryMonitorService
import com.example.fishtank.service.NoteService
import com.example.fishtank.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class PermissionSummary(
    val notificationGranted: Boolean = true,
    val bluetoothGranted: Boolean = true,
    val promotedNotificationsAllowed: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext

    val earbudState: StateFlow<EarbudState> = FishTankRepository.earbudState
    val noteContent: StateFlow<String> = FishTankRepository.noteContent
    val noteHistory: StateFlow<List<NoteHistoryEntry>> = FishTankRepository.noteHistory
    val promotedHintDismissed: StateFlow<Boolean> = FishTankRepository.promotedHintDismissed
    val appSettings: StateFlow<AppSettings> = FishTankRepository.appSettings
    val themeMode: StateFlow<ThemeMode> = FishTankRepository.themeMode
    val ambientMotionEnabled: StateFlow<Boolean> = FishTankRepository.ambientMotionEnabled

    private val _permissionSummary = MutableStateFlow(PermissionSummary())
    val permissionSummary: StateFlow<PermissionSummary> = _permissionSummary.asStateFlow()

    init {
        FishTankRepository.ensureInitialized(appContext)
        refreshSystemStatus()
    }

    fun refreshSystemStatus() {
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val btGranted = BluetoothUtils.hasBluetoothConnectPermission(appContext)
        val promotedAllowed = LiveCapsuleNotifications.canPostPromotedNotifications(appContext)

        _permissionSummary.value = PermissionSummary(
            notificationGranted = notifGranted,
            bluetoothGranted = btGranted,
            promotedNotificationsAllowed = promotedAllowed
        )

        if (btGranted) {
            if (!BluetoothUtils.isAudioBluetoothConnected(appContext)) {
                if (BatteryMonitorService.isRunning) {
                    BatteryMonitorService.stop(appContext, userInitiated = false)
                } else if (FishTankRepository.earbudState.value.isConnected) {
                    FishTankRepository.clearEarbudState(appContext)
                }
            } else if (!BatteryMonitorService.isRunning &&
                !FishTankRepository.isUserManuallyStopped(appContext)
            ) {
                // Auto-heal: earbuds are actively connected and user did not manually stop monitoring
                BatteryMonitorService.start(appContext)
            }
        }
    }

    fun startMonitorService(): String {
        if (!BluetoothUtils.hasBluetoothConnectPermission(appContext)) {
            return "请先授予蓝牙(附近设备)权限"
        }
        if (!BluetoothUtils.isAudioBluetoothConnected(appContext)) {
            FishTankRepository.clearEarbudState(appContext)
            return "未检测到已连接的蓝牙音频设备"
        }
        return if (BatteryMonitorService.start(appContext)) {
            "监控服务已启动"
        } else {
            "启动服务失败，请检查权限设置"
        }
    }

    fun stopMonitorService(): String {
        BatteryMonitorService.stop(appContext, userInitiated = true)
        return "监控服务已关闭"
    }

    fun forceRefreshBattery(): String {
        if (!BluetoothUtils.hasBluetoothConnectPermission(appContext)) {
            return "请先授予蓝牙(附近设备)权限"
        }
        if (!BluetoothUtils.isAudioBluetoothConnected(appContext)) {
            FishTankRepository.clearEarbudState(appContext)
            return "当前未连接蓝牙耳机"
        }
        return if (BatteryMonitorService.forceRefresh(appContext)) {
            "正在强制获取电量..."
        } else {
            "刷新失败，请检查服务权限"
        }
    }

    fun sendNote(rawContent: String): String {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) {
            NoteService.clearNote(appContext)
            return "内容为空，已清除便签通知"
        }
        return if (NoteService.showNote(appContext, trimmed)) {
            "便签已发送到通知栏"
        } else {
            "发送失败，请检查通知权限"
        }
    }

    fun clearNote(): String {
        NoteService.clearNote(appContext)
        return "便签已清除"
    }

    fun deleteNoteHistoryEntry(entry: NoteHistoryEntry) {
        FishTankRepository.deleteNoteHistoryEntry(appContext, entry)
    }

    fun clearNoteHistory(): String {
        FishTankRepository.clearNoteHistory(appContext)
        return "历史记录已清空"
    }

    fun dismissPromotedHint() {
        FishTankRepository.dismissPromotedHint(appContext)
    }

    fun setThemeMode(mode: ThemeMode) {
        FishTankRepository.setThemeMode(appContext, mode)
    }

    fun setAmbientMotionEnabled(enabled: Boolean) {
        FishTankRepository.setAmbientMotionEnabled(appContext, enabled)
    }

    fun setDisconnectDelaySeconds(seconds: Int) {
        FishTankRepository.setDisconnectDelaySeconds(appContext, seconds)
    }

    fun setBatteryCapsuleColor(colorInt: Int) {
        FishTankRepository.setBatteryCapsuleColor(appContext, colorInt)
        BatteryMonitorService.refreshStyleIfRunning(appContext)
    }

    fun setNoteCapsuleColor(colorInt: Int) {
        FishTankRepository.setNoteCapsuleColor(appContext, colorInt)
        NoteService.refreshStyleIfRunning(appContext)
    }

    fun refreshWidgets(): String {
        WidgetUpdater.requestUpdate(appContext, immediate = true)
        return "已触发桌面小组件刷新"
    }
}
