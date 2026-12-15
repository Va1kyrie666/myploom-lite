# 技术说明（ARCHITECTURE）

一个只有 BLE、没有后端、没有账号的 Android 客户端。本文说明代码怎么分层、状态怎么流动、
以及为什么这么切。

---

## 1. 技术栈

| 层 | 选型 |
|---|---|
| 语言 | Kotlin 2.1.0（JVM 17） |
| UI | Jetpack Compose（BOM 2024.12.01）+ Material 3，全深色 |
| 最低版本 | Android 8.0（API 26），targetSdk 35 |
| 通信 | Android 原生 `BluetoothGatt`（无第三方 BLE 库） |
| 持久化 | `SharedPreferences`（单文件 `ploom_state`） |
| 构建 | Gradle 8.9 + AGP 8.7.3 |

没有网络权限请求，没有账号体系，没有 Crash 上报 SDK，没有统计 SDK。

---

## 2. 目录结构

```
android/app/src/main/java/com/va1kyrie/myploomlite/
├── MainActivity.kt            入口：主题、状态初始化、通知权限
├── core/
│   ├── AppCore.kt             单例门面：持有状态 + 传输，编排所有协议动作
│   ├── AppState.kt            全局状态（Compose State + SharedPreferences 落盘）
│   ├── DeviceMode.kt          AURA 的三档模式 + 出厂（与 0x3E 回读号对应）
│   └── Lang.kt                全局语言开关与 s(zh, en) 取词
├── ble/
│   ├── PloomTransport.kt      传输接口（便于替换/模拟）
│   ├── RealBleTransport.kt    GATT 连接、FIFO 写入队列、通知分发、勘探
│   ├── AuraProtocol.kt        帧编解码 + 命令码常量 + payload 解析
│   ├── PloomModeWriter.kt     温度→电阻码、leaflet 映射、38 帧序列、预设与自定义曲线
│   ├── GattConfig.kt          服务/特征 UUID（可被实验台覆盖）
│   └── BleExplorer.kt         实验台用的独立扫描/连接/读写器
├── ui/
│   ├── PloomApp.kt            顶层导航：引导门 → 主界面四 Tab + 子路由
│   ├── IntroScreen.kt         年龄确认 + 用户协议勾选 + 语言切换
│   ├── EulaScreen.kt          用户协议与免责声明（含 MIT 全文）
│   ├── SerialGateScreen.kt    设备登记（序列号位数校验 + 位置实拍图）
│   ├── AuraSetupScreen.kt     6 步连接教程
│   ├── PairingFlow.kt         配对流程（含演示设备）
│   ├── DashboardScreen.kt     设备页
│   ├── HeatScreen.kt          加热页（模式 / 曲线 / 记录 / 自定义曲线）
│   ├── FirmwareScreen.kt      固件页
│   ├── SettingsScreen.kt      设置页 + 设备信息页 + 开发者免责弹窗
│   ├── ModeTestScreen.kt      协议工具（读写配方、手动发帧）
│   ├── BleLabScreen.kt        蓝牙实验台
│   ├── DeviceView.kt          设备三态外观卡
│   ├── ModeSection.kt         加热模式卡
│   ├── CurveCharts.kt         温度台阶图
│   ├── Components.kt          通用组件（卡片、按钮、电量环、雷达、曲线）
│   ├── ZoomImageDialog.kt     全屏看图
│   └── theme/Theme.kt         配色与排版
├── fw/FirmwareManager.kt      版本检查与升级前检查项（升级本身未实现）
├── notify/PloomNotifier.kt    通知渠道与电量/固件提醒
└── widget/PloomWidget.kt      桌面小组件
```

---

## 3. 分层与数据流

```
        ┌──────────────────────────── Compose UI ────────────────────────────┐
        │ 读 AppCore.state（Compose State）→ 自动重组                        │
        │ 调 AppCore.xxx() → 发帧 / 落盘 / 刷组件                            │
        └───────────────▲───────────────────────────────┬────────────────────┘
                        │ state                          │ 命令
        ┌───────────────┴───────────────┐   ┌────────────▼────────────────────┐
        │ AppState（唯一真相源）          │   │ AppCore（编排层）                │
        │ - 连接/电量/状态/步进           │◄──┤ - writeMode / activateFactory    │
        │ - 配方、回读号、写入进度        │   │ - probe / startAutoWatch         │
        │ - 日志与帧流水（调试）          │   │ - 帧回调 handleFrame()           │
        └───────────────┬───────────────┘   └────────────┬────────────────────┘
                        │ SharedPreferences               │ ByteArray 帧
                        ▼                                 ▼
                 ploom_state（落盘）            PloomTransport → RealBleTransport
                                                          │ GATT write / notify
                                                          ▼
                                                      Ploom AURA
```

- **UI 不直接碰 GATT**：所有动作走 `AppCore`，所有读状态走 `AppState`。
- **AppCore 是单例 object**，持有 `AppState` 与 `PloomTransport`，方便实验台/通知/小组件共用。
- **回调在主线程**：`RealBleTransport` 把 GATT 回调 post 到主 Looper，`AppCore.handleFrame()` 直接改状态。

---

## 4. 写入事务（最关键的一条链路）

`AppCore.writeMode(preset)` 和 `AppCore.activateFactoryMode()` 使用同一组提交与回读状态：

