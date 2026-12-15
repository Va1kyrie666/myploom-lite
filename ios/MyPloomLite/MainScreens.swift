import Charts
import SwiftUI

private enum MainPalette {
    static let background = Color(red: 17 / 255, green: 18 / 255, blue: 20 / 255)
    static let surface = Color(red: 26 / 255, green: 28 / 255, blue: 31 / 255)
    static let raised = Color(red: 36 / 255, green: 38 / 255, blue: 42 / 255)
    static let outline = Color(red: 52 / 255, green: 54 / 255, blue: 58 / 255)
    static let ink = Color(red: 244 / 255, green: 241 / 255, blue: 235 / 255)
    static let muted = Color(red: 165 / 255, green: 167 / 255, blue: 170 / 255)
    static let brass = Color(red: 218 / 255, green: 181 / 255, blue: 116 / 255)
    static let highlight = Color(red: 241 / 255, green: 215 / 255, blue: 162 / 255)
    static let mint = Color(red: 118 / 255, green: 205 / 255, blue: 162 / 255)
}

private struct MainPage<Content: View>: View {
    let title: String
    @ViewBuilder var content: Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text(title)
                    .font(.largeTitle.weight(.semibold))
                    .accessibilityAddTraits(.isHeader)
                content
            }
            .frame(maxWidth: 650)
            .padding(.horizontal, 20)
            .padding(.top, 22)
            .padding(.bottom, 28)
            .frame(maxWidth: .infinity)
        }
        .background(MainPalette.background.ignoresSafeArea())
        .foregroundStyle(MainPalette.ink)
        .tint(MainPalette.brass)
    }
}

private struct MainCard<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            content
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(MainPalette.surface, in: RoundedRectangle(cornerRadius: 20))
        .overlay {
            RoundedRectangle(cornerRadius: 20).strokeBorder(MainPalette.outline)
        }
    }
}

private struct MainHeading: View {
    let title: String
    let icon: String

    var body: some View {
        Label(title, systemImage: icon)
            .font(.headline)
            .symbolRenderingMode(.hierarchical)
            .foregroundStyle(MainPalette.ink)
            .accessibilityAddTraits(.isHeader)
    }
}

private struct MainAction: View {
    let title: String
    let icon: String
    var detail: String? = nil
    var accent: Color = MainPalette.brass
    let action: () -> Void

    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 8) {
                Image(systemName: icon)
                    .font(.body.weight(.medium))
                    .foregroundStyle(accent)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(.subheadline.weight(.semibold))
                    if let detail {
                        Text(detail).font(.caption).foregroundStyle(MainPalette.muted)
                    }
                }
            }
            .frame(maxWidth: .infinity, minHeight: 55, alignment: .leading)
            .padding(13)
            .background(MainPalette.surface, in: RoundedRectangle(cornerRadius: 16))
            .overlay { RoundedRectangle(cornerRadius: 16).strokeBorder(MainPalette.outline) }
            .opacity(isEnabled ? 1 : 0.52)
        }
        .buttonStyle(.plain)
    }
}

private struct MainBadge: View {
    let text: String
    let icon: String
    let color: Color

    var body: some View {
        Label(text, systemImage: icon)
            .font(.caption.weight(.medium))
            .foregroundStyle(color)
            .padding(.horizontal, 9)
            .padding(.vertical, 6)
            .background(color.opacity(0.09), in: Capsule())
            .overlay { Capsule().strokeBorder(color.opacity(0.24)) }
    }
}

private struct MainLog: View {
    let title: String
    let icon: String
    let entries: [String]
    var emptyMessage: String? = nil
    var initiallyExpanded = false

    @State private var expanded = false

    var body: some View {
        MainCard {
            DisclosureGroup(isExpanded: $expanded) {
                if !entries.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        ForEach(Array(entries.enumerated()), id: \.offset) { _, entry in
                            Text(entry)
                                .font(.caption.monospaced())
                                .foregroundStyle(MainPalette.muted)
                                .textSelection(.enabled)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.top, 12)
                } else if let emptyMessage {
                    Text(emptyMessage)
                        .font(.subheadline)
                        .foregroundStyle(MainPalette.muted)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.top, 10)
                }
            } label: {
                MainHeading(title: title, icon: icon)
            }
        }
        .onAppear { expanded = initiallyExpanded }
    }
}

private extension BodyColor {
    var mainStart: Color { Color(red: red, green: green, blue: blue) }
    var mainEnd: Color { Color(red: endRed, green: endGreen, blue: endBlue) }
    var mainGradient: LinearGradient {
        LinearGradient(colors: [mainStart, mainEnd], startPoint: .top, endPoint: .bottom)
    }
}

private enum MainPose: String, CaseIterable {
    case closed = "DeviceClosed"
    case open = "DeviceOpen"
    case charging = "DeviceCharging"

    var next: MainPose? {
        switch self {
        case .closed: .open
        case .open: .charging
        case .charging: nil
        }
    }

    func title(_ english: Bool) -> String {
        switch self {
        case .closed: english ? "Lid closed" : "滑盖合上"
        case .open: english ? "Lid open" : "滑盖打开"
        case .charging: english ? "Plugged in" : "接入充电线"
        }
    }
}

private struct MainShellMask: Shape {
    let pose: MainPose

