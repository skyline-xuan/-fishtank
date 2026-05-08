# FishTank

`FishTank` 是一个基于 Android 原生技术栈实现的小工具应用，核心目标是把蓝牙耳机电量和便签内容以常驻通知与桌面小组件的形式固定下来，减少反复下拉通知栏或打开 App 的次数。

从当前代码来看，这个项目更像一个个人效率工具实验场，而不是通用成品：它同时尝试了耳机电量监听、三星风格胶囊通知、Compose 管理页，以及 Glance 小组件。

## 现在有什么

- 蓝牙耳机电量监控
  - 监听蓝牙连接、断开和电量变化广播
  - 通过前台服务维持常驻通知
  - 将设备名和电量同步到应用界面与小组件
- 胶囊便签
  - 支持输入一段短便签并通过通知长期展示
  - 便签内容会持久化到 `SharedPreferences`
  - 针对三星风格的胶囊/Promoted Ongoing 展示做了兼容尝试
- 桌面小组件
  - `NoteWidget`：显示耳机状态和便签内容
  - `FishTankWidget`：显示一张鱼图标，偏展示用途
- Compose 管理页
  - `MonitorPage`：查看耳机设备名、电量、启动服务、停止服务、强制刷新
  - `NotePage`：编辑便签、发送通知、清空内容

## 技术栈

- Kotlin
- Android SDK 36
- Jetpack Compose + Material 3
- Glance App Widget
- Foreground Service
- BroadcastReceiver
- SharedPreferences

## 项目结构

```text
-fishtank/
|- app/
|  |- src/main/java/com/example/fishtank/
|  |  |- data/
|  |  |  `- EarbudState.kt              # Service 与 UI 共享状态
|  |  |- receiver/
|  |  |  |- BluetoothReceiver.kt        # 蓝牙广播入口
|  |  |  `- FishTankReceiver.kt         # FishTankWidget 的 Receiver
|  |  |- service/
|  |  |  |- BatteryMonitorService.kt    # 耳机电量监控前台服务
|  |  |  `- NoteService.kt              # 便签通知服务
|  |  |- ui/
|  |  |  |- MainActivity.kt             # Compose 入口页
|  |  |  `- theme/                      # 主题与配色
|  |  |- util/
|  |  |  `- NotificationExtensions.kt   # 胶囊通知相关扩展
|  |  `- widget/
|  |     |- FishTankWidget.kt           # 鱼图小组件
|  |     `- NoteWidget.kt               # 便签 + 电量小组件
|  `- src/main/res/
|     `- xml/                           # App Widget 配置
|- gradle/
|- build.gradle.kts
`- app/build.gradle.kts
```

## 运行方式

1. 使用 Android Studio 打开项目。
2. 等待 Gradle 同步完成。
3. 连接一台 Android 设备或启动模拟器。
4. 运行 `app` 模块。
5. 首次启动后授予通知权限，以及 Android 12+ 上的蓝牙连接权限。

## 权限与系统依赖

项目当前声明并使用了这些关键权限：

- `POST_NOTIFICATIONS`
- `FOREGROUND_SERVICE`
- `FOREGROUND_SERVICE_CONNECTED_DEVICE`
- `BLUETOOTH_CONNECT`
- `BLUETOOTH_SCAN`
- `BLUETOOTH`
- `BLUETOOTH_ADMIN`

其中耳机电量能力高度依赖系统 ROM 与蓝牙设备本身：

- 标准 Android 设备上能否收到稳定的电量广播并不完全一致
- 某些耳机需要通过 `BluetoothHeadset` 的厂商事件或反射接口获取电量
- 三星风格胶囊展示带有明显的厂商特性，不保证在所有设备上表现一致

## 当前实现特点

- 电量状态会写入 `SharedPreferences("FishTankPrefs")`
- UI 与服务通过 `EarbudState` 的 `StateFlow` 同步
- `BatteryMonitorService` 在连接耳机后会尝试读取系统电量与厂商事件
- `NoteService` 会把便签内容同步到通知栏和 `NoteWidget`
- 小组件更新依赖 `GlanceAppWidget.updateAll()`

## 适合继续优化的方向

- 统一包名、应用名和 Gradle 工程名
- 补充 README 截图与使用演示
- 梳理通知文案与中文编码
- 明确区分“耳机电量组件”和“鱼图展示组件”的定位
- 增加更多设备兼容性测试

## 备注

当前仓库更适合被理解为一个正在迭代中的 Android 工具项目。它已经具备完整的功能骨架，但仍有一些实验性实现和待打磨细节，尤其是在通知兼容、文案整理和设备适配方面。
