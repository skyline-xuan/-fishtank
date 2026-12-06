package com.example.fishtank.receiver

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.fishtank.bluetooth.BluetoothUtils
import com.example.fishtank.data.FishTankRepository
import com.example.fishtank.service.BatteryMonitorService

class BluetoothReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (!BluetoothUtils.hasBluetoothConnectPermission(context)) return

        val action = intent.action ?: return
        val device = BluetoothUtils.getParcelableDevice(intent) ?: return
        if (!BluetoothUtils.isAudioDevice(context, device)) return

        when (action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val deviceName = BluetoothUtils.getDeviceDisplayName(context, device)
                val instantLevel = BluetoothUtils.getBatteryLevelViaReflection(device)
                FishTankRepository.updateEarbudState(
                    context = context,
                    deviceName = deviceName,
                    batteryLevel = instantLevel.takeIf { it in 0..100 },
                    isConnected = true
                )
                BatteryMonitorService.sendBatteryUpdate(context, deviceName, instantLevel)
            }

            BluetoothUtils.ACTION_BATTERY_LEVEL_CHANGED -> {
                val level = intent.getIntExtra(BluetoothUtils.EXTRA_BATTERY_LEVEL, -1)
                if (level !in 0..100) return
                val deviceName = BluetoothUtils.getDeviceDisplayName(context, device)
                FishTankRepository.updateEarbudState(
                    context = context,
                    deviceName = deviceName,
                    batteryLevel = level,
                    isConnected = true
                )
                BatteryMonitorService.sendBatteryUpdate(context, deviceName, level)
            }

            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                // Never start a new foreground service from background on disconnect.
                // If BatteryMonitorService is running, its own receiver handles the 5s grace debounce.
                if (!BatteryMonitorService.isRunning && !BluetoothUtils.isAudioBluetoothConnected(context)) {
                    FishTankRepository.clearEarbudState(context)
                }
            }
        }
    }
}