    func path(in rect: CGRect) -> Path {
        func point(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
            CGPoint(x: rect.minX + x / 560 * rect.width, y: rect.minY + y / 1753 * rect.height)
        }

        var path = Path()
        if pose == .charging {
            path.move(to: point(0, 0))
            for (x, y) in [(560.0, 0.0), (560, 1523), (375, 1523), (345, 1538), (315, 1549),
                           (275, 1555), (225, 1546), (0, 1546)] {
                path.addLine(to: point(x, y))
            }
            path.closeSubpath()
            path.addRect(CGRect(origin: point(153, 524), size: CGSize(
                width: rect.width * 16 / 560, height: rect.height * 171 / 1753
            )))
        } else {
            path.addRect(rect)
            path.addRect(CGRect(origin: point(141, 538), size: CGSize(
                width: rect.width * 14 / 560, height: rect.height * 176 / 1753
            )))
        }
        return path
    }
}

private struct MainDeviceArt: View {
    let pose: MainPose
    let color: BodyColor

    private var render: some View {
        Image(pose.rawValue).resizable()
    }

    var body: some View {
        render
            .overlay {
                if color != .silver {
                    render
                        .saturation(0)
                        .overlay { color.mainGradient.blendMode(.multiply) }
                        .compositingGroup()
                        .mask {
                            render.mask { MainShellMask(pose: pose).fill(style: FillStyle(eoFill: true)) }
                        }
                }
            }
            .aspectRatio(560.0 / 1753.0, contentMode: .fit)
            .accessibilityHidden(true)
    }
}

private enum MainDeviceActivity: Equatable {
    case demo, offline, waiting, idle, autoStart, preheating, heating
    case charging(full: Bool)
    case warning(Int)

    init(ready: Bool, demo: Bool, charging: Bool?, status: Int?, heating: Bool, battery: Int?) {
        if demo {
            self = .demo
        } else if !ready {
            self = .offline
        } else if let status, status == 0x10 || status == 0x20 {
            self = .warning(status)
        } else if charging == true {
            self = .charging(full: battery == 100)
        } else if status == 0x02 {
            self = .preheating
        } else if status == 0x04 || heating {
            self = .heating
        } else if status == 0x01 {
            self = .autoStart
        } else {
            self = status == nil ? .waiting : .idle
        }
    }

    var isCharging: Bool {
        if case .charging = self { return true }
        return false
    }

    var heatTint: Color? {
        switch self {
        case .preheating: MainPalette.brass
        case .heating: Color(red: 1, green: 0.58, blue: 0.35)
        default: nil
        }
    }
}

