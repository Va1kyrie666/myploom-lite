import Network
import SwiftUI

struct SettingsScreen: View {
    @ObservedObject var model: AppModel
    @State private var showGuide = false
    @State private var showRename = false
    @State private var showUnlock = false
    @State private var unlockReady = false
    @State private var showForget = false
    @State private var newName = ""

    var body: some View {
        List {
            Section(model.text("设备", "Device")) {
                NavigationLink {
                    deviceDetails
                } label: {
                    Label(model.text("设备信息", "Device info"), systemImage: "info.circle")
                }
                NavigationLink {
                    FirmwareDetails(model: model)
                } label: {
                    Label(model.text("固件", "Firmware"), systemImage: "cpu")
                }
                Button {
                    model.reconnect()
                } label: {
                    Label(model.text("重新连接", "Reconnect"), systemImage: "arrow.clockwise")
                }.disabled(model.demo || model.link == .ready || model.link == .connecting)
                Button {
                    showGuide = true
                } label: {
                    Label(model.text("AURA 配对教程", "Pairing guide"), systemImage: "questionmark.circle")
                }
            }
            Section(model.text("偏好设置", "Preferences")) {
                Picker(selection: $model.english) {
                    Text("简体中文").tag(false)
                    Text("English").tag(true)
                } label: {
                    Label(model.text("语言", "Language"), systemImage: "globe")
                }
                Toggle(isOn: Binding(get: { model.notificationsEnabled }, set: model.setNotifications)) {
                    Label(model.text("低电量提醒", "Low battery alerts"), systemImage: "bell")
                }
                NavigationLink {
                    TermsScreen(model: model)
                } label: {
                    Label(model.text("用户协议与隐私", "Terms and privacy"), systemImage: "doc.text")
                }
            }
            Section(model.text("高级", "Advanced")) {
                Button {
                    if model.developerUnlocked { model.setDeveloperUnlocked(false) }
                    else { unlockReady = false; showUnlock = true }
                } label: {
                    Label(model.developerUnlocked
                          ? model.text("锁定开发者选项", "Lock developer options")
                          : model.text("解锁开发者选项", "Unlock developer options"),
                          systemImage: model.developerUnlocked ? "lock.open" : "lock")
                }
                if model.developerUnlocked {
                    NavigationLink {
                        DiagnosticsScreen(model: model)
                    } label: {
                        Label(model.text("蓝牙诊断", "Bluetooth diagnostics"), systemImage: "waveform.path")
                    }
                }
                Button(role: .destructive) { showForget = true } label: {
                    Label(model.demo ? model.text("退出演示", "Exit demo") :
                            model.text("解除连接", "Forget device"), systemImage: "link.badge.plus")
                }
            }
            Section {
                Text("My Ploom Lite · iOS").font(.footnote).foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, alignment: .center)
                    .listRowBackground(Color.clear)
            }
        }
        .scrollContentBackground(.hidden)
        .background(Color.ploomBackground)
        .navigationTitle(model.text("设置", "Settings"))
        .sheet(isPresented: $showGuide) {
            NavigationStack {
                ScrollView { PairingGuide(model: model) { showGuide = false }.padding(22) }
                    .background(Color.ploomBackground)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button(model.text("关闭", "Close")) { showGuide = false }
                        }
                    }
            }
        }
        .sheet(isPresented: $showUnlock) { unlockSheet }
        .alert(model.text("解除连接？", "Forget this device?"), isPresented: $showForget) {
            Button(model.text("取消", "Cancel"), role: .cancel) {}
            Button(model.text("确认", "Forget"), role: .destructive) { model.forgetDevice() }
        } message: {
            Text(model.text("再次使用时需要重新连接，已保存的统计会保留。",
                            "Pair again to reconnect. Saved usage will remain."))
        }
    }

    private var deviceDetails: some View {
        List {
            Section(model.text("设备", "Device")) {
                LabeledContent(model.text("名称", "Name"), value: model.deviceName)
                LabeledContent(model.text("型号", "Model"), value: model.deviceModel)
                LabeledContent(model.text("厂商", "Manufacturer"), value: model.deviceInfo["manufacturer"] ?? "—")
                LabeledContent(model.text("设备序列号", "Device serial"), value: model.deviceInfo["serial"] ?? "—")
                LabeledContent(model.text("本机登记", "Local registration"), value: model.registeredSerial)
                Button(model.text("修改名称", "Rename")) {
                    newName = model.deviceName
                    showRename = true
                }
            }
            Section(model.text("状态", "Status")) {
                LabeledContent(model.text("电池健康", "Battery health"), value: model.batteryHealth.map { "\($0)%" } ?? "—")
                LabeledContent(model.text("待同步使用日志", "Pending use logs"), value: model.smokingLogs.map(String.init) ?? "—")
                LabeledContent(model.text("待同步充电日志", "Pending charging logs"), value: model.chargingLogs.map(String.init) ?? "—")
            }
        }
        .scrollContentBackground(.hidden)
        .background(Color.ploomBackground)
        .navigationTitle(model.text("设备信息", "Device info"))
        .navigationBarTitleDisplayMode(.inline)
        .alert(model.text("修改设备名称", "Rename device"), isPresented: $showRename) {
            TextField(model.text("设备名称", "Device name"), text: $newName)
            Button(model.text("取消", "Cancel"), role: .cancel) {}
            Button(model.text("保存", "Save")) { model.rename(newName) }
        }
    }

    private var unlockSheet: some View {
        NavigationStack {
            ScrollView {
                PloomPanel {
                    Text(model.text("自定义加热配方会写入实际设备。切换前取出烟弹，并确认设备已回到待机。",
                                    "Custom profiles are written to the physical device. Remove the stick and wait until AURA is idle before changing the profile."))
                    Button(model.text("确认并解锁", "Confirm and unlock")) {
                        model.setDeveloperUnlocked(true)
                        showUnlock = false
                    }.buttonStyle(.borderedProminent).disabled(!unlockReady)
                    if !unlockReady {
                        Text(model.text("阅读说明后可继续", "Read the instructions to continue"))
                            .font(.caption).foregroundStyle(.secondary)
                    }
                }.padding(20)
            }
            .background(Color.ploomBackground)
            .navigationTitle(model.text("开发者选项", "Developer options"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(model.text("取消", "Cancel")) { showUnlock = false }
                }
            }
            .task {
                do {
                    try await Task.sleep(for: .seconds(5))
                    unlockReady = true
                } catch is CancellationError {
                    // Closing the sheet cancels its remaining reading time.
                } catch {
                    unlockReady = false
                }
            }
        }
    }
}

