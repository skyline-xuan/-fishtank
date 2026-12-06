package com.example.fishtank.service

import android.annotation.SuppressLint
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothLeAudio
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.fishtank.bluetooth.BluetoothUtils
import com.example.fishtank.data.FishTankRepository
import com.example.fishtank.notification.LiveCapsuleNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BatteryMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val serviceStartTime = System.currentTimeMillis()

    private var bluetoothHeadset: BluetoothHeadset? = null
    private var activeDevice: BluetoothDevice? = null
    private var baseReceiverRegistered = false
    private var atReceiverRegistered = false
    private var disconnectPending = false

    private val disconnectRunnable = Runnable {
        disconnectPending = false
        if (!BluetoothUtils.isAudioBluetoothConnected(this)) {
            Log.i(TAG, "蓝牙音频已断开，自动清理实况通知")
            performFullShutdown()
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        @SuppressLint("MissingPermission")
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            if (profile != BluetoothProfile.HEADSET) return
            val headset = proxy as? BluetoothHeadset ?: return
            bluetoothHeadset = headset
            Log.d(TAG, "HFP 代理已连接")

            val target = resolveActiveDevice(headset)
            if (target != null) {
                activeDevice = target
                refreshFromDevice(target, triggerAtQuery = true)
            } else if (!BluetoothUtils.isAudioBluetoothConnected(this@BatteryMonitorService)) {
                scheduleDisconnectCheck(resetIfPending = false)
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HEADSET) {
                bluetoothHeadset = null
            }
        }
    }

    private val baseReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return

            if (action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                val adapterState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                if (adapterState == BluetoothAdapter.STATE_TURNING_OFF || adapterState == BluetoothAdapter.STATE_OFF) {
                    Log.i(TAG, "蓝牙已关闭，立即清理实况通知")
                    cancelPendingDisconnect()
                    performFullShutdown()
                }
                return
            }

            if (action == BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED) {
                val connState = intent.getIntExtra(
                    BluetoothAdapter.EXTRA_CONNECTION_STATE,
                    BluetoothAdapter.STATE_DISCONNECTED
                )
                if (connState == BluetoothAdapter.STATE_DISCONNECTED) {
                    scheduleDisconnectCheck(resetIfPending = true)
                }
                return
            }

            if (action == BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED ||
                action == BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    action == BluetoothLeAudio.ACTION_LE_AUDIO_CONNECTION_STATE_CHANGED)
            ) {
                val profileState = intent.getIntExtra(
                    BluetoothProfile.EXTRA_STATE,
                    BluetoothProfile.STATE_DISCONNECTED
                )
                val device = BluetoothUtils.getParcelableDevice(intent)
                when (profileState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        cancelPendingDisconnect()
                        if (device != null) {
                            activeDevice = device
                            val isHeadsetProfile = action == BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED
                            refreshFromDevice(device, triggerAtQuery = isHeadsetProfile)
                        }
                    }

                    BluetoothProfile.STATE_DISCONNECTED -> {
                        clearActiveDeviceIfMatches(device)
                        scheduleDisconnectCheck(resetIfPending = true)
                    }
                }
                return
            }

            val device = BluetoothUtils.getParcelableDevice(intent) ?: return

            when (action) {
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    // Do not filter disconnect events by bluetoothClass; dual-mode / BLE earbuds
                    // (e.g. Galaxy Buds switching devices) may report uncategorized class on disconnect.
                    clearActiveDeviceIfMatches(device)
                    scheduleDisconnectCheck(resetIfPending = true)
                }

                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    if (!BluetoothUtils.isAudioDevice(this@BatteryMonitorService, device)) return
                    cancelPendingDisconnect()
                    activeDevice = device
                    refreshFromDevice(device, triggerAtQuery = false)
                    handler.postDelayed({ sendIPhoneHack(device) }, 1500L)
                }

                BluetoothUtils.ACTION_BATTERY_LEVEL_CHANGED -> {
                    val level = intent.getIntExtra(BluetoothUtils.EXTRA_BATTERY_LEVEL, -1)
                    if (level in 0..100) {
                        if (!BluetoothUtils.isAudioDevice(this@BatteryMonitorService, device)) return
                        cancelPendingDisconnect()
                        activeDevice = device
                        val name = BluetoothUtils.getDeviceDisplayName(this@BatteryMonitorService, device)
                        updateBatteryInfo(name, level)
                    } else if (level < 0 && !BluetoothUtils.isAudioBluetoothConnected(this@BatteryMonitorService)) {
                        clearActiveDeviceIfMatches(device)
                        scheduleDisconnectCheck(resetIfPending = true)
                    }
                }
            }
        }
    }

    private val atCommandReceiver = object : BroadcastReceiver() {
        @Suppress("DEPRECATION")
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT) return
            val cmd = intent.getStringExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_CMD)
            if (cmd != BluetoothUtils.CMD_IPHONE_ACCEV) return

            val args = intent.extras?.get(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_ARGS) as? Array<*>
            val device = BluetoothUtils.getParcelableDevice(intent) ?: activeDevice ?: return
            val realLevel = BluetoothUtils.parseIphoneAccevBattery(args) ?: return

            Log.i(TAG, "收到 AT 电量: $realLevel%")
            cancelPendingDisconnect()
            activeDevice = device
            val name = BluetoothUtils.getDeviceDisplayName(this@BatteryMonitorService, device)
            updateBatteryInfo(name, realLevel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        FishTankRepository.ensureInitialized(this)

        val placeholder = LiveCapsuleNotifications.buildBatteryPlaceholder(this, serviceStartTime)
        if (!startForegroundSafe(placeholder)) {
            performFullShutdown()
            return
        }

        if (!BluetoothUtils.hasBluetoothConnectPermission(this) || !BluetoothUtils.isAudioBluetoothConnected(this)) {
            performFullShutdown()
            return
        }

        registerBluetoothReceivers()
        startConnectionWatchdog()

        val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        adapter?.getProfileProxy(this, profileListener, BluetoothProfile.HEADSET)

        refreshNotificationFromRepository()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALL, ACTION_CLEAR_BATTERY -> {
                cancelPendingDisconnect()
                performFullShutdown()
                return START_NOT_STICKY
            }
        }

        if (!BluetoothUtils.hasBluetoothConnectPermission(this) || !BluetoothUtils.isAudioBluetoothConnected(this)) {
            cancelPendingDisconnect()
            performFullShutdown()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_UPDATE_BATTERY -> {
                cancelPendingDisconnect()
                val name = intent.getStringExtra(EXTRA_DEVICE_NAME)
                val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                FishTankRepository.updateEarbudState(
                    context = this,
                    deviceName = name,
                    batteryLevel = level.takeIf { it in 0..100 },
                    isConnected = true
                )
                refreshNotificationFromRepository()
            }

            ACTION_FORCE_REFRESH -> {
                val target = resolveActiveDevice(bluetoothHeadset)
                if (target != null) {
                    activeDevice = target
                    refreshFromDevice(target, triggerAtQuery = true)
                } else {
                    refreshNotificationFromRepository()
                }
            }

            else -> {
                val target = resolveActiveDevice(bluetoothHeadset)
                if (target != null) {
                    activeDevice = target
                    refreshFromDevice(target, triggerAtQuery = false)
                } else {
                    refreshNotificationFromRepository()
                }
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        disconnectPending = false
        handler.removeCallbacksAndMessages(null)
        serviceScope.cancel()

        try {
            val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            bluetoothHeadset?.let { adapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
            bluetoothHeadset = null
        } catch (e: Exception) {
            Log.w(TAG, "Failed to close HFP proxy", e)
        }

        if (baseReceiverRegistered) {
            runCatching { unregisterReceiver(baseReceiver) }
            baseReceiverRegistered = false
        }
        if (atReceiverRegistered) {
            runCatching { unregisterReceiver(atCommandReceiver) }
            atReceiverRegistered = false
        }

        super.onDestroy()
    }

    private fun registerBluetoothReceivers() {
        val baseFilter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                addAction(BluetoothLeAudio.ACTION_LE_AUDIO_CONNECTION_STATE_CHANGED)
            }
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothUtils.ACTION_BATTERY_LEVEL_CHANGED)
        }
        ContextCompat.registerReceiver(this, baseReceiver, baseFilter, ContextCompat.RECEIVER_EXPORTED)
        baseReceiverRegistered = true

        val atFilter = IntentFilter(BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT).apply {
            addCategory("${BluetoothHeadset.VENDOR_SPECIFIC_HEADSET_EVENT_COMPANY_ID_CATEGORY}.${BluetoothUtils.APPLE_COMPANY_ID}")
        }
        ContextCompat.registerReceiver(this, atCommandReceiver, atFilter, ContextCompat.RECEIVER_EXPORTED)
        atReceiverRegistered = true
    }

    /**
     * Lightweight fallback watchdog: if vendor seamless auto-switch (e.g. Samsung Galaxy Buds
     * switching to another phone/tablet) tears down audio profiles without emitting a clean
     * third-party broadcast, this guarantees the stale live notification is cleared within seconds.
     */
    private fun startConnectionWatchdog() {
        serviceScope.launch {
            while (isActive) {
                delay(CONNECTION_WATCHDOG_INTERVAL_MS)
                if (!BluetoothUtils.hasBluetoothConnectPermission(this@BatteryMonitorService) ||
                    !BluetoothUtils.isAudioBluetoothConnected(this@BatteryMonitorService)
                ) {
                    scheduleDisconnectCheck(resetIfPending = false)
                }
            }
        }
    }

    private fun scheduleDisconnectCheck(resetIfPending: Boolean) {
        if (disconnectPending && !resetIfPending) return
        handler.removeCallbacks(disconnectRunnable)
        disconnectPending = true
        val delayMs = FishTankRepository.readDisconnectDelayMillis(this)
        handler.postDelayed(disconnectRunnable, delayMs)
    }

    private fun cancelPendingDisconnect() {
        handler.removeCallbacks(disconnectRunnable)
        disconnectPending = false
    }

    private fun clearActiveDeviceIfMatches(device: BluetoothDevice?) {
        if (device == null) return
        if (activeDevice?.address == device.address) {
            activeDevice = null
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveActiveDevice(headset: BluetoothHeadset?): BluetoothDevice? {
        if (!BluetoothUtils.hasBluetoothConnectPermission(this)) return null
        if (headset != null) {
            val connected = try {
                headset.connectedDevices
            } catch (_: Exception) {
                emptyList()
            }
            if (connected.isNotEmpty()) {
                val current = activeDevice
                if (current != null && connected.any { it.address == current.address }) {
                    return current
                }
                return connected.firstOrNull { BluetoothUtils.isAudioDevice(this, it) } ?: connected.first()
            }
            if (!BluetoothUtils.isAudioBluetoothConnected(this)) {
                activeDevice = null
                return null
            }
        }
        return activeDevice
    }

    private fun refreshFromDevice(device: BluetoothDevice, triggerAtQuery: Boolean) {
        val name = BluetoothUtils.getDeviceDisplayName(this, device)
        val level = BluetoothUtils.getBatteryLevelViaReflection(device)
        FishTankRepository.updateEarbudState(
            context = this,
            deviceName = name,
            batteryLevel = level.takeIf { it in 0..100 },
            isConnected = true
        )
        refreshNotificationFromRepository()
        if (triggerAtQuery) {
            sendIPhoneHack(device)
        }
    }

    private fun updateBatteryInfo(name: String, level: Int) {
        FishTankRepository.updateEarbudState(
            context = this,
            deviceName = name,
            batteryLevel = level,
            isConnected = true
        )
        refreshNotificationFromRepository()
    }

    private fun refreshNotificationFromRepository() {
        val state = FishTankRepository.earbudState.value
        val notification = if (state.isConnected || state.deviceName.isNotBlank() || state.hasBatteryLevel) {
            LiveCapsuleNotifications.buildBatteryCapsule(this, state, serviceStartTime)
        } else {
            LiveCapsuleNotifications.buildBatteryPlaceholder(this, serviceStartTime)
        }
        if (!startForegroundSafe(notification)) {
            performFullShutdown()
        }
    }

    private fun startForegroundSafe(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    LiveCapsuleNotifications.BATTERY_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(LiveCapsuleNotifications.BATTERY_NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Unable to enter foreground for BatteryMonitorService", e)
            false
        }
    }

    private fun performFullShutdown() {
        disconnectPending = false
        activeDevice = null
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.cancel(LiveCapsuleNotifications.BATTERY_NOTIFICATION_ID)
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping foreground", e)
        }
        FishTankRepository.clearEarbudState(this)
        stopSelf()
    }

    @SuppressLint("MissingPermission")
    private fun sendIPhoneHack(device: BluetoothDevice) {
        if (!BluetoothUtils.hasBluetoothConnectPermission(this)) return
        serviceScope.launch {
            try {
                repeat(3) {
                    bluetoothHeadset?.sendVendorSpecificResultCode(device, "+XAPL", "iPhone,7")
                    delay(800L)
                }
            } catch (e: Exception) {
                Log.w(TAG, "sendVendorSpecificResultCode failed", e)
            }
        }
    }

    companion object {
        private const val TAG = "BatteryMonitorService"
        private const val CONNECTION_WATCHDOG_INTERVAL_MS = 8_000L

        const val ACTION_START = "com.example.fishtank.action.START_BATTERY_MONITOR"
        const val ACTION_UPDATE_BATTERY = "com.example.fishtank.action.UPDATE_BATTERY"
        const val ACTION_CLEAR_BATTERY = "com.example.fishtank.action.CLEAR_BATTERY"
        const val ACTION_FORCE_REFRESH = "com.example.fishtank.action.FORCE_REFRESH"
        const val ACTION_STOP_ALL = "com.example.fishtank.action.STOP_ALL"

        const val EXTRA_DEVICE_NAME = "EXTRA_DEVICE_NAME"
        const val EXTRA_BATTERY_LEVEL = "EXTRA_BATTERY_LEVEL"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context): Boolean {
            if (!BluetoothUtils.hasBluetoothConnectPermission(context)) return false
            val intent = Intent(context, BatteryMonitorService::class.java).apply {
                action = ACTION_START
            }
            return startForegroundSafely(context, intent)
        }

        fun sendBatteryUpdate(context: Context, deviceName: String, batteryLevel: Int): Boolean {
            if (!BluetoothUtils.hasBluetoothConnectPermission(context)) return false
            val intent = Intent(context, BatteryMonitorService::class.java).apply {
                action = ACTION_UPDATE_BATTERY
                putExtra(EXTRA_DEVICE_NAME, deviceName)
                putExtra(EXTRA_BATTERY_LEVEL, batteryLevel)
            }
            return startForegroundSafely(context, intent)
        }

        fun forceRefresh(context: Context): Boolean {
            if (!BluetoothUtils.hasBluetoothConnectPermission(context)) return false
            val intent = Intent(context, BatteryMonitorService::class.java).apply {
                action = ACTION_FORCE_REFRESH
            }
            return startForegroundSafely(context, intent)
        }

        fun refreshStyleIfRunning(context: Context) {
            if (!isRunning) return
            start(context)
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            appContext.stopService(Intent(appContext, BatteryMonitorService::class.java))
            appContext.getSystemService(NotificationManager::class.java)
                ?.cancel(LiveCapsuleNotifications.BATTERY_NOTIFICATION_ID)
            FishTankRepository.clearEarbudState(appContext)
        }

        private fun startForegroundSafely(context: Context, intent: Intent): Boolean {
            return try {
                ContextCompat.startForegroundService(context.applicationContext, intent)
                true
            } catch (e: Exception) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                    Log.w(TAG, "Foreground service start blocked from background", e)
                } else {
                    Log.w(TAG, "Failed to start BatteryMonitorService", e)
                }
                false
            }
        }
    }
}
