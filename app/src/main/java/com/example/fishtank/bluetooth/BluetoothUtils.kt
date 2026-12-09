package com.example.fishtank.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object BluetoothUtils {

    const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    const val APPLE_COMPANY_ID = 76
    const val CMD_IPHONE_ACCEV = "+IPHONEACCEV"
    private const val IPHONE_ACCEV_KEY_BATTERY = 1

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun getParcelableDevice(intent: Intent?): BluetoothDevice? {
        if (intent == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    @SuppressLint("MissingPermission")
    fun isAudioDevice(context: Context, device: BluetoothDevice): Boolean {
        if (!hasBluetoothConnectPermission(context)) return false
        return try {
            val major = device.bluetoothClass?.majorDeviceClass
            if (major == BluetoothClass.Device.Major.AUDIO_VIDEO) return true
            // Dual-mode / BLE earbuds (e.g., Galaxy Buds, AirPods, LE Audio) may transiently report
            // UNCATEGORIZED or MISC on ACL_CONNECTED before SDP/profile resolution completes.
            if (major == BluetoothClass.Device.Major.UNCATEGORIZED || major == BluetoothClass.Device.Major.MISC) {
                val hasAudioHint = device.uuids?.any { uuid ->
                    val s = uuid.uuid.toString().lowercase()
                    s.startsWith("0000110b") || // A2DP Sink
                        s.startsWith("0000111e") || // HFP
                        s.startsWith("00001108") || // HSP
                        s.startsWith("0000184e") || // Audio Stream Control (LE Audio)
                        s.startsWith("00001850")    // Published Audio Capabilities (LE Audio)
                } == true
                if (hasAudioHint) return true
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun isLikelyAudioOrUnknownDevice(context: Context, device: BluetoothDevice): Boolean {
        if (!hasBluetoothConnectPermission(context)) return false
        if (isAudioDevice(context, device)) return true
        return try {
            val major = device.bluetoothClass?.majorDeviceClass
            major == null ||
                major == BluetoothClass.Device.Major.UNCATEGORIZED ||
                major == BluetoothClass.Device.Major.MISC
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun getDeviceDisplayName(
        context: Context,
        device: BluetoothDevice,
        fallback: String = "蓝牙耳机"
    ): String {
        if (!hasBluetoothConnectPermission(context)) return fallback
        return try {
            val alias = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                device.alias
            } else {
                null
            }
            alias?.takeIf { it.isNotBlank() }
                ?: device.name?.takeIf { it.isNotBlank() }
                ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    fun getBatteryLevelViaReflection(device: BluetoothDevice): Int {
        return try {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val level = method.invoke(device) as? Int ?: -1
            if (level in 0..100) level else -1
        } catch (_: Exception) {
            -1
        }
    }

    fun isAnyAudioProfileConnected(
        a2dpState: Int,
        headsetState: Int,
        leAudioState: Int = BluetoothProfile.STATE_DISCONNECTED
    ): Boolean {
        return a2dpState == BluetoothProfile.STATE_CONNECTED ||
            headsetState == BluetoothProfile.STATE_CONNECTED ||
            leAudioState == BluetoothProfile.STATE_CONNECTED
    }

    fun isAnyAudioProfileActiveOrConnecting(
        a2dpState: Int,
        headsetState: Int,
        leAudioState: Int = BluetoothProfile.STATE_DISCONNECTED
    ): Boolean {
        return isAnyAudioProfileConnected(a2dpState, headsetState, leAudioState) ||
            a2dpState == BluetoothProfile.STATE_CONNECTING ||
            headsetState == BluetoothProfile.STATE_CONNECTING ||
            leAudioState == BluetoothProfile.STATE_CONNECTING
    }

    @SuppressLint("MissingPermission")
    fun isAudioBluetoothConnected(context: Context): Boolean {
        if (!hasBluetoothConnectPermission(context)) return false
        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = manager?.adapter
            if (adapter == null || !adapter.isEnabled) return false
            val a2dpState = adapter.getProfileConnectionState(BluetoothProfile.A2DP)
            val headsetState = adapter.getProfileConnectionState(BluetoothProfile.HEADSET)
            val leAudioState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                adapter.getProfileConnectionState(BluetoothProfile.LE_AUDIO)
            } else {
                BluetoothProfile.STATE_DISCONNECTED
            }
            isAnyAudioProfileConnected(a2dpState, headsetState, leAudioState)
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun isAudioBluetoothConnectedOrConnecting(context: Context): Boolean {
        if (!hasBluetoothConnectPermission(context)) return false
        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = manager?.adapter
            if (adapter == null || !adapter.isEnabled) return false
            val a2dpState = adapter.getProfileConnectionState(BluetoothProfile.A2DP)
            val headsetState = adapter.getProfileConnectionState(BluetoothProfile.HEADSET)
            val leAudioState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                adapter.getProfileConnectionState(BluetoothProfile.LE_AUDIO)
            } else {
                BluetoothProfile.STATE_DISCONNECTED
            }
            isAnyAudioProfileActiveOrConnecting(a2dpState, headsetState, leAudioState)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Parses Apple HFP AT+IPHONEACCEV arguments:
     * Format: [count, key1, val1, key2, val2, ...]
     * Key 1 = battery level (value 0..9 -> 10%..100%).
     * Key 2 = dock state (ignored).
     */
    fun parseIphoneAccevBattery(args: Array<*>?): Int? {
        if (args == null || args.size < 3) return null
        val declaredPairs = args[0]?.toString()?.toIntOrNull()
        val maxPairs = if (declaredPairs != null && declaredPairs > 0) {
            minOf(declaredPairs, (args.size - 1) / 2)
        } else {
            (args.size - 1) / 2
        }

        for (pairIndex in 0 until maxPairs) {
            val keyIndex = 1 + pairIndex * 2
            val valueIndex = keyIndex + 1
            val key = args[keyIndex]?.toString()?.toIntOrNull() ?: continue
            if (key == IPHONE_ACCEV_KEY_BATTERY) {
                val rawLevel = args[valueIndex]?.toString()?.toIntOrNull() ?: return null
                if (rawLevel !in 0..9) return null
                return (rawLevel + 1) * 10
            }
        }
        return null
    }
}
