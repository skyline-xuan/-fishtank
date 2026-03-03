package com.example.fishtank.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// 这是一个单例对象，用于在 Service 和 UI 之间共享数据
object EarbudState {
    // 内部可变的 StateFlow
    private val _deviceName = MutableStateFlow("未连接")
    private val _batteryLevel = MutableStateFlow(-1)

    // 暴露给外部观察的不可变 StateFlow
    val deviceName: StateFlow<String> = _deviceName.asStateFlow()
    val batteryLevel: StateFlow<Int> = _batteryLevel.asStateFlow()

    // Service 调用这个方法来更新状态
    fun updateState(name: String, level: Int) {
        _deviceName.value = name
        _batteryLevel.value = level
    }

    // 清除状态
    fun clearState() {
        _deviceName.value = "未连接"
        _batteryLevel.value = -1
    }
}