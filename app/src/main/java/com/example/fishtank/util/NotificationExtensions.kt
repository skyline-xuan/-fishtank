package com.example.fishtank.util

import androidx.core.app.NotificationCompat

/**
 * 🪄 魔法棒文件
 * 这里封装了“三星灵动岛”所需的全部黑科技。
 * 只要导入这个文件，你的 NotificationCompat.Builder 就会获得原本没有的超能力。
 */

// 扩展函数 1：开启胶囊模式
// 作用：同时设置“常驻”、“着色”以及尝试反射调用系统隐藏的“提权”API
fun NotificationCompat.Builder.enableCapsule(enabled: Boolean): NotificationCompat.Builder {
    // 1. 三星 One UI 识别胶囊的基础特征 (必须)
    this.setOngoing(enabled)
    this.setColorized(enabled)

    // 2. 尝试反射调用隐藏 API (模仿那个 GitHub 项目)
    // 就算在不支持的手机上报错，catch 住也不会崩，保证安全
    try {
        val method = this.javaClass.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
        method.invoke(this, enabled)
    } catch (e: Exception) {
        // 忽略异常，在大部分三星手机上，只要有上面的 setColorized 就足够了
    }
    return this
}

// 扩展函数 2：设置胶囊里的小字
fun NotificationCompat.Builder.setCapsuleText(text: String): NotificationCompat.Builder {
    try {
        val method = this.javaClass.getMethod("setShortCriticalText", CharSequence::class.java)
        method.invoke(this, text)
    } catch (e: Exception) {
        // 如果失败，啥也不做，防止崩溃
    }
    return this
}