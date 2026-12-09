# FishTank（电子鱼缸 / skyline）

![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.0%2B%20%7C%20One%20UI%209-3DDC84?logo=android&logoColor=white)
![Built with Google Antigravity](https://img.shields.io/badge/Built%20with-Google%20Antigravity%20(Gemini)-4285F4?logo=googlegemini&logoColor=white)

一个使用 **100% 纯 Kotlin + Jetpack Compose** 编写的原生 Android 小工具应用，融合 **Liquid Glass（液态玻璃）** 视觉风格与 **Android 16+ / 三星 One UI 实况通知（Live Updates / 实时窗）** 能力，将蓝牙耳机电量、置顶便签与便签历史固定在状态栏胶囊和桌面小组件中，同时全面适配手机、折叠屏与平板大屏。

## 核心功能

### 1. 蓝牙耳机电量实时监控
- 支持监听系统蓝牙 A2DP / HFP / LE Audio 音频配置文件连接态、系统广播、`BluetoothHeadset` 厂商事件（如 `+IPHONEACCEV`）及反射电量兜底读取。
- 支持 **跨设备切换自动断开清理** 与轻量后台状态巡检兜底：耳机切换至其他设备或关闭蓝牙时，经过防抖延迟（3 / 5 / 10 秒可调）后自动清除状态栏实况胶囊并同步刷新桌面小组件。
- 启用 `FOREGROUND_SERVICE_IMMEDIATE`，连接与更新即时生效。

### 2. 胶囊便签与历史记录
- 随时输入简短提醒并**零延迟秒出**固定到状态栏实况胶囊与桌面小组件，自动截断适配状态栏胶囊宽度。
- 自动记录最近 **12 条便签历史及时间戳**（自动去重，点「清除内容」仅关闭置顶胶囊不丢历史）；支持在便签页点击历史记录一键回填、单条删除或一键清空。
- 软键盘弹出采用 `adjustResize` + `derivedStateOf` 防抖适配，输入流畅无遮挡。

### 3. 实况通知自定义配色（设置页）
- **蓝牙电量胶囊** 与 **胶囊便签** 支持独立自定义颜色。
- 内置 8 款常用预设色，并提供状态栏迷你胶囊实时预览（自动按背景亮度切换深/浅文字）。
- 支持自定义调色弹窗：提供 **R / G / B 滑块**、**`#RRGGBB` 十六进制色值输入** 与一键 **恢复默认**，修改后对正在运行的实况通知与桌面小组件实时生效。

### 4. Liquid Glass 液态玻璃 UI 与平板/折叠屏自适应
- 基于原生 Compose 光学玻璃库 [`io.github.kyant0:backdrop`](https://github.com/Kyant0/AndroidLiquidGlass) 打造通透折射玻璃质感，并对绘制期水光背景、大卡片与静止态着色器做了深度帧率优化（Release 开启 R8 裁剪后安装包约 **3.6 MB**）。
- **手机竖屏（`< 600dp`）**：悬浮液态水滴底部导航栏 + `HorizontalPager` 柔和 S 曲线左右滑切。
- **平板 / 折叠屏 / 横屏（`≥ 600dp`）**：底栏自动切换为**右下角悬浮竖向液态玻璃胶囊**（贴合右手拇指热区，支持点按与上下水滴拖拽 + `VerticalPager` 纵轴滑切）；宽屏（`≥ 840dp` 或横屏）自动启用监控双栏、类 iPad 便签与历史双栏、设置页 Bento 双栏布局。
- 支持浅色 / 深色 / 跟随系统主题模式，以及「流动水光背景」节能开关。

### 5. Jetpack Glance 桌面小组件
- **耳机电量与便签历史**（4×2，支持自由缩放）与 **耳机与便签（紧凑）**（2×2，支持自由缩放）：响应式展示蓝牙耳机实时电量、置顶便签与最近 1~5 条便签历史，并自动跟随主题模式与自定义胶囊配色。
- 支持分区点击直达（点上半部分进监控页、点下半部分进便签页），并内置 Android 12+ 真实布局预览图。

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
| 构建与优化 | AGP `9.1.0` / `compileSdk 36` / `targetSdk 36` / `minSdk 26` / Release R8 代码与资源裁剪 |

---

## 项目结构

```text
fishtank/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/fishtank/
│       │   │   ├── bluetooth/
│       │   │   │   └── BluetoothUtils.kt             # 蓝牙 A2DP/HFP/LE Audio 连接态与电量解析
│       │   │   ├── data/
│       │   │   │   ├── EarbudState.kt                # 耳机状态数据模型
│       │   │   │   └── FishTankRepository.kt         # 状态流、便签历史、设置项与配色持久化
│       │   │   ├── notification/
│       │   │   │   └── LiveCapsuleNotifications.kt   # One UI / Android 16+ 实况胶囊通知构建
│       │   │   ├── receiver/
│       │   │   │   ├── BluetoothReceiver.kt          # 蓝牙状态与配置文件广播入口
│       │   │   │   └── FishTankReceiver.kt           # 紧凑桌面小组件广播接收器
│       │   │   ├── service/
│       │   │   │   ├── BatteryMonitorService.kt      # 蓝牙电量监控前台服务、防抖与连接巡检
│       │   │   │   └── NoteService.kt                # 胶囊便签前台服务（零延迟直发）
│       │   │   ├── ui/
│       │   │   │   ├── MainActivity.kt               # 主入口、自适应底栏/右下侧栏与 Pager 容器
│       │   │   │   ├── MainViewModel.kt              # 页面状态与设置项交互逻辑
│       │   │   │   ├── components/
│       │   │   │   │   ├── AdaptiveLayout.kt         # 手机/折叠屏/平板窗口断点与边距规格
│       │   │   │   │   ├── DampedDragAnimation.kt    # 水滴阻尼弹簧与拖拽交互动画
│       │   │   │   │   └── LiquidGlassComponents.kt  # 液态玻璃卡片、底栏、右下侧栏与水光背景
│       │   │   │   ├── screens/
│       │   │   │   │   ├── MonitorScreen.kt          # 监控页（支持平板双栏）
│       │   │   │   │   ├── NoteScreen.kt             # 便签编辑与历史页（支持平板双栏）
│       │   │   │   │   └── SettingsScreen.kt         # 设置页（支持平板 Bento 双栏与调色弹窗）
│       │   │   │   └── theme/                        # 颜色、排版与主题配置
│       │   │   └── widget/
│       │   │       ├── FishTankWidget.kt             # 紧凑版电量与便签历史小组件
│       │   │       ├── NoteWidget.kt                 # 完整版电量与便签历史小组件
│       │   │       └── WidgetUpdater.kt              # Glance 小组件统一刷新工具
│       │   └── res/                                  # 图标资源、小组件预览布局与 XML 配置
│       └── test/java/com/example/fishtank/
│           └── FishTankLogicTest.kt                  # 蓝牙、便签历史、色值与平板断点单元测试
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

# 构建 R8 优化版 Release APK
./gradlew :app:assembleRelease
```

> 说明：为兼容已有安装包覆盖升级与桌面小组件数据保留，当前 `applicationId` 保持为 `com.example.myapplication2`，代码包名与命名空间已统一为 `com.example.fishtank`。

---

## 权限说明

- `POST_NOTIFICATIONS` / `POST_PROMOTED_NOTIFICATIONS`：展示常驻通知与 Android 16+ 实况胶囊通知
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_CONNECTED_DEVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`：维持蓝牙电量监控与便签前台服务
- `BLUETOOTH_CONNECT`（及 Android 11 以下兼容权限 `BLUETOOTH`、`BLUETOOTH_ADMIN`）：读取已连接蓝牙耳机名称与实时电量
- `RECEIVE_BOOT_COMPLETED`：设备重启或应用覆盖更新后自动恢复已置顶的便签与蓝牙电量监控服务

---

## 致谢

- **AI 协作开发**：本项目由 [Google Antigravity](https://github.com/google-antigravity)（基于 Google Gemini）辅助完成架构重构、One UI 9 实况通知适配、液态玻璃界面、性能优化与平板自适应迭代。
- **液态玻璃视觉灵感与组件**：感谢 [`Kyant0/AndroidLiquidGlass`](https://github.com/Kyant0/AndroidLiquidGlass)（`backdrop`）以及 `FlClash`（`prism_ui`）提供的液态玻璃交互与动效参考。