private struct MainHeatGlow: View {
    let tint: Color
    let preheating: Bool
    let animated: Bool

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 24, paused: !animated)) { timeline in
            let duration = preheating ? 3.4 : 2.4
            let phase = animated ? timeline.date.timeIntervalSinceReferenceDate
                .truncatingRemainder(dividingBy: duration) / duration : 0
            let breath = (1 - cos(2 * .pi * phase)) * 0.5
            Canvas { context, size in
                let center = CGPoint(x: size.width * 0.79, y: size.height * (preheating ? 0.72 : 0.47))
                let radius = max(size.width, size.height) * (preheating ? 0.41 : 0.53)
                let tintStrength = preheating ? 0.25 + 0.10 * breath : 0.37 + 0.13 * breath
                context.fill(Path(CGRect(origin: .zero, size: size)), with: .radialGradient(
                    Gradient(stops: [
                        .init(color: tint.opacity(tintStrength), location: 0),
                        .init(color: tint.opacity(tintStrength * 0.46), location: 0.48),
                        .init(color: tint.opacity(0), location: 1)
                    ]), center: center, startRadius: 0, endRadius: radius
                ))
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

private enum MainBatteryTone: Equatable {
    case charging, full, low

    var tint: Color {
        switch self {
        case .charging: Color(red: 1, green: 0.83, blue: 0.40)
        case .full: MainPalette.mint
        case .low: Color(red: 0.99, green: 0.39, blue: 0.37)
        }
    }
}

private struct MainBatteryGlass: View {
    let tone: MainBatteryTone
    let level: Int?
    let animated: Bool

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30, paused: !animated)) { timeline in
            let time = timeline.date.timeIntervalSinceReferenceDate
            let phase = animated ? time.truncatingRemainder(dividingBy: 2.8) / 2.8 : 0
            Canvas { context, size in
                let bounds = CGRect(origin: .zero, size: size)
                let tint = tone.tint
                let angle = 2 * Double.pi * phase
                let shimmer = (1 - cos(angle)) * 0.5
                context.fill(Path(bounds), with: .linearGradient(
                    Gradient(stops: [
                        .init(color: tint.opacity(0.10), location: 0),
                        .init(color: tint.opacity(0.05), location: 0.44),
                        .init(color: tint.opacity(0.24), location: 1)
                    ]), startPoint: .zero, endPoint: CGPoint(x: size.width, y: size.height * 0.75)
                ))

                let halo = CGPoint(x: size.width * (0.79 + 0.06 * shimmer), y: size.height * 0.3)
                context.fill(Path(bounds), with: .radialGradient(
                    Gradient(colors: [tint.opacity(0.28 + shimmer * 0.08), tint.opacity(0)]),
                    center: halo, startRadius: 0, endRadius: max(size.width, size.height) * 0.85
                ))

                if let level, level > 0 {
                    let fraction = min(CGFloat(level) / 100, 1)
                    let surfaceY = size.height * (1 - fraction)
                    let clearance = min(fraction, 1 - fraction) * size.height
                    let amplitude = min(9, clearance * 0.52)
                    var surface = Path()
                    var liquid = Path()
                    for step in 0...48 {
                        let across = CGFloat(step) / 48
                        let span = Double(across) * 2 * .pi
                        let swell = 0.76 * sin(span - angle) + 0.24 * sin(2 * span + angle)
                        let point = CGPoint(x: size.width * across, y: surfaceY + amplitude * swell)
                        if step == 0 {
                            surface.move(to: point)
                            liquid.move(to: point)
                        } else {
                            surface.addLine(to: point)
                            liquid.addLine(to: point)
                        }
                    }
                    liquid.addLine(to: CGPoint(x: size.width, y: size.height))
                    liquid.addLine(to: CGPoint(x: 0, y: size.height))
                    liquid.closeSubpath()
                    context.fill(liquid, with: .linearGradient(
                        Gradient(stops: [
                            .init(color: tint.opacity(0.52), location: 0),
                            .init(color: tint.opacity(0.25), location: 0.45),
                            .init(color: tint.opacity(0.49), location: 1)
                        ]),
                        startPoint: CGPoint(x: 0, y: max(0, surfaceY - amplitude)),
                        endPoint: CGPoint(x: size.width * 0.2, y: size.height)
                    ))
                    context.stroke(surface, with: .linearGradient(
                        Gradient(colors: [tint.opacity(0.65), .white.opacity(0.70), tint.opacity(0.85)]),
                        startPoint: CGPoint(x: 0, y: surfaceY),
                        endPoint: CGPoint(x: size.width, y: surfaceY)
                    ), lineWidth: 1.6)
                }

                context.fill(Path(bounds), with: .linearGradient(
                    Gradient(stops: [
                        .init(color: .black.opacity(0.39), location: 0),
                        .init(color: .black.opacity(0.28), location: 0.39),
                        .init(color: .clear, location: 0.72)
                    ]), startPoint: .zero, endPoint: CGPoint(x: size.width, y: 0)
                ))

                let rim = Path(roundedRect: bounds.insetBy(dx: 1.5, dy: 1.5), cornerRadius: 22.5)
                context.stroke(rim, with: .linearGradient(
                    Gradient(colors: [tint.opacity(0.86), .white.opacity(0.18), tint.opacity(0.49)]),
                    startPoint: .zero, endPoint: CGPoint(x: size.width, y: size.height)
                ), lineWidth: 1.6)
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

struct DeviceScreen: View {
    @ObservedObject var model: AppModel
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var preview: MainPose?
    @State private var sheet: DeviceSheet?
    @State private var vibrationRequested = false

    private enum DeviceSheet: String, Identifiable {
        case colors, find, info
        var id: String { rawValue }
    }

    private var ready: Bool {
        if case .ready = model.link { return true }
        return false
    }

    private var isConnecting: Bool {
        switch model.link {
        case .scanning, .connecting: true
        default: false
        }
    }

    private var modelName: String { model.deviceModel.isEmpty ? "Ploom AURA" : model.deviceModel }
    private var deviceName: String { model.deviceName.isEmpty ? modelName : model.deviceName }
    private var liveBattery: Bool { ready && model.batteryLive && !model.demo }

    private var activity: MainDeviceActivity {
        MainDeviceActivity(
            ready: ready, demo: model.demo, charging: model.charging,
            status: model.deviceStatus, heating: model.heating,
            battery: liveBattery ? model.battery : nil
        )
    }

    private var actualPose: MainPose {
        if ready && !model.demo && model.charging == true { return .charging }
        if ready && model.deviceStatus == 1 { return .open }
        return .closed
    }

    private var connection: (title: String, icon: String, tint: Color) {
        if model.demo { return (model.text("演示", "Demo"), "play.circle", MainPalette.brass) }
        switch model.link {
        case .ready: return (model.text("已连接", "Connected"), "link", MainPalette.mint)
        case .scanning: return (model.text("正在搜索", "Scanning"), "dot.radiowaves.left.and.right", MainPalette.brass)
        case .connecting: return (model.text("连接中", "Connecting"), "link", MainPalette.brass)
        default: return (model.text("未连接", "Offline"), "link", MainPalette.muted)
        }
    }

    private var connectionProblem: String? {
        switch model.link {
        case .unavailable(let message), .failed(let message): return message
        default: return nil
        }
    }

    var body: some View {
        MainPage(title: deviceName) {
            HStack(alignment: .center, spacing: 12) {
                if deviceName != modelName {
                    Text(modelName).font(.subheadline).foregroundStyle(MainPalette.muted)
                }
                Spacer(minLength: 0)
                MainBadge(text: connection.title, icon: connection.icon, color: connection.tint)
            }
            deviceHero
            if !ready && !model.demo && !isConnecting {
                MainAction(title: model.text("重新连接设备", "Reconnect device"), icon: "link",
                           detail: connectionProblem, action: model.reconnect)
            }
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .top, spacing: 9) { findAction; batteryAction }
                VStack(spacing: 9) { findAction; batteryAction }
            }
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .top, spacing: 9) { colorAction; infoAction }
                VStack(spacing: 9) { colorAction; infoAction }
            }
            if !model.events.isEmpty {
                MainLog(title: model.text("最近事件", "Recent events"), icon: "clock",
                        entries: Array(model.events.prefix(8)))
            }
        }
        .sheet(item: $sheet, onDismiss: endFind) { selection in
            switch selection {
            case .colors: colorSheet
            case .find: findSheet
            case .info: infoSheet
            }
        }
        .onChange(of: activity) { _, _ in
            preview = nil
        }
    }

    private var deviceHero: some View {
        let activity = self.activity
        let pose = preview ?? actualPose
        let charging = preview.map { $0 == .charging } ?? activity.isCharging
        let heatTint = preview == nil ? activity.heatTint : nil
        let reportedLevel = liveBattery ? model.battery : nil
        let glassLevel: Int? = if preview == nil {
            reportedLevel
        } else if charging {
            reportedLevel ?? 64
        } else {
            nil
        }
        let tone: MainBatteryTone? = if glassLevel == 100 {
            .full
        } else if charging {
            .charging
        } else if let glassLevel, glassLevel <= 20 {
            .low
        } else {
            nil
        }
        let liveDescription = if let preview {
            charging ? model.text("充电动效", "Charging effect") : preview.title(model.english)
        } else {
            switch activity {
            case .demo: model.text("演示设备", "Demo device")
            case .offline: model.text("连接后读取设备状态", "Connect to read device status")
            case .waiting: model.text("等待设备状态", "Waiting for device status")
            case .idle: model.text("待机", "Idle")
            case .autoStart: model.text("自动加热已触发", "Automatic heating triggered")
            case .preheating: model.text("预热中", "Preheating")
            case .heating: model.text("加热中", "Heating")
            case .charging(let full):
                full ? model.text("已充满", "Fully charged") : model.text("充电中", "Charging")
            case .warning(let status):
                status == 0x10 ? model.text("设备温度异常", "Device temperature warning")
                    : model.text("设备报告告警", "Device reported a warning")
            }
        }
        let statusTint: Color = if preview == nil, case .warning = activity {
            MainBatteryTone.low.tint
        } else if charging {
            tone?.tint ?? MainPalette.brass
        } else {
            heatTint ?? MainPalette.ink
        }
        let batteryDescription = if model.demo {
            model.text("演示电量", "Demo battery")
        } else if model.batteryRefreshing {
            model.text("正在读取电量", "Reading battery")
        } else if liveBattery {
            model.text("当前电量", "Current battery")
        } else if model.battery != nil {
            model.text("上次同步的电量", "Last synced battery")
        } else {
            model.text("电量未读取", "Battery unavailable")
        }

        return Button {
            if let preview { self.preview = preview.next }
            else { preview = .closed }
        } label: {
            HStack(spacing: 4) {
                VStack(alignment: .leading, spacing: 10) {
                    if preview != nil {
                        MainBadge(text: model.text("姿态预览", "Pose preview"), icon: "play.circle",
                                  color: MainPalette.brass)
                    }
                    Text(liveDescription)
                        .font(.headline)
                        .foregroundStyle(statusTint)
                    if preview == nil {
                        Text(model.battery.map { "\($0)%" } ?? "—")
                            .font(.system(.largeTitle, design: .monospaced).weight(.medium))
                            .foregroundStyle(MainPalette.ink)
                            .contentTransition(.numericText())
                        Text(batteryDescription)
                            .font(.footnote)
                            .foregroundStyle(MainPalette.muted)
                    }
                    Label(model.text("切换姿态预览", "Cycle pose preview"), systemImage: "arrow.triangle.2.circlepath")
                        .font(.caption)
                        .foregroundStyle(MainPalette.brass)
                        .padding(.top, 6)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                MainDeviceArt(pose: pose, color: model.bodyColor)
                    .opacity(ready || model.demo || preview != nil ? 1 : 0.75)
                    .frame(width: 123, height: 242)
                    .accessibilityHidden(true)
            }
            .padding(15)
            .frame(maxWidth: .infinity, minHeight: 272, alignment: .leading)
            .background {
                ZStack {
                    LinearGradient(colors: [MainPalette.surface, MainPalette.raised],
                                   startPoint: .leading, endPoint: .trailing)
                    if let tone {
                        MainBatteryGlass(tone: tone, level: glassLevel, animated: tone == .charging && !reduceMotion)
                    }
                    if let heatTint {
                        MainHeatGlow(tint: heatTint, preheating: activity == .preheating, animated: !reduceMotion)
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: 24))
            }
            .overlay {
                RoundedRectangle(cornerRadius: 24)
                    .strokeBorder((tone?.tint ?? heatTint)?.opacity(0.36) ?? MainPalette.outline)
            }
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
    }

    private var findAction: some View {
        MainAction(title: model.text("震动找机", "Find device"), icon: "waveform") {
            vibrationRequested = true
            sheet = .find
            model.setVibration(true)
        }
        .disabled(!ready || model.demo || model.modeBusy)
    }

    private var batteryAction: some View {
        MainAction(title: model.text("刷新电量", "Refresh battery"), icon: "arrow.clockwise",
                   action: model.refreshBattery)
            .disabled(!ready || model.demo || model.batteryRefreshing)
    }

    private var colorAction: some View {
        MainAction(title: model.text("机身颜色", "Device color"), icon: "paintpalette",
                   detail: model.text(model.bodyColor.zh, model.bodyColor.en),
                   accent: model.bodyColor.mainStart) { sheet = .colors }
    }

    private var infoAction: some View {
        MainAction(title: model.text("设备信息", "Device info"), icon: "info.circle") { sheet = .info }
    }

    private var colorSheet: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    MainDeviceArt(pose: .closed, color: model.bodyColor).frame(height: 138)
                    ForEach(BodyColor.allCases) { color in
                        Button {
                            model.setBodyColor(color)
                        } label: {
                            HStack(spacing: 13) {
                                Circle().fill(color.mainGradient)
                                    .frame(width: 25, height: 25)
                                    .overlay { Circle().strokeBorder(MainPalette.outline) }
                                Text(model.text(color.zh, color.en))
                                Spacer()
                                if color.id == model.bodyColor.id {
                                    Image(systemName: "checkmark.circle.fill").foregroundStyle(MainPalette.brass)
                                }
                            }
                            .frame(minHeight: 36)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 5)
                            .background(MainPalette.surface, in: RoundedRectangle(cornerRadius: 12))
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(color.id == model.bodyColor.id ? .isSelected : [])
                    }
                }
                .padding(20)
            }
            .background(MainPalette.background)
            .navigationTitle(model.text("机身颜色", "Device color"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { closeSheet }
        }
        .preferredColorScheme(.dark)
        .tint(MainPalette.brass)
    }

    private var findSheet: some View {
        NavigationStack {
            VStack(spacing: 24) {
                ZStack {
                    ForEach(0..<3) { index in
                        Circle().strokeBorder(MainPalette.brass.opacity(0.18))
                            .frame(width: 58 + CGFloat(index) * 33, height: 58 + CGFloat(index) * 33)
                    }
                    Image(systemName: model.vibrating == true ? "waveform" : "dot.radiowaves.left.and.right")
                        .font(.title)
                        .foregroundStyle(MainPalette.brass)
                }
                .accessibilityHidden(true)
                if ready, let rssi = model.rssi {
                    Text("\(rssi) dBm").font(.title2.monospacedDigit())
                }
                Text(findStatus)
                    .font(.subheadline)
                    .foregroundStyle(MainPalette.muted)
                    .multilineTextAlignment(.center)
                HStack {
                    Button(model.text("请求震动", "Start vibration")) {
                        vibrationRequested = true
                        model.setVibration(true)
                    }
                    .disabled(!ready || model.vibrationBusy || model.vibrating == true)
                    Button(model.text("停止震动", "Stop vibration")) {
                        model.setVibration(false)
                    }
                    .disabled(!ready || !vibrationRequested)
                }
                .buttonStyle(.bordered)
            }
            .padding(24)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(MainPalette.background)
            .navigationTitle(model.text("震动找机", "Find device"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { closeSheet }
            .task {
                while !Task.isCancelled {
                    model.refreshSignal()
                    try? await Task.sleep(for: .seconds(2))
                }
            }
        }
        .presentationDetents([.medium, .large])
        .preferredColorScheme(.dark)
        .tint(MainPalette.brass)
    }

    private var findStatus: String {
        if !ready { return model.text("设备已断开连接", "Device disconnected") }
        switch model.vibrating {
        case true?: return model.text("设备已确认震动", "Device confirmed vibration")
        case false?: return model.text("设备已确认停止", "Device confirmed vibration stopped")
        case nil: return model.text("等待设备确认震动状态", "Awaiting vibration confirmation")
        }
    }

    private var infoSheet: some View {
        NavigationStack {
            List {
                LabeledContent(model.text("型号", "Model"), value: modelName)
                LabeledContent(model.text("名称", "Name"), value: deviceName)
                LabeledContent(model.text("连接状态", "Connection"), value: connection.title)
                LabeledContent(model.text("机身颜色", "Device color"), value: model.text(model.bodyColor.zh, model.bodyColor.en))
            }
            .navigationTitle(model.text("设备信息", "Device info"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { closeSheet }
        }
        .presentationDetents([.medium, .large])
        .preferredColorScheme(.dark)
        .tint(MainPalette.brass)
    }

    @ToolbarContentBuilder
    private var closeSheet: some ToolbarContent {
        ToolbarItem(placement: .confirmationAction) {
            Button(model.text("完成", "Done")) { sheet = nil }
        }
    }

    private func endFind() {
        guard vibrationRequested else { return }
        vibrationRequested = false
        if ready && model.vibrating != false { model.setVibration(false) }
    }
}

extension HeatProfile {
    func mainTitle(_ english: Bool) -> String {
        switch self {
        case .balanced: english ? "Balanced" : "均衡"
        case .delicate: english ? "Delicate" : "柔和"
        case .intense: english ? "Intense" : "浓烈"
        case .batterySaver: english ? "Battery Saver" : "省电"
        case .comparison: english ? "IQOS flavor comparison" : "IQOS 风味对照"
        }
    }

    func mainSubtitle(_ english: Bool) -> String {
        switch self {
        case .balanced: english ? "Factory preset" : "出厂预设"
        case .delicate: "240–300 °C"
        case .intense: "275–320 °C"
        case .batterySaver: "240–320 °C"
        case .comparison: english ? "Hold 245 °C · 231 s" : "保持段 245 °C · 231 秒"
        }
    }

    var mainIcon: String {
        switch self {
        case .balanced: "circle.lefthalf.filled"
        case .delicate: "leaf"
        case .intense: "flame"
        case .batterySaver: "battery.75percent"
        case .comparison: "chart.xyaxis.line"
        }
    }
}

struct HeatScreen: View {
    @ObservedObject var model: AppModel
    @State private var base: HeatProfile = .delicate
    @State private var temperature = 300.0
    @State private var duration = 120.0

    private static let officialProfiles: [HeatProfile] = [.balanced, .delicate, .intense, .batterySaver]
    private static let customBases: [HeatProfile] = [.delicate, .intense, .batterySaver]
    private var ready: Bool {
        if case .ready = model.link { return true }
        return false
    }
    private var isCustomActive: Bool {
        model.modeConfirmed &&
            model.writtenRecipe?.id.hasSuffix("_custom") == true &&
            model.activeProfile != .comparison
    }
    private var currentName: String {
        if model.demo { return model.text("演示设备", "Demo device") }
        if !ready { return model.text("未连接", "Offline") }
        if model.modeBusy { return model.text("等待设备确认", "Awaiting device confirmation") }
        if isCustomActive { return model.text("自定义曲线", "Custom curve") }
        if model.modeConfirmed, let active = model.activeProfile { return active.mainTitle(model.english) }
        return model.text("未确认", "Unconfirmed")
    }

    var body: some View {
        MainPage(title: model.text("加热", "Heat")) {
            currentProfile
            officialProfiles
            comparisonProfile
            customProfile
            curveCard
            MainLog(title: model.text("加热记录", "Heat sessions"), icon: "clock",
                    entries: Array(model.heatingEvents.suffix(12)),
                    emptyMessage: ready ? model.text("暂无加热记录", "No sessions recorded")
                        : model.text("连接设备后可记录加热", "Connect to record heat sessions"),
                    initiallyExpanded: true)
        }
    }

    private var currentProfile: some View {
        MainCard {
            HStack(alignment: .center, spacing: 12) {
                Image(systemName: "flame")
                    .font(.title3)
                    .foregroundStyle(MainPalette.brass)
                    .frame(width: 42, height: 42)
                    .background(MainPalette.brass.opacity(0.10), in: RoundedRectangle(cornerRadius: 12))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 4) {
                    Text(model.text("当前模式", "Current profile"))
                        .font(.caption)
                        .foregroundStyle(MainPalette.muted)
                    Text(currentName).font(.headline)
                }
                Spacer(minLength: 0)
                Button(action: model.refreshMode) {
                    Image(systemName: "arrow.clockwise")
                        .frame(minWidth: 44, minHeight: 44)
                }
                .accessibilityLabel(model.text("重新读取模式", "Read profile again"))
                .disabled(!ready || model.modeBusy || model.demo || model.heating)
            }
            if model.modeBusy {
                ProgressView().tint(MainPalette.brass)
                    .accessibilityLabel(model.text("等待设备确认", "Awaiting device confirmation"))
            } else if let message = model.modeMessage {
                Text(message).font(.footnote).foregroundStyle(MainPalette.muted)
            } else if model.heating && ready {
                MainBadge(text: model.text("加热中", "Heating"), icon: "flame", color: MainPalette.brass)
            }
        }
    }

    private var officialProfiles: some View {
        VStack(alignment: .leading, spacing: 9) {
            Text(model.text("切换模式", "Heat profiles"))
                .font(.headline)
                .accessibilityAddTraits(.isHeader)
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 128), spacing: 9)], spacing: 9) {
                ForEach(Self.officialProfiles) { profile in
                    let active = model.modeConfirmed && model.activeProfile == profile && !isCustomActive
                    Button {
                        model.apply(profile)
                    } label: {
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Image(systemName: profile.mainIcon).foregroundStyle(MainPalette.brass)
                                Spacer(minLength: 0)
                                if active {
                                    Image(systemName: "checkmark.circle.fill").foregroundStyle(MainPalette.brass)
                                }
                            }
                            .font(.caption)
                            .accessibilityHidden(true)
                            Text(profile.mainTitle(model.english)).font(.subheadline.weight(.semibold))
                            Text(profile.mainSubtitle(model.english))
                                .font(.caption)
                                .foregroundStyle(MainPalette.muted)
                        }
                        .frame(maxWidth: .infinity, minHeight: 64, alignment: .leading)
                        .padding(12)
                        .background(active ? MainPalette.brass.opacity(0.10) : MainPalette.surface,
                                    in: RoundedRectangle(cornerRadius: 15))
                        .overlay {
                            RoundedRectangle(cornerRadius: 15)
                                .strokeBorder(active ? MainPalette.brass.opacity(0.58) : MainPalette.outline)
                        }
                        .opacity(active || model.profileWritable ? 1 : 0.62)
                    }
                    .buttonStyle(.plain)
                    .disabled(!model.profileWritable)
                    .accessibilityAddTraits(active ? .isSelected : [])
                }
            }
        }
    }

    private var comparisonProfile: some View {
        let profile = HeatProfile.comparison
        let active = model.modeConfirmed && model.activeProfile == profile
        return MainCard {
            HStack {
                MainHeading(title: profile.mainTitle(model.english), icon: profile.mainIcon)
                Spacer(minLength: 0)
                if active {
                    MainBadge(text: model.text("当前", "Active"), icon: "checkmark", color: MainPalette.brass)
                }
            }
            Text(profile.mainSubtitle(model.english))
                .font(.subheadline.monospacedDigit())
                .foregroundStyle(MainPalette.brass)
            Text(model.text("使用兼容 AURA 的 Ploom 烟弹。", "Use Ploom sticks compatible with AURA."))
                .font(.footnote)
                .foregroundStyle(MainPalette.muted)
            if model.developerUnlocked {
                Button(model.text("写入对照配方", "Write comparison profile")) { model.apply(profile) }
                    .buttonStyle(.borderedProminent)
                    .foregroundStyle(MainPalette.background)
                    .disabled(!model.profileWritable)
            } else {
                Label(model.text("在设置中解锁开发者功能", "Unlock developer features in Settings"), systemImage: "lock")
                    .font(.footnote)
                    .foregroundStyle(MainPalette.muted)
            }
        }
    }

    private var customProfile: some View {
        MainCard {
            if model.developerUnlocked {
                DisclosureGroup {
                    VStack(alignment: .leading, spacing: 16) {
                        Picker(model.text("基底预设", "Base preset"), selection: $base) {
                            ForEach(Self.customBases) { profile in
                                Text(profile.mainTitle(model.english)).tag(profile)
                            }
                        }
                        .pickerStyle(.menu)
                        .padding(.leading, -8)
                        slider(model.text("保持温度", "Hold temperature"),
                               display: "\(Int(temperature)) °C", value: $temperature, range: 240...320)
                        slider(model.text("保持时长", "Hold duration"),
                               display: model.text("\(Int(duration)) 秒", "\(Int(duration)) s"),
                               value: $duration, range: 30...255)
                        MainTempChart(steps: HeatProfile.custom(base, temperature: Int(temperature),
                                                               duration: Int(duration)).steps,
                                      english: model.english)
                        Button(model.text("写入自定义曲线", "Write custom curve")) {
                            model.applyCustom(base: base, temperature: Int(temperature), duration: Int(duration))
                        }
                        .buttonStyle(.borderedProminent)
                        .foregroundStyle(MainPalette.background)
                        .disabled(!model.profileWritable)
                    }
                    .padding(.top, 12)
                } label: {
                    MainHeading(title: model.text("自定义曲线", "Custom curve"), icon: "slider.horizontal.3")
                }
            } else {
                MainHeading(title: model.text("自定义曲线", "Custom curve"), icon: "slider.horizontal.3")
                Label(model.text("在设置中解锁开发者功能", "Unlock developer features in Settings"), systemImage: "lock")
                    .font(.footnote)
                    .foregroundStyle(MainPalette.muted)
            }
        }
    }

    private func slider(_ title: String, display: String, value: Binding<Double>,
                        range: ClosedRange<Double>) -> some View {
        VStack(spacing: 5) {
            HStack {
                Text(title).foregroundStyle(MainPalette.muted)
                Spacer()
                Text(display).monospacedDigit().foregroundStyle(MainPalette.brass)
            }
            .font(.footnote)
            .accessibilityHidden(true)
            Slider(value: value, in: range, step: 1) { Text(title) }
                .accessibilityValue(display)
        }
    }

    private var curveCard: some View {
        let steps = model.writtenRecipe?.steps ?? model.activeProfile?.steps ?? []
        return MainCard {
            MainHeading(title: model.text("加热曲线", "Heat curve"), icon: "chart.xyaxis.line")
            if model.modeConfirmed && !steps.isEmpty {
                if model.writtenRecipe != nil {
                    Text(model.text("已下发的配方曲线", "Curve sent to device"))
                        .font(.footnote).foregroundStyle(MainPalette.muted)
                } else {
                    Text(model.text("预设参考曲线", "Preset reference curve"))
                        .font(.footnote).foregroundStyle(MainPalette.muted)
                }
                MainTempChart(steps: steps, english: model.english)
            } else {
                Text(model.modeConfirmed ? model.text("当前模式没有可显示的曲线", "No curve is available for this profile")
                     : model.text("设备确认模式后显示曲线", "The curve appears after the device confirms the profile."))
                    .font(.subheadline)
                    .foregroundStyle(MainPalette.muted)
            }
        }
    }
}

