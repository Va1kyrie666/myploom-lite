# My Ploom Lite

一个**只跑本地蓝牙**的 Ploom AURA 第三方 Android 客户端：看电量、改加热曲线、记录加热过程，
不需要账号、不连服务器、不上传任何数据。

Kotlin + Jetpack Compose，Android 8.0+。中英双语，全深色界面。

> 非官方项目。与日本烟草产业株式会社（JT）、Ploom 品牌及其关联公司没有任何隶属、授权、
> 合作或背书关系。

---

## ⚠️ 免责声明（请先读完）

1. **本项目是非官方、个人自用的第三方客户端**，不是 JT / Ploom 的产品，也不代表它们。
2. **不提供任何烟草制品、烟弹或加热材料的销售与分发**，不提供任何内容订阅服务。
3. **不含固件镜像，不具备刷写固件的能力**。请不要用它做任何可能导致设备变砖或加热失控的操作。
4. **改加热曲线有真实风险**：可能导致过热、口感异常或设备损坏。写入前请确认设备是空机、
   未插弹、不在加热状态，风险由使用者自行承担。
5. 本项目**没有账号系统，不联网、不上传**。所有数据只保存在手机本机的应用私有目录里。
6. 仅限**设备所有人**用于自有设备的本地调试与日常使用。请勿用于商业分发、二次售卖或规避厂商
   安全与保修机制。
7. 使用本项目即表示你确认：**已年满 20 岁**，是所连接设备的合法所有人，并自行承担全部后果。

### 关于侵权与下架

本项目是个人技术研究产物，不含任何厂商的代码、图标、字体或固件。协议知识来自公开的开源实现
（见 [NOTICE.md](NOTICE.md)）与本机抓包实测。

**如果任何个人或组织（包括但不限于 JT、Ploom 及其代理）认为本项目侵犯了其权益，请通过
[Issues](../../issues) 或下方联系方式告知，我核实后会立即下架仓库、停止分发，不做任何纠缠。**

---

## 功能

| 模块 | 功能 | 状态 |
|---|---|---|
| 连接 | BLE 扫描 / 配对 / 自动重连 / 手动重连 | ✅ |
| 连接 | 无真机时的「演示设备」模式 | ✅ |
| 电量 | 实时电量、预计可抽支数、电池健康 | ✅ |
| 电量 | 充电状态（充电中 / 未充电 / 未上报） | ✅ |
| 外观 | 开盖 / 合盖 / 充电三态设备视图（可点按预览） | ✅ |
| 加热 | 三档官方模式写入：Delicate / Intense / Battery Saver | ✅ |
| 加热 | 回出厂曲线（Balanced，`A4 00`） | ✅ |
| 加热 | 加热曲线台阶图（°C 轴、时长轴、冷却段标注） | ✅ |
| 加热 | 加热记录时间线（开始 / 逐段步进 / 结束 / 峰值） | ✅ |
| 加热 | 自定义曲线写入（开发者解锁后）：基底 + 保持温度 240–320 °C + 保持时长 30–255 s | ✅ |
| 设备 | 设备锁开关、找烟杆（RSSI 雷达）、链路信号 | ✅ |
| 设备 | 设备信息（型号 / 序列 / 固件 / 软件版本 / 电池健康 / 上次连接） | ✅ |
| 设备 | 吸烟日志 / 充电日志计数 | ✅ |
| 固件 | 版本检查 + 五项升级前检查 | ✅（**升级写入未实现**） |
| 数据 | 桌面小组件（电量 / 模式） | ✅ |
| 通知 | 电量低于 50% / 20%、新固件可用提醒 | ✅ |
| 工具 | 协议工具：读主配方、38 帧写入、手动发帧、复制诊断报告、收发流水 | ✅（开发者） |
| 工具 | 蓝牙实验台：GATT 枚举、特征读写订阅、协议试错、UUID 覆盖 | ✅（开发者） |
| 界面 | 中 / 英全量双语、用户协议页、序列号位置实拍图 | ✅ |
| 安全 | 连接前的设备登记（只校验位数）、开发者选项 5 秒免责门槛 | ✅ |
| 隐私 | 无账号、无网络权限、无统计与崩溃上报 | ✅ |

---

## 界面截图

### 引导与登记

| 欢迎页 | 用户协议 |
|---|---|
| <img src="docs/screenshots/01-welcome.png" width="260"> | <img src="docs/screenshots/02-terms.png" width="260"> |

| 设备登记（序列号位置实拍图） | 连接教程 |
|---|---|
| <img src="docs/screenshots/03-register.png" width="260"> | <img src="docs/screenshots/04-guide.png" width="260"> |

### 配对

| 配对准备 | 扫描（含演示设备） | 配对完成 |
|---|---|---|
| <img src="docs/screenshots/05-pairing.png" width="240"> | <img src="docs/screenshots/06-scan.png" width="240"> | <img src="docs/screenshots/07-pair-done.png" width="240"> |

### 主界面

| 设备 | 加热 |
|---|---|
| <img src="docs/screenshots/08-device.png" width="280"> | <img src="docs/screenshots/09-heat.png" width="280"> |

