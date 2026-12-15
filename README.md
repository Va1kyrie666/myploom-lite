# My Ploom Lite

Ploom AURA 的第三方客户端。Android、iOS 和 H5 通过本地蓝牙查看设备状态与使用记录，并切换加热配方。

| 版本 | 技术 | 入口 |
|---|---|---|
| Android | Android 8.0+，Kotlin / Jetpack Compose | [android/](android/) · [构建 APK](#android) |
| iOS | iOS 17+，SwiftUI / CoreBluetooth | [ios/](ios/) · [IPA 自签完整教程](#ipa-自签完整教程) |
| H5 | HTML / CSS / JavaScript，Web Bluetooth | [打开网页版](https://ploom.sanup.cn:4433/#device) · [h5/](h5/) · [浏览器要求与运行方式](#h5) |

My Ploom Lite 与日本烟草产业株式会社（JT）及 Ploom 无隶属或授权关系。面向年满 20 岁的 AURA 设备所有人，用于管理自己的设备。项目不提供烟草制品销售或分发，以 [MIT](LICENSE) 许可发布。权利人可通过 [Issues](../../issues) 联系维护者。

## 功能

| 功能 | Android | iOS | H5 |
|---|---|---|---|
| 蓝牙配对 | 配对动画和设备扫描 | 配对动画和设备扫描 | 配对引导和浏览器设备选择器 |
| 断线恢复 | 自动和手动重连 | 自动和手动重连 | 页面运行时尝试重连，跨页面恢复取决于浏览器授权 |
| 设备状态 | 电量、充电动效、电池健康、设备信息 | 电量、充电动效、电池健康、设备信息 | 电量、充电、设备状态和设备开放的信息 |
| 机身配色 | 官方与旧版预览配色 | 官方与旧版预览配色 | 机身配色预览 |
| 找机 | 震动与信号强度 | 震动与信号强度 | 震动 |
| 加热 | 出厂、官方三档、IQOS 风味对照、自定义、曲线与时间线 | 出厂、官方三档、IQOS 风味对照、自定义、曲线与时间线 | 出厂、官方三档、IQOS 风味对照、自定义配方 |
| 加热记录 | 最近 8 次本地记录，含预热、步进、结束和中断 | 当次加热时间线 | — |
| 最近 7 天 | 使用次数、柱状图和每日明细 | 使用次数、柱状图和每日明细 | 使用次数、柱状图和每日明细 |
| 固件 | 版本和升级前条件检查 | 当前版本和升级前条件检查 | 显示设备回报的固件版本 |
| 通知与小组件 | 电量和固件提醒、桌面组件 | 低电量提醒、可选 WidgetKit 组件 | 页面内状态 |
| 开发者工具 | 配方、协议和 GATT 实验台 | 标定读取与诊断报告 | — |

统计从应用观察到同一连接内的使用开始和回到待机后计数。首次安装会显示零次，记录到完整会话后才会增加。各平台的使用记录独立保存在本地。逐口数暂未提供。

### 加热与外观

- 「IQOS 风味对照」是 AURA 兼容烟弹的试验配方，属于独立的界面选项。协议写入以 AURA 柔和配方为基底，把主保持段调整为 245 °C、231 秒，其余段沿用柔和配方。原生版启用开发者功能后可在加热页选择。固件回报的是 AURA 槽位，重新连接后应以设备能确认的配方状态为准。 [AURA 模式规格](https://www.jti.co.jp/investors/library/press_releases/20250527_J01.html) · [AURA 烟弹兼容表](https://www.clubjt.jp/brand-site/ploom/support/faq/2404/)
- 自定义加热以官方预设为基底，界面支持调整保持段。改配方会写入设备，请在取出烟弹、AURA 待机时操作。原生版曲线按设定时长绘制，冷却和换段用灰色区间标识。
- iOS 在 AURA 充电、预热或加热期间暂时停用模式写入。切换前拔掉 AURA 的充电线，等设备待机，并保持 App 已连接。
- Android 加热记录保存在本机，可查看每次观察到的时间和步进。只有观察到加热开始、进入使用并回到待机，才会在记录中标为完整。断开连接或退出中途的记录会标为不完整。
- Android 和 iOS 用黄色液态玻璃显示充电，电量确认 100% 时为绿色，未充电且电量在 20% 或以下时为红色。iOS 顶部卡片默认跟随设备的充电、预热、加热和待机状态，充电液面横跨整张卡片。
- 常规机身包括曜石黑、玫瑰金、海军蓝、月光银和冰川白。 [JT 首发目录](https://www.jt.com/media/news/2025/0527_E01.html) · [冰川白](https://www.jti.co.jp/news/20260630_01.html)
- 日本限定包括琥珀黄、皇家铜、水漾绿、暮光紫和艳粉色。 [JT 日本整机配色总表](https://www.jti.co.jp/news/20260907_01.html)
- 已核实的海外限定包括绯红、电光青和都市极光。机身颜色仅影响应用预览。 [绯红](https://www.ploom.it/it/shop/prodotti/dispositivi/ploom-aura-crimson-red-limited-edition) · [电光青](https://www.ploom.az/en/shop/products/devices/ploom-aura-teal-electric-pop) · [都市极光](https://www.hr.ploom.com/en/products/products/devices/ploom-aura-urban-borealis)

## 界面截图

截图来自实际运行的预览版界面。部分页面使用演示电量和使用记录。

### Android Preview 8

在 Android 15 模拟器中截取。充电图展示姿态预览，统计页展示尚未记录完整加热时的界面。

| 设备 | 充电 | 加热 | 统计 |
|---|---|---|---|
| <img src="docs/screenshots/android-device.png" alt="Android 设备页和机身颜色" width="205"> | <img src="docs/screenshots/android-charging.png" alt="Android 液态玻璃充电姿态预览" width="205"> | <img src="docs/screenshots/android-heat.png" alt="Android 加热模式和自定义曲线入口" width="205"> | <img src="docs/screenshots/android-usage.png" alt="Android 七天统计" width="205"> |

| 欢迎 | 登记设备 | 连接教程 | 蓝牙配对 |
|---|---|---|---|
| <img src="docs/screenshots/android-welcome.png" alt="Android 欢迎页" width="205"> | <img src="docs/screenshots/android-register.png" alt="Android 序列号登记" width="205"> | <img src="docs/screenshots/android-guide.png" alt="Android AURA 连接教程" width="205"> | <img src="docs/screenshots/android-pairing.png" alt="Android 蓝牙配对" width="205"> |

[自定义曲线截图](docs/screenshots/android-custom-curve.png) · [加热记录截图](docs/screenshots/android-history.png)

### iOS Preview 4

在 iPhone 模拟器中截取。设备页显示充电动效的姿态预览，统计页使用演示数据。

| 设备 | 加热 | 统计 | 配对 |
|---|---|---|---|
| <img src="docs/screenshots/ios-device.png" alt="iOS 设备页的全卡液态充电预览" width="205"> | <img src="docs/screenshots/ios-heat.png" alt="iOS 加热曲线与加热记录" width="205"> | <img src="docs/screenshots/ios-usage.png" alt="iOS 七天统计和每日明细" width="205"> | <img src="docs/screenshots/ios-pairing.png" alt="iOS 配对教程中的蓝灯慢闪提示" width="205"> |

[查看 App 实录配对动画](docs/pairing-guide.gif)

### H5 Preview 4

在 Chromium 的手机尺寸视口中截取。设备与加热页使用模拟的蓝牙回包，统计页使用演示数据。

| 设备 | 加热 | 统计 | 配对 |
|---|---|---|---|
| <img src="docs/screenshots/h5-device.png" alt="H5 设备页" width="205"> | <img src="docs/screenshots/h5-heat.png" alt="H5 加热模式选择与曲线" width="205"> | <img src="docs/screenshots/h5-usage.png" alt="H5 七天统计与每日明细" width="205"> | <img src="docs/screenshots/h5-pairing.png" alt="H5 配对引导和浏览器要求" width="205"> |

## 快速开始

### Android

使用 JDK 17 和 Android SDK 35。用 Android Studio 打开 `android/`，也可从根目录运行以下命令。

```sh
cd android
cp local.properties.example local.properties
# 在 local.properties 中设置 sdk.dir
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release 签名可使用 `android/keystore/release.jks`，并设置 `PLOOM_STORE_PASSWORD`、`PLOOM_KEY_ALIAS`、`PLOOM_KEY_PASSWORD`。

### iOS

#### IPA 自签完整教程

**准备材料**

准备 `MyPloomLite-iOS-Preview-4-Unsigned.ipa`、运行 iOS 17 或更新版本的 iPhone、一根能传输数据的 USB 线，以及你自己的 Apple 账户。免费账户可以使用。下面用 Sideloadly 在 Mac 或 Windows 完成签名与安装。Windows 先按下载页指引装好网页版 iTunes 与 iCloud。 [Sideloadly 下载与依赖](https://sideloadly.io/) · [Apple Personal Team 说明](https://developer.apple.com/help/account/basics/about-your-developer-account/)

**首次安装**

1. 用 USB 连接并解锁 iPhone。首次连接时，在 Mac 的 Finder 或 Windows 的 iTunes 里打开这台 iPhone，再在手机上选择「信任此电脑」并输入锁屏密码。
2. 打开 Sideloadly，把整个 `.ipa` 文件拖入窗口。在 **iDevice** 选你的 iPhone，再填写 **Apple Account**。首次签名保留默认应用标识 `com.va1kyrie.myploomlite.ios`。若签名工具提示已被占用并要求修改，记下实际使用的 Bundle ID，后续更新沿用它。
3. 选择 **Apple ID Sideload** 安装方式并点 **Start**。按工具提示完成 Apple 账户验证，包括需要时的双重认证，保持 USB 连接直到工具显示安装完成。 [Sideloadly 安装说明](https://sideloadly.io/)
4. 如需开启开发者模式，在 iPhone 打开「设置 → 隐私与安全性 → 开发者模式」，打开后选择重新启动。重启解锁后再次确认「打开」。若设置里暂时没有该项，可先完成一次签名安装，再回到设置查找。 [Apple 开发者模式指南](https://developer.apple.com/documentation/xcode/enabling-developer-mode-on-a-device)
5. 若打开时提示「不受信任的开发者」，在「设置 → 通用 → VPN 与设备管理 → 开发者 App」点选签名账户，按屏幕提示信任，然后重新打开 My Ploom Lite。首次进入 App 后完成年龄及协议确认、序列号登记和蓝牙授权。 [Sideloadly 信任开发者说明](https://sideloadly.io/faq)

**续签和更新**

免费 Personal Team 的开发描述文件自签发起有 7 天有效期。续签或升级时，用原 Apple 账户和原 Bundle ID 把同一份或新版 IPA 覆盖安装。保留手机上的旧 App，可继续使用本机登记和统计。 [Apple 描述文件有效期](https://developer.apple.com/help/account/basics/about-your-developer-account/) · [Sideloadly 覆盖安装](https://sideloadly.io/faq)

**常见问题**

| 现象 | 处理方法 |
|---|---|
| 工具列表里没有 iPhone | 保持手机解锁，确认 Finder 或 iTunes 能看到设备和已完成信任，必要时换一根数据线或换 USB 口。 |
| App 已安装但系统提示需要开发者模式 | 完成上述第 4 步的开启、重启与重启后的确认。 |
| 提示描述文件无效或过期 | 确认手机与电脑使用正确的系统时间，用原 Apple 账户和 Bundle ID 重新签名，选择实际要安装的 iPhone。 |
| 提示免费账号名额已满 | 检查此设备上的自签 App 名额和账户的 App ID 名额。已有 My Ploom Lite 可用原标识覆盖，避免为同一应用新建标识。 |
| App 能打开但提示蓝牙不可用 | 在「设置 → 隐私与安全性 → 蓝牙」允许 My Ploom Lite 访问，开启系统蓝牙并让 AURA 蓝灯慢闪。 |

签名工具报告具体错误时，可以对照对应错误条目。 [Sideloadly 排错手册](https://sideloadly.io/faq)

#### 用 Xcode 签名并运行

1. 在 Mac 上打开 `ios/MyPloomLite.xcodeproj`，在 Xcode 的 **Settings → Accounts** 添加自己的 Apple 账户。
2. 选择 **MyPloomLite** scheme 和 app target，进入 **Signing & Capabilities**，勾选 **Automatically manage signing**，在 **Team** 选择你的团队或 **Personal Team**。若 Xcode 提示 Bundle ID 已注册，改成你自己唯一且后续会继续使用的 ID。
3. 连接并信任 iPhone，在 Xcode 的运行设备列表中选择它，点 **Run**。如果 Xcode 提示开发者模式，完成上面首次安装第 4 步后再次运行。 [Apple 真机运行指南](https://developer.apple.com/documentation/xcode/running-your-app-on-simulated-or-physical-devices)

#### 从源码生成待自签的 IPA

```sh
cd ios
build_dir="$(mktemp -d)"
xcodebuild -project MyPloomLite.xcodeproj -scheme MyPloomLite \
  -configuration Release -destination 'generic/platform=iOS' \
  -derivedDataPath "$build_dir/build" CODE_SIGNING_ALLOWED=NO build
mkdir "$build_dir/Payload"
ditto "$build_dir/build/Build/Products/Release-iphoneos/MyPloomLite.app" \
  "$build_dir/Payload/MyPloomLite.app"
ditto -c -k --keepParent "$build_dir/Payload" MyPloomLite-iOS-Preview-4-Unsigned.ipa
rm -r "$build_dir"
```

默认 IPA 使用基础应用 scheme。需要桌面小组件时，在 Xcode 选择 `MyPloomLiteWithWidget`，为宿主和小组件分别设置签名，并在两个目标上配置同一个 App Group。若调整组标识，也需要同步两个目标的 `PLOOM_WIDGET_APP_GROUP`。

### H5

- **连接 AURA**。Android 推荐 Chrome，iPhone 和 iPad 使用 Bluefy。macOS、Windows 和 ChromeOS 可用支持 Web Bluetooth 的 Chromium 浏览器。 [Chrome Web Bluetooth 指南](https://developer.chrome.com/docs/capabilities/bluetooth) · [浏览器兼容表](https://developer.mozilla.org/en-US/docs/Web/API/Bluetooth/requestDevice#browser_compatibility)
- **访问地址**。部署时通过 HTTPS 打开。电脑本机开发可通过 `http://localhost` 或 `http://127.0.0.1`。手机访问电脑的普通 HTTP 局域网地址时，可打开页面，但蓝牙连接需要换成 HTTPS。 [安全上下文](https://developer.mozilla.org/en-US/docs/Web/Security/Defenses/Secure_Contexts)
- **浏览器授权**。AURA 蓝灯慢闪后，点击网页上的连接按钮，在浏览器设备选择器中选中你的 AURA。页面在前台时意外断线会尝试自动重连一次。若失败，可点「重新连接」或再次选择设备。浏览器支持 `getDevices()` 且保留授权时，重新打开页面后也可手动恢复已有授权。 [设备选择与授权](https://developer.mozilla.org/en-US/docs/Web/API/Bluetooth/requestDevice) · [已授权设备](https://developer.mozilla.org/en-US/docs/Web/API/Bluetooth/getDevices)

运行本机预览，无需安装前端依赖：

```sh
python3 -m http.server 8080 --bind 127.0.0.1 --directory h5
```

打开 [http://localhost:8080](http://localhost:8080)。要在手机上连接 AURA，可把 `h5/` 作为静态站点部署到你的 HTTPS 服务。

连接 AURA 后，打开「加热」页，选中配方后点写入。写入前取出烟弹、拔掉 AURA 的充电线并让设备待机。页面在收到提交回执、确认生效来源和配方槽位后报告结果。重连后只按设备回报的槽位显示，柔和、IQOS 风味对照或自定义配方的实际内容须以当次写入确认结果为准。

#### 在 iPhone 和 iPad 上用 Bluefy 连接

1. 从 App Store 安装 Bluefy，打开系统蓝牙，并在首次提示时允许 Bluefy 使用蓝牙。 [下载 Bluefy](https://apps.apple.com/cn/app/bluefy-web-ble-browser/id1492822055)
2. 在 Bluefy 的地址栏打开 [My Ploom Lite H5](https://ploom.sanup.cn:4433/#device)。
3. 让 AURA 的蓝灯慢闪，在网页点「连接 AURA」，然后在 Bluefy 的附近设备列表中选择 Ploom AURA。连接完成后，在「设备」页查看电量和状态，在「加热」页选择配方。 [Bluefy 官方连接指南](https://bluefy.app/guide.html)

点「连接 AURA」后没有弹出列表时，确认系统蓝牙已开启，并在「设置 → 隐私与安全性 → 蓝牙」允许 Bluefy。返回 Bluefy 重新打开网页后再连接。

#### 用 Docker 部署 H5

将 `MyPloomLite-H5-Preview-4-Docker-amd64.tar.gz` 复制到 x86_64 部署机器，再导入并启动。镜像架构为 `linux/amd64`。

```sh
docker load -i MyPloomLite-H5-Preview-4-Docker-amd64.tar.gz
docker run -d --name myploom-h5 -p 127.0.0.1:8080:80 myploom-lite-h5:preview-4
curl -fsS http://127.0.0.1:8080/healthz
```

在同一台机器设置反向代理时，把 HTTPS 域名的请求转发到 `http://127.0.0.1:8080`。若反向代理也运行在 Docker 中，将两者放在同一 Docker 网络，并从代理转发到 `http://myploom-h5:80`。手机请用 HTTPS 域名访问页面后再连接蓝牙。

从源码构建时，在仓库根目录执行 `docker buildx build --platform linux/amd64 --load -t myploom-lite-h5:preview-4 h5`，然后用上面的 `docker run` 启动。

### AURA 第一次配对

1. 原生 App 按提示确认年龄与协议，输入机身前盖内侧的 19 位序列号。序列号留在本机。
2. 退出已经连接 AURA 的官方 App，拔掉 AURA 的充电线，打开再合上顶部滑盖。
3. 趁白灯还亮，按住灯条下方的按键区约 5–10 秒，直到蓝灯慢闪。
4. 在 App 点击搜索，或在 H5 点击连接。允许蓝牙权限并选择设备。
5. 等电量或设备状态回报后，再使用设备相关操作。可用演示模式预览界面。

## 技术与隐私

- `android/` 保存 Gradle 与 Compose 工程，`ios/` 保存 Xcode、SwiftUI 与可选 WidgetKit 工程，`h5/` 保存可直接部署的静态网页。
- 原生客户端通过本地 BLE 与 AURA 通信。H5 通过网页地址加载代码和资源，后续设备通信使用浏览器蓝牙权限。
- 无账号、分析 SDK 或崩溃上报。应用设置、机身配色、电量缓存及使用统计，分别存放在应用本地存储或当前网站的浏览器存储中。
- 协议以 AURA 固件 `M1.0008_G4` 的实测和公开实现为基础。iOS 预览版已在 iPhone 16 安装并打开欢迎页，H5 已通过 Chromium 模拟蓝牙连接验证。iOS 与 H5 的 AURA 实机连接仍待验证。各版本目前只读取固件信息，升级写入尚未实现。
- [Android 架构](docs/ARCHITECTURE.md) · [AURA 协议](docs/PROTOCOL.md) · [第三方许可与移植明细](NOTICE.md)

## 致谢

协议层参考了 [ploom-rs](https://github.com/buttovvskiii/ploom-rs)（MIT OR Apache-2.0），包括帧结构、状态码、官方预设、标定换算和回读事务。项目源码以 [MIT](LICENSE) 许可发布。

[va1kyrie.com](https://va1kyrie.com) · [linux.do](https://linux.do)
