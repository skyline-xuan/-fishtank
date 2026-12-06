# FishTank（电子鱼缸 / skyline）

![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.0%2B%20%7C%20One%20UI%209-3DDC84?logo=android&logoColor=white)
![Built with Google Antigravity](https://img.shields.io/badge/Built%20with-Google%20Antigravity%20(Gemini)-4285F4?logo=googlegemini&logoColor=white)

一个使用 **100% 纯 Kotlin + Jetpack Compose** 编写的原生 Android 小工具应用，融合 **Liquid Glass（液态玻璃）** 视觉风格与 **Android 16+ / 三星 One UI 实况通知（Live Updates / 实时窗）** 能力，将蓝牙耳机电量与置顶便签直接固定在状态栏胶囊和桌面小组件中，减少反复下拉通知栏或切回 App 的打扰。

## 核心功能

### 1. 蓝牙耳机电量实时监控
- 支持监听系统蓝牙连接/断开广播、电池电量变化广播，以及 `BluetoothHeadset` 厂商事件（如 `+IPHONEACCEV`）与反射电量兜底读取。
- 前台服务常驻运行，自动将耳机连接状态、设备名称与电量实时同步到状态栏实况胶囊、应用主页和桌面小组件。
- 支持 **断开连接防抖延迟**（3 秒 / 5 秒 / 10 秒可调），耳机瞬断重连时保留胶囊，避免频繁闪烁。

### 2. 胶囊便签
- 随时输入简短提醒并固定在状态栏实时窗胶囊与桌面小组件中，支持长内容自动截断适配状态栏胶囊宽度。
- 便签内容持久化保存，一键发送或红色按钮清空内容并关闭常驻通知。
- 针对软键盘弹出做了 `adjustResize` 与动态底部间距适配，输入时不遮挡内容与操作按钮。

### 3. 实况通知自定义配色（设置页）
- **蓝牙电量胶囊** 与 **胶囊便签** 支持独立自定义颜色。
- 内置 8 款常用预设色，并提供状态栏迷你胶囊实时预览（自动按背景亮度切换深/浅文字）。
- 支持自定义调色弹窗：提供 **R / G / B 滑块**、**`#RRGGBB` 十六进制色值输入** 与一键 **恢复默认**，修改后对正在运行的实况通知实时生效。

### 4. Liquid Glass 液态玻璃界面与动效
- 基于原生 Compose 光学玻璃库 [`io.github.kyant0:backdrop`](https://github.com/Kyant0/AndroidLiquidGlass) 打造通透折射玻璃质感。
- 悬浮式液态水滴底部导航栏（监控 / 便签 / 设置），支持点击与阻尼拖拽切换，搭配预热 `HorizontalPager` 与柔和 S 曲线页面切换动效。
- 支持浅色 / 深色 / 跟随系统主题模式，以及「流动水光背景」节能开关。

### 5. Jetpack Glance 桌面小组件
- `NoteWidget`：在桌面同步展示蓝牙耳机电量与胶囊便签内容。
- `FishTankWidget`：轻量桌面鱼缸装饰小组件。
- 支持在设置页一键手动刷新全部桌面小组件。

---

## 技术栈

| 模块 | 技术选型 |
| :--- | :--- |
| 开发语言 | Kotlin `2.2.10`（全项目纯 Kotlin 代码 + Kotlin DSL 构建脚本） |
| UI 框架 | Jetpack Compose (BOM `2025.10.00`) + Material 3 |
| 液态玻璃渲染 | `io.github.kyant0:backdrop` `1.0.6`（基于 Android GPU `RuntimeShader` / AGSL） |
| 实况通知兼容 | `androidx.core:core-ktx` `1.17.0`（原生 `setRequestPromotedOngoing` / `setShortCriticalText`） |
| 桌面小组件 | Jetpack Glance `1.1.0` (`glance-appwidget` + `glance-material3`) |
| 架构与状态 | Repository + `StateFlow` + `ViewModel` + `SharedPreferences` |
| 后台能力 | `ForegroundService` (`connectedDevice` / `specialUse`) + `BroadcastReceiver` |
| 构建环境 | Android Gradle Plugin `9.1.0` / `compileSdk 36` / `targetSdk 36` / `minSdk 26` |

---

## 项目结构

```text
fishtank/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/fishtank/
│       │   │   ├── bluetooth/
│       │   │   │   └── BluetoothUtils.kt             # 蓝牙连接状态、电量与厂商事件解析
│       │   │   ├── data/
│       │   │   │   ├── EarbudState.kt                # 耳机状态数据模型
│       │   │   │   └── FishTankRepository.kt         # 状态流、设置项与自定义颜色持久化
│       │   │   ├── notification/
│       │   │   │   └── LiveCapsuleNotifications.kt   # One UI / Android 16+ 实况胶囊通知构建
│       │   │   ├── receiver/
│       │   │   │   ├── BluetoothReceiver.kt          # 蓝牙广播接收入口
│       │   │   │   └── FishTankReceiver.kt           # 鱼缸小组件广播接收器
│       │   │   ├── service/
│       │   │   │   ├── BatteryMonitorService.kt      # 蓝牙电量监控前台服务与防抖处理
│       │   │   │   └── NoteService.kt                # 胶囊便签前台服务
│       │   │   ├── ui/
│       │   │   │   ├── MainActivity.kt               # 主入口、Pager 与液态玻璃底栏
│       │   │   │   ├── MainViewModel.kt              # 页面状态与设置项交互逻辑
│       │   │   │   ├── components/
│       │   │   │   │   ├── DampedDragAnimation.kt    # 水滴阻尼弹簧与拖拽交互动画
│       │   │   │   │   └── LiquidGlassComponents.kt  # 液态玻璃卡片、底栏、水光背景与按钮
│       │   │   │   ├── screens/
│       │   │   │   │   ├── MonitorScreen.kt          # 监控页（电量玻璃球与服务控制）
│       │   │   │   │   ├── NoteScreen.kt             # 胶囊便签编辑页
│       │   │   │   │   └── SettingsScreen.kt         # 设置页（主题、防抖、配色与权限入口）
│       │   │   │   └── theme/                        # 颜色、排版与主题配置
│       │   │   └── widget/
│       │   │       ├── FishTankWidget.kt             # 鱼缸桌面小组件
│       │   │       ├── NoteWidget.kt                 # 电量与便签桌面小组件
│       │   │       └── WidgetUpdater.kt              # Glance 小组件统一刷新工具
│       │   └── res/                                  # 图标资源与小组件 XML 配置
│       └── test/java/com/example/fishtank/
│           └── FishTankLogicTest.kt                  # 蓝牙电量、文本截断与色值解析单元测试
├── gradle/
│   └── libs.versions.toml
├── build.gradle.kts
└── settings.gradle.kts
```

---

## 三星 One UI 实况通知使用说明

在 Android 16+ / 三星 One UI 9 设备上获得完整的状态栏「实时窗」胶囊体验，建议完成以下配置：

1. 安装应用后，在首页或 **设置 → 实况通知与权限** 中授予 **通知权限** 和 **附近设备（蓝牙）权限**。
2. 如系统未默认放行第三方应用的实时通知，可在手机 **系统设置 → 开发者选项** 中开启 **「适用于所有应用的实时通知」**，并在 **实况通知（实时窗）设置** 中允许本应用。
3. 在应用详情的 **电池** 选项中设为 **「不受限制」**，避免后台电量监控服务被系统回收。

---

## 构建与测试

```bash
# 运行单元测试
./gradlew :app:testDebugUnitTest

# 构建 Debug APK
./gradlew :app:assembleDebug
```

> 说明：为兼容已有安装包覆盖升级与桌面小组件数据保留，当前 `applicationId` 保持为 `com.example.myapplication2`，代码包名与命名空间已统一为 `com.example.fishtank`。

---

## 权限说明

- `POST_NOTIFICATIONS` / `POST_PROMOTED_NOTIFICATIONS`：展示常驻通知与 Android 16+ 实况胶囊通知
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_CONNECTED_DEVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`：维持蓝牙电量监控与便签前台服务
- `BLUETOOTH_CONNECT`（及 Android 11 以下兼容权限 `BLUETOOTH`、`BLUETOOTH_ADMIN`）：读取已连接蓝牙耳机名称与实时电量

---

## 致谢

- **AI 协作开发**：本项目由 [Google Antigravity](https://github.com/google-antigravity)（基于 Google Gemini）辅助完成架构重构、One UI 9 实况通知适配、液态玻璃界面与功能迭代。
- **液态玻璃视觉灵感与组件**：感谢 [`Kyant0/AndroidLiquidGlass`](https://github.com/Kyant0/AndroidLiquidGlass)（`backdrop`）以及 `FlClash`（`prism_ui`）提供的液态玻璃交互与动效参考。
