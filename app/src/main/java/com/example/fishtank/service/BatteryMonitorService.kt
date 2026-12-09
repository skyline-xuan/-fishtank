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
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.fishtank.bluetooth.BluetoothUtils
import com.example.fishtank.data.EarbudState
import com.example.fishtank.data.FishTankRepository
import com.example.fishtank.notification.LiveCapsuleNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BatteryMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var bluetoothHeadset: BluetoothHeadset? = null
    private var bluetoothA2dp: BluetoothA2dp? = null
    private var activeDevice: BluetoothDevice? = null
    private var baseReceiverRegistered = false
    private var atReceiverRegistered = false
    private var disconnectPending = false
    private var connectGraceUntilElapsedMs = 0L

    private var atQueryJob: Job? = null
    private var batteryRetryJob: Job? = null

    private val disconnectRunnable: Runnable = object : Runnable {
        override fun run() {
            disconnectPending = false
            val stillInGrace = SystemClock.elapsedRealtime() < connectGraceUntilElapsedMs
            val connectedNow = if (stillInGrace) {
                BluetoothUtils.isAudioBluetoothConnectedOrConnecting(this@BatteryMonitorService)
            } else {
                BluetoothUtils.isAudioBluetoothConnected(this@BatteryMonitorService)
            }
            if (!connectedNow) {
                Log.i(TAG, "蓝牙音频已断开，自动清理实况通知")
                performFullShutdown()
            } else if (stillInGrace && !BluetoothUtils.isAudioBluetoothConnected(this@BatteryMonitorService)) {
                // Re-verify right after the connect grace window finishes
                val remainingMs = (connectGraceUntilElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(1000L)
                disconnectPending = true
                handler.postDelayed(this, remainingMs)
            }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        @SuppressLint("MissingPermission")
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            when (profile) {
                BluetoothProfile.HEADSET -> {
                    val headset = proxy as? BluetoothHeadset ?: return
                    bluetoothHeadset = headset
                    Log.d(TAG, "HFP 代理已连接")
                    val target = resolveActiveDevice()
                    if (target != null) {
                        cancelPendingDisconnect()
                        activeDevice = target
                        refreshFromDevice(target, triggerAtQuery = true, scheduleRetries = true)
                    } else if (!isConnectedConsideringGrace()) {
                        scheduleDisconnectCheck(resetIfPending = false)
                    }
                }

                BluetoothProfile.A2DP -> {
                    val a2dp = proxy as? BluetoothA2dp ?: return
                    bluetoothA2dp = a2dp
                    Log.d(TAG, "A2DP 代理已连接")
                    val target = resolveActiveDevice()
                    if (target != null) {
                        cancelPendingDisconnect()
                        activeDevice = target
                        val state = FishTankRepository.earbudState.value
                        if (!state.hasBatteryLevel || state.deviceName.isBlank()) {
                            refreshFromDevice(target, triggerAtQuery = false, scheduleRetries = true)
                        }
                    }
                }
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.HEADSET -> bluetoothHeadset = null
                BluetoothProfile.A2DP -> bluetoothA2dp = null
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
                    connectGraceUntilElapsedMs = 0L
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
                    BluetoothProfile.STATE_CONNECTING -> {
                        extendConnectGrace()
                        cancelPendingDisconnect()
                    }

                    BluetoothProfile.STATE_CONNECTED -> {
                        connectGraceUntilElapsedMs = 0L
                        cancelPendingDisconnect()
                        if (device != null) {
                            activeDevice = device
                            val isHeadsetProfile = action == BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED
                            refreshFromDevice(device, triggerAtQuery = isHeadsetProfile, scheduleRetries = true)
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
                    clearActiveDeviceIfMatches(device)
                    scheduleDisconnectCheck(resetIfPending = true)
                }

                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    if (!BluetoothUtils.isLikelyAudioOrUnknownDevice(this@BatteryMonitorService, device)) return
                    extendConnectGrace()
                    cancelPendingDisconnect()
                    activeDevice = device
                    refreshFromDevice(device, triggerAtQuery = true, scheduleRetries = true)
                }

                BluetoothUtils.ACTION_BATTERY_LEVEL_CHANGED -> {
                    val level = intent.getIntExtra(BluetoothUtils.EXTRA_BATTERY_LEVEL, -1)
                    if (level in 0..100) {
                        if (!BluetoothUtils.isLikelyAudioOrUnknownDevice(this@BatteryMonitorService, device)) return
                        if (!BluetoothUtils.isAudioBluetoothConnectedOrConnecting(this@BatteryMonitorService) &&
                            activeDevice?.address != device.address
                        ) {
                            return
                        }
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

        val currentState = FishTankRepository.earbudState.value
        val startTime = ensureActiveStartTime()
        val initialNotification = if (currentState.isConnected || currentState.deviceName.isNotBlank() || currentState.hasBatteryLevel) {
            LiveCapsuleNotifications.buildBatteryCapsule(this, currentState, startTime)
        } else {
            LiveCapsuleNotifications.buildBatteryPlaceholder(this, startTime)
        }
        if (!startForegroundSafe(initialNotification)) {
            performFullShutdown()
            return
        }

        if (!BluetoothUtils.hasBluetoothConnectPermission(this)) {
            performFullShutdown()
            return
        }

        // Allow a short handshake grace window because ACTION_ACL_CONNECTED often arrives
        // 200ms..2500ms before A2DP/HFP/LE Audio reports STATE_CONNECTED.
        if (!BluetoothUtils.isAudioBluetoothConnected(this)) {
            extendConnectGrace()
        }

        registerBluetoothReceivers()
        startConnectionWatchdog()

        val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        adapter?.getProfileProxy(this, profileListener, BluetoothProfile.HEADSET)
        adapter?.getProfileProxy(this, profileListener, BluetoothProfile.A2DP)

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

        if (!BluetoothUtils.hasBluetoothConnectPermission(this)) {
            cancelPendingDisconnect()
            performFullShutdown()
            return START_NOT_STICKY
        }

        val allowGrace = intent?.getBooleanExtra(EXTRA_CONNECT_GRACE, false) == true
        if (allowGrace) {
            extendConnectGrace()
        }

        if (!isConnectedConsideringGrace()) {
            cancelPendingDisconnect()
            performFullShutdown()
            return START_NOT_STICKY
        }

        FishTankRepository.setUserManuallyStopped(this, false)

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

                // If battery isn't available yet (e.g. right at ACL_CONNECTED), probe progressively
                if (level !in 0..100) {
                    val target = resolveActiveDevice()
                    if (target != null) {
                        activeDevice = target
                        scheduleBatteryRetries(target)
                        sendIPhoneHack(target)
                    }
                }
                if (allowGrace && !BluetoothUtils.isAudioBluetoothConnected(this)) {
                    scheduleDisconnectCheck(resetIfPending = false)
                }
            }

            ACTION_FORCE_REFRESH -> {
                val target = resolveActiveDevice()
                if (target != null) {
                    activeDevice = target
                    refreshFromDevice(target, triggerAtQuery = true, scheduleRetries = true)
                } else {
                    refreshNotificationFromRepository()
                }
            }

            else -> {
                val target = resolveActiveDevice()
                if (target != null) {
                    activeDevice = target
                    refreshFromDevice(target, triggerAtQuery = false, scheduleRetries = true)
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
        connectGraceUntilElapsedMs = 0L
        atQueryJob?.cancel()
        batteryRetryJob?.cancel()
        handler.removeCallbacksAndMessages(null)
        serviceScope.cancel()

        try {
            val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            bluetoothHeadset?.let { adapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
            bluetoothHeadset = null
            bluetoothA2dp?.let { adapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
            bluetoothA2dp = null
        } catch (e: Exception) {
            Log.w(TAG, "Failed to close Bluetooth profile proxies", e)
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

    private fun startConnectionWatchdog() {
        serviceScope.launch {
            while (isActive) {
                delay(CONNECTION_WATCHDOG_INTERVAL_MS)
                if (!BluetoothUtils.hasBluetoothConnectPermission(this@BatteryMonitorService)) {
                    performFullShutdown()
                    return@launch
                }
                if (!isConnectedConsideringGrace()) {
                    scheduleDisconnectCheck(resetIfPending = false)
                } else if (!FishTankRepository.earbudState.value.hasBatteryLevel) {
                    // Gently retry battery read if still waiting for percentage
                    resolveActiveDevice()?.let { dev ->
                        val level = BluetoothUtils.getBatteryLevelViaReflection(dev)
                        if (level in 0..100) {
                            val name = BluetoothUtils.getDeviceDisplayName(this@BatteryMonitorService, dev)
                            updateBatteryInfo(name, level)
                        }
                    }
                }
            }
        }
    }

    private fun extendConnectGrace() {
        connectGraceUntilElapsedMs = maxOf(
            connectGraceUntilElapsedMs,
            SystemClock.elapsedRealtime() + CONNECT_HANDSHAKE_GRACE_MS
        )
    }

    private fun isConnectedConsideringGrace(): Boolean {
        if (BluetoothUtils.isAudioBluetoothConnected(this)) return true
        if (SystemClock.elapsedRealtime() < connectGraceUntilElapsedMs) {
            return true
        }
        return BluetoothUtils.isAudioBluetoothConnectedOrConnecting(this)
    }

    private fun scheduleDisconnectCheck(resetIfPending: Boolean) {
        if (disconnectPending && !resetIfPending) return
        handler.removeCallbacks(disconnectRunnable)
        disconnectPending = true
        val debounceMs = FishTankRepository.readDisconnectDelayMillis(this)
        val remainingGraceMs = (connectGraceUntilElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        handler.postDelayed(disconnectRunnable, maxOf(debounceMs, remainingGraceMs))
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
    private fun resolveActiveDevice(): BluetoothDevice? {
        if (!BluetoothUtils.hasBluetoothConnectPermission(this)) return null
        val hfpDevices = try {
            bluetoothHeadset?.connectedDevices.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val a2dpDevices = try {
            bluetoothA2dp?.connectedDevices.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val combined = buildList {
            addAll(hfpDevices)
            a2dpDevices.forEach { dev ->
                if (none { it.address == dev.address }) add(dev)
            }
        }
        if (combined.isNotEmpty()) {
            val current = activeDevice
            if (current != null && combined.any { it.address == current.address }) {
                return current
            }
            return combined.firstOrNull { BluetoothUtils.isAudioDevice(this, it) } ?: combined.first()
        }
        if (!isConnectedConsideringGrace()) {
            activeDevice = null
            return null
        }
        return activeDevice
    }

    private fun refreshFromDevice(
        device: BluetoothDevice,
        triggerAtQuery: Boolean,
        scheduleRetries: Boolean
    ) {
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
        if (scheduleRetries && level !in 0..100) {
            scheduleBatteryRetries(device)
        }
    }

    private fun scheduleBatteryRetries(device: BluetoothDevice) {
        batteryRetryJob?.cancel()
        batteryRetryJob = serviceScope.launch {
            for (waitMs in BATTERY_RETRY_DELAYS_MS) {
                delay(waitMs)
                if (FishTankRepository.earbudState.value.hasBatteryLevel) return@launch
                if (!isConnectedConsideringGrace()) return@launch
                val level = BluetoothUtils.getBatteryLevelViaReflection(device)
                if (level in 0..100) {
                    val name = BluetoothUtils.getDeviceDisplayName(this@BatteryMonitorService, device)
                    updateBatteryInfo(name, level)
                    return@launch
                }
            }
        }
    }

    private fun updateBatteryInfo(name: String, level: Int) {
        batteryRetryJob?.cancel()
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
        val startTime = ensureActiveStartTime()
        val notification = if (state.isConnected || state.deviceName.isNotBlank() || state.hasBatteryLevel) {
            LiveCapsuleNotifications.buildBatteryCapsule(this, state, startTime)
        } else {
            LiveCapsuleNotifications.buildBatteryPlaceholder(this, startTime)
        }
        if (!startForegroundSafe(notification)) {
            performFullShutdown()
            return
        }
        runCatching {
            getSystemService(NotificationManager::class.java)
                ?.notify(LiveCapsuleNotifications.BATTERY_NOTIFICATION_ID, notification)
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
        connectGraceUntilElapsedMs = 0L
        activeStartTime = 0L
        activeDevice = null
        atQueryJob?.cancel()
        batteryRetryJob?.cancel()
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
        atQueryJob?.cancel()
        atQueryJob = serviceScope.launch {
            try {
                repeat(3) {
                    if (FishTankRepository.earbudState.value.hasBatteryLevel && it > 0) return@launch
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
        private const val CONNECT_HANDSHAKE_GRACE_MS = 7_500L
        private val BATTERY_RETRY_DELAYS_MS = longArrayOf(1200L, 2300L, 3500L)

        const val ACTION_START = "com.example.fishtank.action.START_BATTERY_MONITOR"
        const val ACTION_UPDATE_BATTERY = "com.example.fishtank.action.UPDATE_BATTERY"
        const val ACTION_CLEAR_BATTERY = "com.example.fishtank.action.CLEAR_BATTERY"
        const val ACTION_FORCE_REFRESH = "com.example.fishtank.action.FORCE_REFRESH"
        const val ACTION_STOP_ALL = "com.example.fishtank.action.STOP_ALL"

        const val EXTRA_DEVICE_NAME = "EXTRA_DEVICE_NAME"
        const val EXTRA_BATTERY_LEVEL = "EXTRA_BATTERY_LEVEL"
        const val EXTRA_CONNECT_GRACE = "EXTRA_CONNECT_GRACE"

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        private var activeStartTime: Long = 0L

        private fun ensureActiveStartTime(): Long {
            val current = activeStartTime
            if (current != 0L) return current
            val now = System.currentTimeMillis()
            activeStartTime = now
            return now
        }

        fun start(context: Context): Boolean {
            if (!BluetoothUtils.hasBluetoothConnectPermission(context)) return false
            val appContext = context.applicationContext
            FishTankRepository.setUserManuallyStopped(appContext, false)
            val intent = Intent(appContext, BatteryMonitorService::class.java).apply {
                action = ACTION_START
            }
            return startForegroundSafely(appContext, intent)
        }

        fun sendBatteryUpdate(
            context: Context,
            deviceName: String,
            batteryLevel: Int,
            allowConnectGrace: Boolean = false
        ): Boolean {
            if (!BluetoothUtils.hasBluetoothConnectPermission(context)) return false
            val appContext = context.applicationContext
            FishTankRepository.setUserManuallyStopped(appContext, false)

            // Post directly via NotificationManager first so the Live Capsule appears instantaneously
            // AND still works even if Android 14+ temporarily denies background FGS start.
            val startTime = ensureActiveStartTime()
            val snapshot = EarbudState(
                isConnected = true,
                deviceName = deviceName,
                batteryLevel = batteryLevel.takeIf { it in 0..100 }
                    ?: FishTankRepository.earbudState.value.batteryLevel
            )
            postFallbackBatteryCapsule(appContext, snapshot, startTime)

            val intent = Intent(appContext, BatteryMonitorService::class.java).apply {
                action = ACTION_UPDATE_BATTERY
                putExtra(EXTRA_DEVICE_NAME, deviceName)
                putExtra(EXTRA_BATTERY_LEVEL, batteryLevel)
                putExtra(EXTRA_CONNECT_GRACE, allowConnectGrace)
            }
            return startForegroundSafely(appContext, intent)
        }

        fun forceRefresh(context: Context): Boolean {
            if (!BluetoothUtils.hasBluetoothConnectPermission(context)) return false
            val appContext = context.applicationContext
            FishTankRepository.setUserManuallyStopped(appContext, false)
            val intent = Intent(appContext, BatteryMonitorService::class.java).apply {
                action = ACTION_FORCE_REFRESH
            }
            return startForegroundSafely(appContext, intent)
        }

        fun refreshStyleIfRunning(context: Context) {
            if (!isRunning) return
            start(context)
        }

        fun stop(context: Context, userInitiated: Boolean = false) {
            activeStartTime = 0L
            val appContext = context.applicationContext
            if (userInitiated) {
                FishTankRepository.setUserManuallyStopped(appContext, true)
            }
            appContext.stopService(Intent(appContext, BatteryMonitorService::class.java))
            appContext.getSystemService(NotificationManager::class.java)
                ?.cancel(LiveCapsuleNotifications.BATTERY_NOTIFICATION_ID)
            FishTankRepository.clearEarbudState(appContext)
        }

        private fun postFallbackBatteryCapsule(
            context: Context,
            state: EarbudState,
            startTimeMillis: Long
        ) {
            runCatching {
                val notification = LiveCapsuleNotifications.buildBatteryCapsule(
                    context = context,
                    state = state,
                    startTimeMillis = startTimeMillis
                )
                context.getSystemService(NotificationManager::class.java)
                    ?.notify(LiveCapsuleNotifications.BATTERY_NOTIFICATION_ID, notification)
            }
        }

        private fun startForegroundSafely(context: Context, intent: Intent): Boolean {
            return try {
                ContextCompat.startForegroundService(context.applicationContext, intent)
                true
            } catch (e: Exception) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                    Log.w(TAG, "Foreground service start blocked from background; keeping direct live capsule notification", e)
                } else {
                    Log.w(TAG, "Failed to start BatteryMonitorService", e)
                }
                false
            }
        }
    }
}