private struct MainTempChart: View {
    let steps: [HeatStep]
    let english: Bool

    private struct Segment: Identifiable {
        let id: Int
        let start: Int
        let end: Int
        let temperature: Int
        let previousTemperature: Int
    }

    private let temperatureRange = 200...340

    private var segments: [Segment] {
        var time = 0
        var previousTemperature = 0
        return steps.enumerated().map { index, step in
            let start = time
            time += step.duration
            let segment = Segment(id: index, start: start, end: time, temperature: step.temperature,
                                  previousTemperature: previousTemperature)
            previousTemperature = step.temperature
            return segment
        }
    }

    var body: some View {
        let segments = segments
        let duration = segments.last?.end ?? 0
        let peak = steps.lazy.map(\.temperature).filter { $0 > 0 }.max() ?? 0
        let overview = english ? "Peak setpoint \(peak) °C · Recipe duration \(duration) s"
            : "最高设定 \(peak) °C · 配方时长 \(duration) 秒"
        VStack(alignment: .leading, spacing: 8) {
            Chart(segments) { segment in
                if segment.temperature > 0 {
                    RuleMark(xStart: .value("Start", segment.start), xEnd: .value("End", segment.end),
                             y: .value("Setpoint", segment.temperature))
                        .foregroundStyle(MainPalette.brass)
                        .lineStyle(StrokeStyle(lineWidth: 2))
                    if segment.previousTemperature > 0 && segment.previousTemperature != segment.temperature {
                        RuleMark(x: .value("Transition", segment.start),
                                 yStart: .value("Lower", min(segment.previousTemperature, segment.temperature)),
                                 yEnd: .value("Upper", max(segment.previousTemperature, segment.temperature)))
                            .foregroundStyle(MainPalette.brass)
                            .lineStyle(StrokeStyle(lineWidth: 2))
                    }
                } else {
                    RectangleMark(xStart: .value("Start", segment.start), xEnd: .value("End", segment.end),
                                  yStart: .value("Lower", temperatureRange.lowerBound),
                                  yEnd: .value("Upper", temperatureRange.upperBound))
                        .foregroundStyle(MainPalette.muted.opacity(0.16))
                }
            }
            .chartXScale(domain: 0...max(1, duration))
            .chartYScale(domain: temperatureRange)
            .chartXAxis {
                AxisMarks(values: [0, duration / 2, duration]) { value in
                    if let seconds = value.as(Int.self) {
                        let anchor: UnitPoint = seconds == 0 ? .topLeading : seconds == duration ? .topTrailing : .top
                        AxisValueLabel(anchor: anchor) {
                            Text(english ? "\(seconds) s" : "\(seconds) 秒").foregroundStyle(MainPalette.muted)
                        }
                    }
                }
            }
            .chartYAxis {
                AxisMarks(position: .leading, values: [200, 240, 280, 320]) { value in
                    AxisGridLine().foregroundStyle(MainPalette.outline)
                    AxisValueLabel {
                        if let temperature = value.as(Int.self) {
                            Text("\(temperature) °C").foregroundStyle(MainPalette.muted)
                        }
                    }
                }
            }
            .frame(height: 152)
            .accessibilityHidden(true)
            if steps.contains(where: { $0.temperature <= 0 }) {
                HStack(spacing: 6) {
                    RoundedRectangle(cornerRadius: 2).fill(MainPalette.muted.opacity(0.34))
                        .frame(width: 12, height: 10)
                        .accessibilityHidden(true)
                    Text(english ? "Cooling / transition" : "冷却／换段")
                }
                .font(.caption)
                .foregroundStyle(MainPalette.muted)
            }
            Text(overview)
                .font(.caption)
                .foregroundStyle(MainPalette.muted)
        }
    }
}

