package com.example.fishtank.receiver

import android.app.NotificationManager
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
import com.example.fishtank.notification.LiveCapsuleNotifications
import com.example.fishtank.service.BatteryMonitorService
import com.example.fishtank.service.NoteService

class BluetoothReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return

        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            restoreAfterSystemEvent(context)
            return
        }

        if (!BluetoothUtils.hasBluetoothConnectPermission(context)) return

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
                        onAudioDeviceConnected(context, device, allowConnectGrace = false)
                    }
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (!BatteryMonitorService.isRunning && !BluetoothUtils.isAudioBluetoothConnected(context)) {
                        clearFallbackNotificationAndState(context)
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
                    clearFallbackNotificationAndState(context)
                }
            }

            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                // Accept AUDIO_VIDEO as well as dual-mode / BLE earbuds whose class isn't resolved yet,
                // as long as an audio profile is already connected or negotiating (or class is AUDIO_VIDEO).
                val isAudio = BluetoothUtils.isAudioDevice(context, device)
                val maybeDualModeAudio = BluetoothUtils.isLikelyAudioOrUnknownDevice(context, device) &&
                    BluetoothUtils.isAudioBluetoothConnectedOrConnecting(context)
                if (!isAudio && !maybeDualModeAudio) return
                onAudioDeviceConnected(context, device, allowConnectGrace = true)
            }

            BluetoothUtils.ACTION_BATTERY_LEVEL_CHANGED -> {
                val level = intent.getIntExtra(BluetoothUtils.EXTRA_BATTERY_LEVEL, -1)
                if (level in 0..100) {
                    val isAudio = BluetoothUtils.isAudioDevice(context, device)
                    val maybeDualModeAudio = BluetoothUtils.isLikelyAudioOrUnknownDevice(context, device) &&
                        BluetoothUtils.isAudioBluetoothConnectedOrConnecting(context)
                    if (!isAudio && !maybeDualModeAudio) return
                    val deviceName = BluetoothUtils.getDeviceDisplayName(context, device)
                    FishTankRepository.updateEarbudState(
                        context = context,
                        deviceName = deviceName,
                        batteryLevel = level,
                        isConnected = true
                    )
                    BatteryMonitorService.sendBatteryUpdate(
                        context = context,
                        deviceName = deviceName,
                        batteryLevel = level,
                        allowConnectGrace = true
                    )
                } else if (level < 0 &&
                    !BatteryMonitorService.isRunning &&
                    !BluetoothUtils.isAudioBluetoothConnected(context)
                ) {
                    clearFallbackNotificationAndState(context)
                }
            }
        }
    }

    private fun onAudioDeviceConnected(
        context: Context,
        device: BluetoothDevice,
        allowConnectGrace: Boolean
    ) {
        val deviceName = BluetoothUtils.getDeviceDisplayName(context, device)
        val instantLevel = BluetoothUtils.getBatteryLevelViaReflection(device)
        FishTankRepository.updateEarbudState(
            context = context,
            deviceName = deviceName,
            batteryLevel = instantLevel.takeIf { it in 0..100 },
            isConnected = true
        )
        BatteryMonitorService.sendBatteryUpdate(
            context = context,
            deviceName = deviceName,
            batteryLevel = instantLevel,
            allowConnectGrace = allowConnectGrace
        )
    }

    private fun clearFallbackNotificationAndState(context: Context) {
        context.applicationContext.getSystemService(NotificationManager::class.java)
            ?.cancel(LiveCapsuleNotifications.BATTERY_NOTIFICATION_ID)
        FishTankRepository.clearEarbudState(context)
    }

    private fun restoreAfterSystemEvent(context: Context) {
        val appContext = context.applicationContext
        FishTankRepository.ensureInitialized(appContext)
        val savedNote = FishTankRepository.readPersistedNote(appContext).trim()
        if (savedNote.isNotEmpty()) {
            NoteService.showNote(appContext, savedNote, recordHistory = false)
        }
        if (BluetoothUtils.hasBluetoothConnectPermission(appContext) &&
            BluetoothUtils.isAudioBluetoothConnected(appContext) &&
            !FishTankRepository.isUserManuallyStopped(appContext)
        ) {
            BatteryMonitorService.start(appContext)
        }
    }
}
