package com.example.fishtank.receiver

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothLeAudio
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.fishtank.bluetooth.BluetoothUtils
import com.example.fishtank.data.FishTankRepository
import com.example.fishtank.service.BatteryMonitorService

class BluetoothReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (!BluetoothUtils.hasBluetoothConnectPermission(context)) return

        val action = intent.action ?: return

        if (action == BluetoothAdapter.ACTION_STATE_CHANGED) {
            val adapterState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            if (adapterState == BluetoothAdapter.STATE_TURNING_OFF || adapterState == BluetoothAdapter.STATE_OFF) {
                BatteryMonitorService.stop(context)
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
                    if (device != null) {
                        onAudioDeviceConnected(context, device)
                    }
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (!BatteryMonitorService.isRunning && !BluetoothUtils.isAudioBluetoothConnected(context)) {
                        FishTankRepository.clearEarbudState(context)
                    }
                }
            }
            return
        }

        val device = BluetoothUtils.getParcelableDevice(intent) ?: return

        when (action) {
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                // Never start a new foreground service from background on disconnect.
                // If BatteryMonitorService is running, its own receiver handles debounce shutdown.
                if (!BatteryMonitorService.isRunning && !BluetoothUtils.isAudioBluetoothConnected(context)) {
                    FishTankRepository.clearEarbudState(context)
                }
            }

            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                if (!BluetoothUtils.isAudioDevice(context, device)) return
                onAudioDeviceConnected(context, device)
            }

            BluetoothUtils.ACTION_BATTERY_LEVEL_CHANGED -> {
                val level = intent.getIntExtra(BluetoothUtils.EXTRA_BATTERY_LEVEL, -1)
                if (level in 0..100) {
                    if (!BluetoothUtils.isAudioDevice(context, device)) return
                    val deviceName = BluetoothUtils.getDeviceDisplayName(context, device)
                    FishTankRepository.updateEarbudState(
                        context = context,
                        deviceName = deviceName,
                        batteryLevel = level,
                        isConnected = true
                    )
                    BatteryMonitorService.sendBatteryUpdate(context, deviceName, level)
                } else if (level < 0 &&
                    !BatteryMonitorService.isRunning &&
                    !BluetoothUtils.isAudioBluetoothConnected(context)
                ) {
                    FishTankRepository.clearEarbudState(context)
                }
            }
        }
    }

    private fun onAudioDeviceConnected(context: Context, device: BluetoothDevice) {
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
}
