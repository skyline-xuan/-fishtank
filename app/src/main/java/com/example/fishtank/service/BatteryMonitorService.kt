package com.example.fishtank.service

import android.annotation.SuppressLint
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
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
import kotlinx.coroutines.launch

class BatteryMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val serviceStartTime = System.currentTimeMillis()

    private var bluetoothHeadset: BluetoothHeadset? = null
    private var activeDevice: BluetoothDevice? = null
    private var baseReceiverRegistered = false
    private var atReceiverRegistered = false

    private val disconnectRunnable = Runnable {
        if (!BluetoothUtils.isAudioBluetoothConnected(this)) {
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
            val device = BluetoothUtils.getParcelableDevice(intent) ?: return
            if (!BluetoothUtils.isAudioDevice(this@BatteryMonitorService, device)) return

            when (action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    handler.removeCallbacks(disconnectRunnable)
                    activeDevice = device
                    refreshFromDevice(device, triggerAtQuery = false)
                    handler.postDelayed({ sendIPhoneHack(device) }, 1500L)
                }

                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    handler.removeCallbacks(disconnectRunnable)
                    val delayMs = FishTankRepository.readDisconnectDelayMillis(this@BatteryMonitorService)
                    handler.postDelayed(disconnectRunnable, delayMs)
                }

                BluetoothUtils.ACTION_BATTERY_LEVEL_CHANGED -> {
                    val level = intent.getIntExtra(BluetoothUtils.EXTRA_BATTERY_LEVEL, -1)
                    if (level in 0..100) {
                        handler.removeCallbacks(disconnectRunnable)
                        activeDevice = device
                        val name = BluetoothUtils.getDeviceDisplayName(this@BatteryMonitorService, device)
                        updateBatteryInfo(name, level)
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

        val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        adapter?.getProfileProxy(this, profileListener, BluetoothProfile.HEADSET)

        refreshNotificationFromRepository()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALL, ACTION_CLEAR_BATTERY -> {
                handler.removeCallbacks(disconnectRunnable)
                performFullShutdown()
                return START_NOT_STICKY
            }
        }

        if (!BluetoothUtils.hasBluetoothConnectPermission(this) || !BluetoothUtils.isAudioBluetoothConnected(this)) {
            performFullShutdown()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_UPDATE_BATTERY -> {
                handler.removeCallbacks(disconnectRunnable)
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

    @SuppressLint("MissingPermission")
    private fun resolveActiveDevice(headset: BluetoothHeadset?): BluetoothDevice? {
        activeDevice?.let { return it }
        if (headset == null || !BluetoothUtils.hasBluetoothConnectPermission(this)) return null
        return try {
            val connected = headset.connectedDevices
            connected.firstOrNull { BluetoothUtils.isAudioDevice(this, it) } ?: connected.firstOrNull()
        } catch (_: Exception) {
            null
        }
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
        private const val DISCONNECT_GRACE_MS = 5000L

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
