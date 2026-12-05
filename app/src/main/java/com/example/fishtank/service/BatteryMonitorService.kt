package com.example.fishtank.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.coroutines.MainScope

import com.example.fishtank.R
import com.example.fishtank.ui.MainActivity
import com.example.fishtank.widget.NoteWidget
import com.example.fishtank.data.EarbudState

class BatteryMonitorService : Service() {

    private val CHANNEL_ID = "live_capsule_battery" // 独立的电量通道
    private val NOTIFICATION_ID = 999
    private val PREFS_NAME = "FishTankPrefs"

    private val handler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(Dispatchers.Main)

    private var bluetoothHeadset: BluetoothHeadset? = null
    private lateinit var atCommandReceiver: BroadcastReceiver
    private var activeDevice: BluetoothDevice? = null

    // 【修改点 1】：新增服务启动时的固定基准时间，防止时间戳频繁跳动
    private val serviceStartTime = System.currentTimeMillis()

    private val disconnectRunnable = Runnable {
        try {
            if (!isBluetoothConnected()) {
                performFullShutdown()
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            if (profile == BluetoothProfile.HEADSET) {
                bluetoothHeadset = proxy as BluetoothHeadset
                Log.d("FishTank", "HFP 代理已连接")
                activeDevice?.let {
                    val level = getBatteryLevelViaReflection(it)
                    if (level >= 0) updateBatteryInfo(it.alias ?: it.name ?: "耳机", level)
                    sendIPhoneHack(it)
                }
            }
        }
        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HEADSET) {
                bluetoothHeadset = null
            }
        }
    }

    private fun performFullShutdown() {
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(NOTIFICATION_ID)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            EarbudState.clearState()
            refreshWidget()
        } catch (e: Exception) { e.printStackTrace() }
    }

    override fun onBind(intent: Intent?): IBinder? { return null }

    override fun onCreate() {
        super.onCreate()
        try {
            showPlaceholderNotification()
            loadFromDisk()
            if (!isBluetoothConnected()) {
                stopSelf()
                return
            }
            syncToUIState()

            val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager)?.adapter
            adapter?.getProfileProxy(this, profileListener, BluetoothProfile.HEADSET)

            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
            }
            registerReceiver(baseReceiver, filter)

            atCommandReceiver = object : BroadcastReceiver() {
                @Suppress("DEPRECATION", "UNCHECKED_CAST")
                override fun onReceive(context: Context?, intent: Intent?) {
                    try {
                        if (intent?.action == BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT) {
                            val cmd = intent.getStringExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_CMD)
                            val args = intent.getExtras()?.get(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_ARGS) as? Array<Any>
                            val device = if (Build.VERSION.SDK_INT >= 33) {
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                            }

                            if (cmd == "+IPHONEACCEV" && args != null && args.size >= 3) {
                                val levelIndex = args[2].toString().toIntOrNull()
                                if (levelIndex != null && device != null) {
                                    val realLevel = (levelIndex + 1) * 10
                                    Log.i("FishTank", "收到 AT 电量: $realLevel%")
                                    updateBatteryInfo(device.alias ?: device.name ?: "耳机", realLevel)
                                }
                            }
                        }
                    } catch (e: Exception) { e.printStackTrace() }
                }
            }
            val atFilter = IntentFilter(BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT)
            atFilter.addCategory(BluetoothHeadset.VENDOR_SPECIFIC_HEADSET_EVENT_COMPANY_ID_CATEGORY + "." + 76)
            registerReceiver(atCommandReceiver, atFilter)

            if (isBluetoothConnected()) {
                handler.postDelayed({ activeDevice?.let { sendIPhoneHack(it) } }, 2000)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            stopSelf()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(NOTIFICATION_ID)
            val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager)?.adapter
            if (bluetoothHeadset != null) {
                adapter?.closeProfileProxy(BluetoothProfile.HEADSET, bluetoothHeadset)
            }
            handler.removeCallbacksAndMessages(null)
            unregisterReceiver(baseReceiver)
            unregisterReceiver(atCommandReceiver)
            serviceScope.cancel()
        } catch (e: Exception) { e.printStackTrace() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            if (currentDeviceName.isNotEmpty()) {
                updateNotification()
            } else {
                showPlaceholderNotification()
            }

            when (intent?.action) {
                "ACTION_STOP_ALL" -> {
                    handler.removeCallbacks(disconnectRunnable)
                    performFullShutdown()
                    return START_NOT_STICKY
                }
                "ACTION_FORCE_REFRESH" -> {
                    activeDevice?.let {
                        val level = getBatteryLevelViaReflection(it)
                        if (level >= 0) updateBatteryInfo(it.alias ?: it.name ?: "耳机", level)
                        sendIPhoneHack(it)
                    }
                }
            }
        } catch (e: Exception) { e.printStackTrace() }
        return START_STICKY
    }

    private fun getBatteryLevelViaReflection(device: BluetoothDevice): Int {
        return try {
            val method = device.javaClass.getMethod("getBatteryLevel")
            method.invoke(device) as Int
        } catch (e: Exception) { -1 }
    }

    @SuppressLint("MissingPermission")
    private fun sendIPhoneHack(device: BluetoothDevice) {
        serviceScope.launch {
            try {
                for (i in 1..3) {
                    bluetoothHeadset?.sendVendorSpecificResultCode(device, "+XAPL", "iPhone,7")
                    delay(800)
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    private val baseReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            try {
                val action = intent?.action ?: return
                val device = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }
                if (device == null || !isAudioDevice(device)) return

                when (action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        handler.removeCallbacks(disconnectRunnable)
                        activeDevice = device
                        val name = device.alias ?: device.name
                        if (!name.isNullOrEmpty()) {
                            currentDeviceName = name
                            updateNotification()
                            val instantLevel = getBatteryLevelViaReflection(device)
                            if (instantLevel >= 0) {
                                updateBatteryInfo(name, instantLevel)
                            }
                            handler.postDelayed({ sendIPhoneHack(device) }, 1500)
                        }
                    }
                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                        handler.removeCallbacks(disconnectRunnable)
                        handler.postDelayed(disconnectRunnable, 5000)
                    }
                    "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                        val level = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
                        if (level >= 0) {
                            handler.removeCallbacks(disconnectRunnable)
                            updateBatteryInfo(device.alias ?: device.name ?: currentDeviceName, level)
                        }
                    }
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun isAudioDevice(device: BluetoothDevice): Boolean {
        try {
            val bluetoothClass = device.bluetoothClass ?: return false
            val majorClass = bluetoothClass.majorDeviceClass
            return majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO
        } catch (e: Exception) { return false }
    }

    companion object {
        private var currentDeviceName: String = ""
        private var currentBatteryLevel: Int = -1
    }

    private fun updateBatteryInfo(name: String, level: Int) {
        if (currentDeviceName != name || currentBatteryLevel != level) {
            currentDeviceName = name
            currentBatteryLevel = level
            saveToDisk()
            updateNotification()
            syncToUIState()
        }
    }

    private fun isBluetoothConnected(): Boolean {
        try {
            val manager = getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
            val adapter = manager?.adapter
            if (adapter == null || !adapter.isEnabled) return false
            val a2dpState = adapter.getProfileConnectionState(BluetoothProfile.A2DP)
            val headsetState = adapter.getProfileConnectionState(BluetoothProfile.HEADSET)
            return a2dpState == BluetoothProfile.STATE_CONNECTED || headsetState == BluetoothProfile.STATE_CONNECTED
        } catch (e: Exception) { return false }
    }

    private fun syncToUIState() { EarbudState.updateState(currentDeviceName, currentBatteryLevel) }

    private fun saveToDisk() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("KEY_DEVICE_NAME", currentDeviceName).putInt("KEY_BATTERY_LEVEL", currentBatteryLevel).apply()
        refreshWidget()
    }

    private fun refreshWidget() {
        MainScope().launch {
            try { NoteWidget().updateAll(applicationContext) } catch (e: Exception) { e.printStackTrace() }
        }
    }


    private fun loadFromDisk() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        currentDeviceName = prefs.getString("KEY_DEVICE_NAME", "") ?: ""
        currentBatteryLevel = prefs.getInt("KEY_BATTERY_LEVEL", -1)
    }

    private fun showPlaceholderNotification() {
        createNotificationChannel()
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_headset)
            .setContentTitle("电子鱼缸")
            .setContentText("正在后台运行...")
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            // 【修改点 2】：固定时间且关闭显示
            .setWhen(serviceStartTime)
            .setShowWhen(false)

        startForeground(NOTIFICATION_ID, builder.build())
    }

    private fun updateNotification() {
        try {
            createNotificationChannel()
            val intent = Intent(this, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

            val title = if (currentBatteryLevel >= 0) "$currentBatteryLevel%" else "已连接"
            val text = if (currentDeviceName.isNotEmpty()) currentDeviceName else "电子鱼缸"

            val builder = Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_headset)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setColor(Color.parseColor("#D0FFFF"))
                .setCategory(Notification.CATEGORY_STATUS)
                .setOnlyAlertOnce(true)
                // 【修改点 3】：固定时间且关闭显示
                .setWhen(serviceStartTime)
                .setShowWhen(false)

            try {
                val setPromotedMethod = builder::class.java.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                setPromotedMethod.invoke(builder, true)
            } catch (e: Exception) { e.printStackTrace() }

            startForeground(NOTIFICATION_ID, builder.build())
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun createNotificationChannel() {
        // 保持 IMPORTANCE_MAX 以维持原有的“实时通知”体验
        val channel = NotificationChannel(CHANNEL_ID, "电量监控(实时)", NotificationManager.IMPORTANCE_MAX).apply {
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}