# 第三方代码说明（NOTICE）

本项目的蓝牙协议实现参考并移植了开源项目 **ploom-rs**：

- 仓库：https://github.com/buttovvskiii/ploom-rs
- 作者：buttovvskiii 及贡献者
- 许可：**MIT OR Apache-2.0**（双许可，本项目选择 MIT 分支）
- 用途：非官方 Ploom Aura 桌面/CLI 客户端（Rust + Tauri）

本仓库中**没有任何 ploom-rs 的 Rust 源码副本**，也没有 vendored 依赖。下面列的是"读了哪些、
照着重写了哪些"，属于算法与协议常量的移植，实现语言与结构完全不同。

---

## 一、参考过的上游文件

| 上游文件 | 参考内容 |
|---|---|
| `crates/ploom-protocol/src/frame.rs` | 帧结构 `[LEN][OPCODE][payload]`，`LEN = 1 + payload.len()`；LE 编解码约定 |
| `crates/ploom-protocol/src/opcode.rs` | 命令码常量表（0xA2–0x0A 区间内的查询/写入命令、0xA4 提交、0xA7–0xBA 曲线段、0xBB–0xD8 常量块、0xFB、0xCB–0xCE） |
| `crates/ploom-protocol/src/heating.rs` | 加热段字段布局、三条官方预设曲线数值、`CustomProfile`（以预设为基底改保持温度/时长）的思路 |
| `crates/ploom-protocol/src/calibration.rs` | `getRes(temp, masters)` 温度→加热电阻码的换算、`masters[7]` → leaflet 常量的映射区间 |
| `crates/ploom-core/src/session_ops.rs` | 写入事务的整体顺序（逐段 → 常量块 → 提交 → 回读校验） |
| `crates/ploom-core/src/device.rs` | 连接与回读的调用顺序（非代码复用） |
| `crates/ploom-cli/src/cli.rs` | 仅用于理解命令语义，未移植 |

## 二、移植到本项目的具体位置

| 本项目文件 | 对应上游 | 移植了什么 |
|---|---|---|
| `android/app/.../ble/PloomModeWriter.kt` | `heating.rs` + `calibration.rs` | `getRes()` 温度→电阻码、`leafletConst()` 映射、`Step`/`Preset` 数据结构、Delicate / Intense / Battery Saver 三条预设的段表与常量（`volts` / `thresholds` / `d4` / `d5`）、38 帧序列的组装 |
| `android/app/.../ble/AuraProtocol.kt` | `frame.rs` + `opcode.rs` | `encode()` / `decode()`、命令码常量对象 `Apl` / `Stm`、若干 payload 解析（电量、状态、加热步进、日志计数） |
| `android/app/.../core/AppCore.kt` | `session_ops.rs` | 写入事务的编排顺序与回读校验（A3 读槽号、A2 读当前 profile） |
| `ios/MyPloomLite/AuraProtocol.swift`、`HeatProfile.swift`、`AppModel.swift` | 同上 | Swift 帧编解码、预设、标定换算、写入与模式回读 |
| `h5/aura.mjs` | `frame.rs` + `opcode.rs` | JavaScript 帧编解码、状态与模式查询、震动命令 |

## 三、与原实现的差异（改动清单）

1. **语言与架构重写**：上游用 tokio + `btleplug` 做异步 BLE。本项目分别使用 Android 的 `BluetoothGatt`、iOS 的 CoreBluetooth 和浏览器的 Web Bluetooth。
2. **只保留 AURA 相关子集**：上游同时支持 Ploom X / AURA 等多机型与 CLI/TUI，本项目只实现 AURA
   （Gen4 平台）需要的命令，未移植的参数与命令一律不出现。
3. **段帧的发送节奏**：上游按异步流式发送；本项目改成单帧写入 + 等 GATT 回调 + 600 ms 看门狗，
   忙时回队首重试（见 `RealBleTransport.kt`）。
4. **`getRes` 的取整**：上游沿用 Dart 版 `round`（远离零四舍五入），本项目用
   `kotlin.math.floor(abs(v) + 0.5)` 显式实现同样语义，避免 Kotlin `roundToInt` 的银行家舍入差异。
5. **leaflet 越界处理**：上游遇到未覆盖的 `masters[7]` 区间时行为不明确；本项目显式返回 `null`
   并在界面上拒绝写入，避免下发非法帧。
6. **自定义曲线**：上游 `CustomProfile::new(base, hold_temp_c, hold_secs)` 只有协议层；本项目在
   `PloomModeWriter.custom()` 里实现同样的"只改保持段"策略，并在 UI 上给出 240–320 °C /
   30–255 s 的滑杆与实时曲线预览。
7. **新增部分（完全原创，与上游无关）**：
   - 全部 Compose 界面、导航、中英双语、演示设备模式、开发者选项与 5 秒免责门槛
   - 设备外观三态视图（开盖 / 合盖 / 充电）
   - 加热曲线台阶图（°C 轴 + 冷却段标注）
   - 加热记录时间线、找烟杆、桌面小组件、通知
   - 协议工具页与蓝牙实验台
   - 38 帧顺序中 `0xCB–0xCE` AUTO_START 块的实际字段值按本机实测补全（上游同名字段来源于抓包，
     本项目按实测数据填写）
8. **未使用上游内容**：固件升级逻辑（上游也未实现）、官方 App 的任何资源、图标、文案。

## 四、许可合规

- 上游为 MIT OR Apache-2.0 双许可，本项目按 **MIT** 发布，符合上游条款。
- 上游版权声明保留在 [LICENSE](LICENSE) 文件末尾与本节。
- 若上游作者认为本项目的移植方式不当，请通过 README 中的联系方式提出，本项目会立即下架相关代码。