```
0) 前置：写入预设时，读取当前连接的 A5 标定表（20 个值，最多请求两次）
1) 组装：PloomModeWriter.frames(preset, masters) → List<ByteArray>（38 帧）；切回出厂只发 A4 00
         - 第 0 段带 0x01 前缀，每段以 0xFF 结尾
         - 0xCB 的 leaflet 由 masters[7] 决定；映射不到直接拒绝
2) 发送：按原有 60ms 间隔将帧加入 GATT 写入队列
3) 校验：收到 A4 的受理回执后，用 A2 读取生效来源；已下载配方生效时，再用 A3 校验槽号
```

握手发出后才开放模式操作，读写期间禁用重复操作。请求帧完成 GATT 发送后才开始计算设备回应超时。
确认生效后持久化写入记录。断开连接时取消待发送帧和回读，清理当前连接的标定及模式状态。

---

## 5. 状态机：连接与设备姿态

`deviceState` 来自 `0x31` 的最高有效状态位，`0x00` 和 `0x40` 均归一为待机。

| 值 | 含义 | 设备视图 |
|---|---|---|
| 0 | 待机 | 合盖 |
| 1 | 自动加热触发 | 开盖 |
| 2 | 预热中 | 合盖 |
| 4 | 使用中 | 合盖 + HEATING 角标 |
| 8 | 进入充电 | 充电外观 |

当前 BLE 会话从 `0x34` 的第二个数据字节确认充电状态（0–6 接入充电线，7 未接入）。
`0x31` 的状态 8 也能确认进入充电。短帧、未知模式和其余 `0x31` 状态不改变充电状态，断开蓝牙后重置为未知。
自动姿态在确认充电时使用 `CHARGING`，其次 `deviceState == 1 → OPEN`，其余 `CLOSED`。
[充电推送与状态依据](https://github.com/buttovvskiii/ploom-rs/blob/ddf543f5145073db5ba26ba923b912983ea156d0/docs/PROTOCOL.md#10-charging-detection)

---

## 6. 写入链路之外的功能

| 功能 | 实现要点 |
|---|---|
| 电量 / 可抽支数 | 用标准 BLE 电量特征或 `0x3C` 确认百分比。读取失败显示未知或上次同步值 |
| 电池健康 | `0x33` 返回 0–100，≥90 判良好 |
| 设备锁 | 通过机身操作。锁图案上报无法确认当前是否锁定 |
| 震动找机 | 发送 `0x79` 启停烟杆震动和闪灯，根据 `0x7A` 显示状态。关闭弹窗或 30 秒后请求停止。链路 RSSI 提供辅助定位 |
| 加热记录 | 按设备状态及步进生成时间线，本机保留最近 8 条。断连或进程退出中断的记录标为不完整 |
| 七天使用统计 | 同一真实连接中确认进入使用并回到待机后，按手机上的完成日期记一次 |
| 自动观测 | 冷机采样 → 检测到加热 → 采集 → 结束后把报告复制到剪贴板 |
| 固件 | 只读 `0x2A28` 版本 + 五项升级前检查；升级流程未实现 |
| 桌面小组件 | 直接读 `SharedPreferences`，不依赖 Compose |

---

## 7. 双语

`core/Lang.kt`：

```kotlin
object Lang { var en by mutableStateOf(false); fun set(v: Boolean) { en = v } }
fun s(zh: String, en: String) = if (Lang.en) en else zh
```

- `Lang.en` 是 Compose State，任何调用 `s()` 的组合函数都会在切换语言时重组。
- 选择落盘到 `ploom_state` 的 `langEn`。
- 数据型文案（预设名、模式名）在 `DeviceMode` / `PloomModeWriter.Preset` 里同时保留中英文。

---

## 8. 演示模式

没有真机时也能看完整界面：

- 配对页扫描列表里，**只在没扫到任何 AURA 时**出现 `Ploom AURA（演示）`。
- 点击后不建立任何 GATT 连接，只置 `demoMode = true` 并填入占位信息。
- 主界面角标显示 `DEMO`，顶部标签显示"演示"，所有写入/读取按钮保持禁用（`connected == false`）。
- `demoMode` 持久化，解除配对时清除。

---

## 9. 安全检查

| 位置 | 做法 |
|---|---|
| 序列号登记 | 只校验长度与字符集（19 位字母数字），不联网、不上传、不比对 |
| 写入门控 | 未连接、写入中、leaflet 越界、标定表缺失，四种情况都拒绝 |
| 开发者选项 | 免责声明强制阅读 5 秒；可随时重新锁上 |
| 固件 | 不提供刷写能力，也不含固件镜像 |
| 权限 | 只申请蓝牙扫描/连接与通知，不申请定位（API 31+）、不申请网络 |

---

## 10. 已知限制

1. 配方写入依赖当前连接的标定表（A5），首次写入时会等待设备回读。
2. 负温度段（-220 / -245 / -255）是设备标志位，界面按对应时长标出冷却或换段区间。纵轴以 °C 显示有正温度设定的区段。
3. 自定义曲线只改"保持段"，其余段沿用基底预设；超出 240–320 °C / 30–255 s 会被夹紧。
4. 固件升级只有检查与前置条件，没有写入实现。
5. 震动找机会等待设备上报状态，超时时显示未确认。
