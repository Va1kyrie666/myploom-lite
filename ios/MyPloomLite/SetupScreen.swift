import SwiftUI

struct SetupScreen: View {
    @ObservedObject var model: AppModel
    @State private var showingTerms = false
    @State private var ageConfirmed = false
    @State private var termsConfirmed = false
    @State private var serial = ""
    @State private var guideCompleted = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    if !model.accepted { welcome }
                    else if !model.registered { registration }
                    else if !guideCompleted {
                        PairingGuide(model: model) { guideCompleted = true }
                    } else {
                        scanner
                    }
                }
                .frame(maxWidth: 520)
                .frame(maxWidth: .infinity)
                .padding(22)
            }
            .background(Color.ploomBackground)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(model.english ? "中文" : "English") { model.english.toggle() }
                        .accessibilityLabel(model.text("切换为英语", "Switch to Chinese"))
                }
            }
            .sheet(isPresented: $showingTerms) {
                NavigationStack {
                    TermsScreen(model: model)
                        .toolbar {
                            ToolbarItem(placement: .confirmationAction) {
                                Button(model.text("完成", "Done")) { showingTerms = false }
                            }
                        }
                }
            }
        }
    }

    private var welcome: some View {
        VStack(alignment: .leading, spacing: 20) {
            Text("My Ploom Lite").font(.largeTitle.bold()).accessibilityAddTraits(.isHeader)
            Text(model.text("通过本地蓝牙查看 AURA 的状态和使用记录。",
                            "View AURA status and usage through local Bluetooth."))
                .foregroundStyle(.secondary)
            PloomPanel {
                Image("DeviceClosed").resizable().scaledToFit().frame(maxHeight: 195)
                    .frame(maxWidth: .infinity).accessibilityHidden(true)
            }
            PloomPanel {
                Toggle(model.text("我已年满 20 岁，并拥有连接的设备",
                                  "I am at least 20 and own the connected device"), isOn: $ageConfirmed)
                Toggle(model.text("我已阅读并同意用户协议", "I have read and accept the terms"),
                       isOn: $termsConfirmed)
                Button(model.text("阅读用户协议", "Read the terms")) { showingTerms = true }
            }
            Button(model.text("同意并继续", "Agree and continue")) { model.acceptTerms() }
                .buttonStyle(.borderedProminent).disabled(!ageConfirmed || !termsConfirmed)
        }
    }

    private var registration: some View {
        VStack(alignment: .leading, spacing: 20) {
            Text(model.text("登记设备序列号", "Register your device")).font(.largeTitle.bold())
            Text(model.text("找到 AURA 的 19 位序列号。序列号只在此 iPhone 上验证长度。",
                            "Enter AURA’s 19-character serial number. It is checked locally for length."))
                .foregroundStyle(.secondary)
            PloomPanel {
                Image("SerialLocation").resizable().scaledToFit().frame(maxHeight: 200)
                    .accessibilityLabel(model.text("机身序列号位置示意", "Device serial location"))
                TextField(model.text("设备序列号", "Serial number"), text: $serial)
                    .textInputAutocapitalization(.characters).autocorrectionDisabled(true)
                    .keyboardType(.asciiCapable).textFieldStyle(.roundedBorder)
                    .onChange(of: serial) { _, value in serial = model.sanitizedSerial(value) }
                Text("\(serial.count) / 19").font(.caption.monospacedDigit()).foregroundStyle(.secondary)
            }
            Button(model.text("继续", "Continue")) { model.register(serial) }
                .buttonStyle(.borderedProminent).disabled(serial.count != 19)
        }
    }

    private var scanner: some View {
        VStack(alignment: .leading, spacing: 20) {
            Text(model.text("连接 Ploom AURA", "Connect Ploom AURA")).font(.largeTitle.bold())
            Text(model.text("蓝灯慢闪后，在这里开始搜索并选择你的设备。",
                            "When the blue light blinks slowly, scan and select your device."))
                .foregroundStyle(.secondary)
            switch model.link {
            case .scanning, .connecting:
                ProgressView(model.link == .scanning
                             ? model.text("正在搜索…", "Scanning…")
                             : model.text("正在连接…", "Connecting…"))
            case .failed(let message), .unavailable(let message):
                Label(message, systemImage: "exclamationmark.circle").foregroundStyle(.orange)
            default:
                EmptyView()
            }
            if !model.discoveries.isEmpty {
                PloomPanel {
                    ForEach(model.discoveries) { device in
                        Button {
                            model.connect(device)
                        } label: {
                            Label(device.name, systemImage: "bolt.vertical.circle")
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        .disabled(model.link == .connecting)
                    }
                }
            }
            Button(model.text("搜索设备", "Scan for devices")) { model.startScan() }
                .buttonStyle(.borderedProminent)
                .disabled(model.link == .scanning || model.link == .connecting)
            Button(model.text("返回配对教程", "Review the pairing guide")) {
                model.stopScan()
                guideCompleted = false
            }.disabled(model.link == .connecting)
            Button(model.text("使用演示模式", "Try demo mode")) { model.startDemo() }
                .disabled(model.link == .connecting)
        }
    }
}