struct UsageScreen: View {
    @ObservedObject var model: AppModel

    private var days: [UsageDay] { model.usage.sorted { $0.date < $1.date } }
    private var total: Int { days.reduce(0) { $0 + $1.sessions } }
    private var locale: Locale { Locale(identifier: model.english ? "en_US" : "zh_CN") }

    var body: some View {
        MainPage(title: model.text("使用统计", "Usage")) {
            MainCard {
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(model.text("最近 7 天", "Last 7 days"))
                            .font(.footnote)
                            .foregroundStyle(MainPalette.muted)
                        Text(total.formatted())
                            .font(.system(.largeTitle, design: .monospaced).weight(.medium))
                            .contentTransition(.numericText())
                        Text(model.text("已完成加热", "Completed heat sessions"))
                            .font(.footnote)
                            .foregroundStyle(MainPalette.muted)
                    }
                    .accessibilityElement(children: .combine)
                    Spacer()
                    Image(systemName: "chart.bar.xaxis")
                        .font(.title3.weight(.semibold))
                        .foregroundStyle(MainPalette.brass)
                        .frame(width: 46, height: 46)
                        .background(MainPalette.brass.opacity(0.10), in: RoundedRectangle(cornerRadius: 14))
                        .accessibilityHidden(true)
                }
                if !days.isEmpty { barChart }
                if total == 0 {
                    Text(model.text("这台手机还没有记录到完整加热。", "This phone hasn’t recorded a completed session yet."))
                        .font(.footnote)
                        .foregroundStyle(MainPalette.muted)
                }
            }
            if !days.isEmpty {
                Text(model.text("每日明细", "Daily breakdown"))
                    .font(.headline)
                    .accessibilityAddTraits(.isHeader)
                MainCard {
                    VStack(spacing: 0) {
                        ForEach(Array(days.reversed().enumerated()), id: \.element.id) { index, day in
                            if index != 0 { Divider().overlay(MainPalette.outline) }
                            HStack {
                                Text(day.date.formatted(.dateTime.month().day().weekday(.wide).locale(locale)))
                                Spacer()
                                Text(sessionCount(day.sessions))
                                    .font(.subheadline.monospacedDigit())
                                    .foregroundStyle(day.sessions == 0 ? MainPalette.muted : MainPalette.brass)
                            }
                            .font(.subheadline)
                            .frame(minHeight: 42)
                            .accessibilityElement(children: .combine)
                        }
                    }
                }
            }
            Text(model.text("统计来自这台手机连接设备时记录的已完成加热。",
                            "Counts come from completed sessions recorded while this phone was connected."))
                .font(.footnote)
                .foregroundStyle(MainPalette.muted)
        }
    }

    private var barChart: some View {
        let items = Array(days.enumerated())
        let ceiling = max(1, days.map(\.sessions).max() ?? 0)
        return Chart(items, id: \.element.id) { item in
            BarMark(x: .value("Day", Double(item.offset)), y: .value("Sessions", item.element.sessions), width: .fixed(18))
                .cornerRadius(4)
                .foregroundStyle(MainPalette.brass)
        }
        .chartXScale(domain: -0.5...(Double(items.count) - 0.5))
        .chartYScale(domain: 0...ceiling)
        .chartXAxis {
            AxisMarks(values: items.map { Double($0.offset) }) { value in
                AxisValueLabel(anchor: .top) {
                    if let position = value.as(Double.self), items.indices.contains(Int(position)) {
                        let index = Int(position)
                        Text(items[index].element.date.formatted(.dateTime.month(.defaultDigits).day().locale(locale)))
                            .font(.caption2)
                            .foregroundStyle(MainPalette.muted)
                    }
                }
            }
        }
        .chartYAxis {
            AxisMarks(position: .leading, values: Array(Set([0, ceiling / 2, ceiling])).sorted()) {
                AxisGridLine().foregroundStyle(MainPalette.outline)
                AxisValueLabel().foregroundStyle(MainPalette.muted)
            }
        }
        .frame(height: 139)
        .accessibilityHidden(true)
    }

    private func sessionCount(_ count: Int) -> String {
        if model.english { return count == 1 ? "1 session" : "\(count) sessions" }
        return "\(count) 次"
    }
}
