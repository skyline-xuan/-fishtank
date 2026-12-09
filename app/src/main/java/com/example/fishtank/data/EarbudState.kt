package com.example.fishtank.data

import androidx.compose.runtime.Immutable

@Immutable
data class EarbudState(
    val isConnected: Boolean = false,
    val deviceName: String = "",
    val batteryLevel: Int = -1
) {
    val hasBatteryLevel: Boolean
        get() = batteryLevel in 0..100

    val displayDeviceName: String
        get() = when {
            !isConnected -> "未连接设备"
            deviceName.isNotBlank() -> deviceName
            else -> "蓝牙耳机"
        }

    val widgetDeviceName: String
        get() = when {
            !isConnected -> "未连接"
            deviceName.isNotBlank() -> deviceName
            else -> "蓝牙耳机"
        }
}
