package com.example.fishtank.receiver

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.fishtank.service.BatteryMonitorService

class BluetoothReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action

        val device = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

        if (device == null) return

        when (action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                if (isAudioDevice(device)) {
                    // 连接瞬间，电量未知，传 -1
                    updateService(context, device, -1, isConnected = true)
                }
            }

            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                if (isAudioDevice(device)) {
                    val level = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
                    if (level == -1) return
                    updateService(context, device, level, isConnected = true)
                }
            }

            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                updateService(context, device, -1, isConnected = false)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun isAudioDevice(device: BluetoothDevice): Boolean {
        // 简单判断音频设备
        return device.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO
    }

    @SuppressLint("MissingPermission")
    private fun updateService(context: Context, device: BluetoothDevice, level: Int, isConnected: Boolean) {
        val intent = Intent(context, BatteryMonitorService::class.java)

        if (isConnected) {
            intent.action = "ACTION_UPDATE_BATTERY"
            // 🔥🔥🔥 关键改动：名字和电量分开传，方便 Service 排版
            val deviceName = device.alias ?: device.name ?: "蓝牙耳机"
            intent.putExtra("EXTRA_DEVICE_NAME", deviceName)
            intent.putExtra("EXTRA_BATTERY_LEVEL", level) // 直接传 Int
        } else {
            intent.action = "ACTION_CLEAR_BATTERY"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}