struct PairingGuide: View {
    @ObservedObject var model: AppModel
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    var done: () -> Void
    @State private var step = 0

    private var steps: [(String, String, String, String)] {
        [
            ("准备 AURA", "Prepare AURA",
             "拔掉充电线，装好前盖。断开之前连接 AURA 的应用，结束正在进行的加热。",
             "Unplug the cable, attach the front panel, and disconnect any app already using AURA."),
            ("开合滑盖并按住按键", "Move the slider and hold the button",
             "打开并合上滑盖。白色灯条仍亮时，按住灯条下方的按键约 5–10 秒。",
             "Open and close the slider. While the white light is on, hold the button below it for about 5–10 seconds."),
            ("蓝灯慢闪时搜索", "Scan when blue blinks slowly",
             "看到蓝灯慢闪就开始搜索，并在 iOS 的提示中允许蓝牙。若灯没有变蓝，重新开合滑盖再试。",
             "Scan as soon as the light blinks blue, and allow Bluetooth in the iOS prompt. If it stays white, try the slider again.")
        ]
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            Text(model.text("AURA 配对教程", "Pairing guide")).font(.largeTitle.bold())
            ProgressView(value: Double(step + 1), total: 3)
                .accessibilityLabel(model.text("步骤 \(step + 1) / 3", "Step \(step + 1) of 3"))
            PloomPanel {
                ZStack(alignment: .trailing) {
                    Image(step == 1 ? "DeviceOpen" : "DeviceClosed")
                        .resizable().scaledToFit().frame(maxHeight: 194)
                        .frame(maxWidth: .infinity)
                        .accessibilityHidden(true)
                    if step == 2 {
                        Capsule().fill(Color.blue).frame(width: 30, height: 7)
                            .phaseAnimator([false, true]) { lamp, dim in
                                lamp.opacity(dim && !reduceMotion ? 0.25 : 1)
                            } animation: { _ in .easeInOut(duration: 0.85) }
                            .shadow(color: .blue, radius: 5)
                            .padding(.trailing, 35)
                            .accessibilityLabel(model.text("蓝灯慢闪", "Slow blinking blue light"))
                    }
                }
                Text(model.text(steps[step].0, steps[step].1)).font(.title3.bold())
                Text(model.text(steps[step].2, steps[step].3)).foregroundStyle(.secondary)
            }
            HStack {
                if step > 0 {
                    Button(model.text("上一步", "Back")) { step -= 1 }
                }
                Spacer()
                Button(step < 2 ? model.text("下一步", "Next") : model.text("继续", "Continue")) {
                    if step < 2 { step += 1 } else { done() }
                }.buttonStyle(.borderedProminent)
            }
        }
    }
}

struct TermsScreen: View {
    @ObservedObject var model: AppModel

    var body: some View {
        ScrollView {
            PloomPanel {
                Text(model.text("设备和使用限制", "Device and acceptable use")).font(.headline)
                Text(model.text("My Ploom Lite 是个人自用的第三方客户端，与 JT 或 Ploom 无隶属或授权关系。仅用于年满 20 岁的设备所有人管理自有设备。应用不销售或分发烟草制品。",
                                "My Ploom Lite is an independent personal-use client with no affiliation with JT or Ploom. It is for device owners aged 20 or older and does not sell or distribute tobacco products."))
                Text(model.text("更改配方会写入设备。应在取出烟弹、设备待机时切换。应用不提供设备固件刷写。",
                                "Changing a profile writes to the device. Remove the stick and wait until it is idle before changing the profile. Firmware flashing is unavailable."))
                Text(model.text("数据和许可", "Data and license")).font(.headline)
                Text(model.text("设置、序列号和使用记录保存在本机。应用通过本地蓝牙工作，无账号或服务器。源码以 MIT 许可发布，蓝牙协议参考 ploom-rs。",
                                "Settings, serial number, and usage records stay on this device. The app uses local Bluetooth, without an account or server. The source is MIT-licensed and credits ploom-rs for protocol research."))
            }.padding(20)
        }
        .background(Color.ploomBackground)
        .navigationTitle(model.text("用户协议与隐私", "Terms and privacy"))
        .navigationBarTitleDisplayMode(.inline)
    }
}