private struct FirmwareDetails: View {
    @ObservedObject var model: AppModel
    @State private var hasNetwork: Bool?
    @State private var monitoringWasEnabled = false
    @State private var battery: Int?
    @State private var freeBytes: Int?
    @State private var networkMonitor: NWPathMonitor?

    var body: some View {
        List {
            Section(model.text("设备当前版本", "Current device version")) {
                Text(model.deviceInfo["software"] ?? model.deviceInfo["firmware"] ?? model.text("等待设备上报", "Waiting for device"))
                Text(model.text("本版可查看设备报告的版本。新固件的检查与安装请使用官方工具。",
                                "This build shows the revision reported by AURA. Use the official companion to check for and install firmware releases."))
                    .font(.footnote).foregroundStyle(.secondary)
            }
            Section(model.text("升级前条件", "Update readiness")) {
                check(model.text("设备已连接", "Device connected"), model.link == .ready)
                check(model.text("设备电量至少 50%", "Device battery at least 50%"), model.batteryLive ? model.battery.map { $0 >= 50 } : nil)
                check(model.text("手机电量至少 20%", "Phone battery at least 20%"), battery.map { $0 >= 20 })
                check(model.text("可用空间至少 1 MB", "At least 1 MB available"), freeBytes.map { $0 >= 1_048_576 })
                check(model.text("系统网络可用", "Network available"), hasNetwork)
            }
        }
        .scrollContentBackground(.hidden)
        .background(Color.ploomBackground)
        .navigationTitle(model.text("固件", "Firmware"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            monitoringWasEnabled = UIDevice.current.isBatteryMonitoringEnabled
            UIDevice.current.isBatteryMonitoringEnabled = true
            let level = UIDevice.current.batteryLevel
            battery = level >= 0 ? Int(level * 100) : nil
            freeBytes = try? URL(fileURLWithPath: NSHomeDirectory()).resourceValues(forKeys: [.volumeAvailableCapacityKey]).volumeAvailableCapacity
            let monitor = NWPathMonitor()
            monitor.pathUpdateHandler = { path in
                DispatchQueue.main.async { hasNetwork = path.status == .satisfied }
            }
            networkMonitor = monitor
            monitor.start(queue: DispatchQueue(label: "ploom.local.networkStatus"))
        }
        .onDisappear {
            UIDevice.current.isBatteryMonitoringEnabled = monitoringWasEnabled
            networkMonitor?.cancel()
            networkMonitor = nil
        }
    }

    private func check(_ title: String, _ ready: Bool?) -> some View {
        LabeledContent(title) {
            Text(ready.map { $0 ? model.text("满足", "Ready") : model.text("未满足", "Not ready") }
                 ?? model.text("未确认", "Unavailable"))
        }
    }
}

private struct DiagnosticsScreen: View {
    @ObservedObject var model: AppModel

    var body: some View {
        List {
            Section(model.text("已知遥测", "Known telemetry")) {
                Button(model.text("读取设备标定", "Read device calibration")) { model.readDeviceCalibration() }
                    .disabled(!model.profileWritable)
                if !model.calibration.isEmpty {
                    Text(model.calibration.map(String.init).joined(separator: " · "))
                        .font(.caption.monospaced()).textSelection(.enabled)
                }
                Button(model.text("读取当前模式", "Read current profile")) { model.refreshMode() }
                    .disabled(model.link != .ready || model.modeBusy)
            }
            Section(model.text("本机日志", "Local events")) {
                ForEach(Array(model.events.enumerated()), id: \.offset) { event in Text(event.element) }
                if !model.events.isEmpty {
                    ShareLink(item: model.events.joined(separator: "\n")) {
                        Label(model.text("导出日志", "Export events"), systemImage: "square.and.arrow.up")
                    }
                }
            }
        }
        .scrollContentBackground(.hidden)
        .background(Color.ploomBackground)
        .navigationTitle(model.text("蓝牙诊断", "Bluetooth diagnostics"))
    }
}