| 自定义曲线（开发者） | 固件 |
|---|---|
| <img src="docs/screenshots/13-custom-curve.png" width="280"> | <img src="docs/screenshots/10-firmware.png" width="280"> |

### 设置与开发者

| 设置（上） | 设置（下） | 开发者已解锁 |
|---|---|---|
| <img src="docs/screenshots/11-settings.png" width="240"> | <img src="docs/screenshots/11b-settings-lower.png" width="240"> | <img src="docs/screenshots/11c-settings-unlocked.png" width="240"> |

| 开发者免责（强制 5 秒） | 协议工具 | 蓝牙实验台 |
|---|---|---|
| <img src="docs/screenshots/12-dev-consent.png" width="240"> | <img src="docs/screenshots/14-protocol.png" width="240"> | <img src="docs/screenshots/15-lab.png" width="240"> |

---

## 快速开始

### 环境

- Android Studio（Ladybug 及以上）或命令行 Gradle
- JDK 17、Android SDK 35
- 手机 Android 8.0+，需要蓝牙 4.0（BLE）

### 构建

```bash
# 1. 指向你的 SDK
cp local.properties.example local.properties
# 编辑 sdk.dir=/your/Android/Sdk

# 2. 编译
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

# 3. 安装
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

仓库不含签名文件。要打正式包：把 keystore 放到 `keystore/release.jks`，并设置环境变量
`PLOOM_STORE_PASSWORD` / `PLOOM_KEY_ALIAS` / `PLOOM_KEY_PASSWORD`。没有 keystore 时 release
变体不签名。

### 第一次使用

1. 健康提示 → 勾「已满 20 岁」和「同意用户协议」；
2. 登记设备：掀开前盖看内侧标签，输入 19 位序列号（只在本机校验位数）；
3. 让 AURA 进入配对模式（滑盖开合 + 长按按钮区 5 秒，蓝灯慢闪）；
4. 关闭官方 My Ploom（同一个 AURA 同时只能连一个 App）；
5. 扫描 → 选中设备 → 命名 → 进入设备页。

**手上没有设备？** 扫描列表里会有一项 `Ploom AURA（演示）`，点它可以直接看完整界面 ——
演示模式不建立真实蓝牙通道，所有读写操作都不可用。

---

## 技术说明

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) —— 分层、状态流、写入事务、双语、演示模式
- [docs/PROTOCOL.md](docs/PROTOCOL.md) —— BLE 帧格式、38 帧事务、温度换算、leaflet 映射、判死的路

关键目录：

```
app/src/main/java/com/va1kyrie/myploomlite/
├── ble/     PloomTransport / RealBleTransport / AuraProtocol / PloomModeWriter
├── core/    AppCore（编排）/ AppState（状态）/ DeviceMode / Lang
├── ui/      Compose 界面（欢迎、登记、教程、配对、设备、加热、固件、设置、工具）
├── fw/      版本检查
├── notify/  通知
└── widget/  桌面小组件
```

---

## 开源许可

本项目以 **MIT** 发布，见 [LICENSE](LICENSE)。

协议层参考并移植了开源项目 **ploom-rs**
（[buttovvskiii/ploom-rs](https://github.com/buttovvskiii/ploom-rs)，MIT OR Apache-2.0）：

- 引用了帧结构、命令码、加热段布局、三条官方预设、`getRes` 温度换算、leaflet 映射、
  写入事务顺序的**算法与常量**；
- 仓库里**没有**任何 Rust 源码副本，全部用 Kotlin 重写；
- 逐项对照与改动清单见 [NOTICE.md](NOTICE.md)。

界面、导航、双语、演示模式、设备三态视图、曲线图、加热记录、工具页等均为原创。

---

## 隐私

| 项 | 说明 |
|---|---|
| 账号 | 无 |
| 网络请求 | 无（不申请 INTERNET 权限做业务通信） |
| 数据存放 | 本机 `SharedPreferences`（`ploom_state`），卸载即删 |
| 上传 | 不上传任何数据 |
| 统计 / 崩溃上报 | 无 |
| 权限 | 蓝牙扫描/连接、通知（可选） |

---

## 已知限制

1. 固件**升级写入未实现**，只有版本检查与前置条件检查。
2. 找烟杆只有 RSSI 提示，振铃命令未验证，设备不会响。
3. 加热曲线只支持官方的三条预设与"改保持段"的自定义，不能任意编辑 20 段。
4. 负温度段（-220 / -245 / -255）是设备标志位，界面统一显示为"冷却/标志段"。
5. 协议实现基于固件 `M1.0008_G4` 实测，其他固件版本行为可能不同。

---

## 友情链接

- 我的个人博客：[**va1kyrie.com**](https://va1kyrie.com)
- L 站：[**linux.do**](https://linux.do)
- Web端（快速使用和ios端）：[**ploom.va1kyrie.com**](https://ploom.va1kyrie.com)

---

## 致谢

- [ploom-rs](https://github.com/buttovvskiii/ploom-rs) —— 没有它公开的协议实现，这个项目不会存在。
- Jetpack Compose / AndroidX 团队。
- 所有在论坛里分享抓包经验的人。
