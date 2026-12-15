import Combine
import Foundation
import UserNotifications
import WidgetKit

@MainActor
final class AppModel: ObservableObject {
    @Published private var prefs: DevicePreferences
    @Published private(set) var link: AuraLinkState = .idle
    @Published private(set) var discoveries: [AuraPeripheral] = []
    @Published private(set) var deviceModel = "Ploom AURA"
    @Published private(set) var deviceInfo: [String: String] = [:]
    @Published private(set) var battery: Int?
    @Published private(set) var batteryLive = false
    @Published private(set) var batteryRefreshing = false
    @Published private(set) var batteryHealth: Int?
    @Published private(set) var charging: Bool?
    @Published private(set) var vibrating: Bool?
    @Published private(set) var vibrationBusy = false
    @Published private(set) var rssi: Int?
    @Published private(set) var deviceStatus: Int?
    @Published private(set) var modeBusy = false
    @Published private(set) var modeConfirmed = false
    @Published private(set) var modeMessage: String?
    @Published private(set) var activeProfile: HeatProfile?
    @Published private(set) var writtenRecipe: HeatRecipe?
    @Published private(set) var heating = false
    @Published private(set) var heatingEvents: [String] = []
    @Published private(set) var events: [String] = []
    @Published private(set) var usage: [UsageDay] = []
    @Published private(set) var calibration: [Int] = []
    @Published private(set) var smokingLogs: Int?
    @Published private(set) var chargingLogs: Int?

    private let defaults: UserDefaults
    private let storeKey = "ploom.ios.preferences.v1"
    private var transport: AuraTransport?
    private var selected: AuraPeripheral?
    private var linkEpoch = UUID()
    private var foreground = false
    private var modeReady = false
    private var snapshotHeating = false
    private var cableProbe: CableProbe?
    private var cableProbeTimeout: Task<Void, Never>?
    private var batteryTimeout: Task<Void, Never>?
    private var vibrationStop: Task<Void, Never>?
    private var sessionStart: Date?
    private var observedUse = false
    private var calibrationBytes: [UInt8] = []
    private var nextCalibrationChunk: UInt8 = 0x44
    private var requestedVibration: Bool?
    private var mayBeVibrating = false

    private struct CableProbe {
        let token: UUID
        var acceptsReading = true
    }

    private struct Response {
        let token: UUID
        let accepts: (AuraFrame) -> Bool
        let continuation: CheckedContinuation<AuraFrame?, Never>
    }

    private var response: Response?
    private var responseTimer: Task<Void, Never>?

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        let decoded = defaults.data(forKey: storeKey)
            .flatMap { try? JSONDecoder().decode(DevicePreferences.self, from: $0) }
        prefs = decoded ?? DevicePreferences()
        battery = prefs.battery
        #if DEBUG && targetEnvironment(simulator)
        if ProcessInfo.processInfo.arguments.contains("--demo-ui") {
            prefs = DevicePreferences()
            prefs.accepted = true
            prefs.serial = "DEMO000000000000000"
            prefs.demo = true
            prefs.deviceName = "Ploom AURA Demo"
            prefs.developerUnlocked = true
            prefs.english = ProcessInfo.processInfo.arguments.contains("--english")
            let calendar = UsageCalendar()
            for (offset, count) in [1, 0, 2, 1, 0, 2, 1].enumerated() {
                if let date = calendar.calendar.date(byAdding: .day, value: offset - 6, to: Date()) {
                    prefs.usage[calendar.key(for: date)] = count
                }
            }
        }
        #endif
        updateUsage()
        if prefs.demo { showDemoState() }
    }

    var english: Bool {
        get { prefs.english }
        set {
            prefs.english = newValue
            transport?.english = newValue
            persist()
        }
    }
    var accepted: Bool { prefs.accepted }
    var registered: Bool { !prefs.serial.isEmpty }
    var registeredSerial: String { prefs.serial }
    var paired: Bool { prefs.deviceID != nil || prefs.demo }
    var demo: Bool { prefs.demo }
    var bodyColor: BodyColor { prefs.bodyColor }
    var developerUnlocked: Bool { prefs.developerUnlocked }
    var notificationsEnabled: Bool { prefs.notifications }
    var deviceName: String { prefs.deviceName.isEmpty ? deviceModel : prefs.deviceName }
    var profileWritable: Bool {
        link == .ready && modeReady && !modeBusy && !vibrationBusy &&
            safeToWriteProfile
    }

    private var safeToWriteProfile: Bool {
        !heating && !snapshotHeating && deviceStatus != 2 && deviceStatus != 4 && charging != true
    }

    func text(_ zh: String, _ en: String) -> String { english ? en : zh }

    func acceptTerms() {
        prefs.accepted = true
        persist()
    }

    @discardableResult
    func register(_ input: String) -> Bool {
        guard prefs.accepted else { return false }
        let code = sanitizedSerial(input)
        guard code.count == 19 else { return false }
        prefs.serial = code
        persist()
        return true
    }

    func sanitizedSerial(_ input: String) -> String {
        String(input.uppercased().filter { character in
            character.isASCII && (character.isLetter || character.isNumber)
        }.prefix(19))
    }

    func rename(_ name: String) {
        prefs.deviceName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        persist()
    }

    func setBodyColor(_ color: BodyColor) {
        prefs.bodyColor = color
        persist()
    }

    func setDeveloperUnlocked(_ value: Bool) {
        prefs.developerUnlocked = value
        persist()
    }

    func setNotifications(_ value: Bool) {
        if !value {
            prefs.notifications = false
            persist()
            return
        }
        Task { @MainActor in
            let allowed = (try? await UNUserNotificationCenter.current()
                .requestAuthorization(options: [.alert, .sound, .badge])) ?? false
            prefs.notifications = allowed
            persist()
        }
    }

    func startScan() {
        guard accepted, registered else { return }
        prepareTransport().startScan()
    }

    func stopScan() { transport?.stopScan() }

    func connect(_ device: AuraPeripheral) {
        selected = device
        prepareTransport().connect(device.id)
    }

    func reconnect() {
        guard accepted, registered, let id = prefs.deviceID, !demo else { return }
        prepareTransport().reconnect(id)
    }

    func activate() {
        foreground = true
        updateUsage()
        if link == .ready { refreshCableStatus() }
        else if paired && link != .connecting { reconnect() }
    }

    func background() {
        foreground = false
        cableProbe?.acceptsReading = false
        if mayBeVibrating && link == .ready { setVibration(false) }
    }

    func disconnect() {
        if mayBeVibrating && link == .ready {
            let transport = self.transport
            transport?.send(AuraProtocol.encode(0x79, [0])) { _ in transport?.disconnect() }
        } else {
            transport?.disconnect()
        }
    }

    func forgetDevice() {
        disconnect()
        selected = nil
        prefs.deviceID = nil
        prefs.deviceName = ""
        prefs.battery = nil
        prefs.lastWriteID = nil
        prefs.lastWriteSlot = nil
        prefs.lastConfirmedProfile = nil
        prefs.demo = false
        battery = nil
        deviceInfo = [:]
        deviceModel = "Ploom AURA"
        linkChanged(.idle)
        persist()
    }

    func startDemo() {
        guard accepted, registered else { return }
        transport?.disconnect()
        selected = nil
        prefs.deviceID = nil
        prefs.deviceName = text("演示 AURA", "Demo AURA")
        prefs.demo = true
        showDemoState()
        persist()
    }

    private func showDemoState() {
        battery = 82
        batteryLive = true
        charging = false
        deviceStatus = 0
        activeProfile = .delicate
        modeConfirmed = true
    }

    private func persist() {
        #if DEBUG && targetEnvironment(simulator)
        if ProcessInfo.processInfo.arguments.contains("--demo-ui") { return }
        #endif
        if let data = try? JSONEncoder().encode(prefs) {
            defaults.set(data, forKey: storeKey)
        }
        let profile = prefs.lastConfirmedProfile.flatMap(HeatProfile.init(rawValue:))
        let title = profile?.mainTitle(english) ?? (prefs.lastConfirmedProfile == "custom"
            ? text("自定义", "Custom") : nil)
        let snapshot = prefs.deviceID != nil && !demo ? WidgetSnapshot(
            battery: prefs.battery, lastConfirmedProfile: title, english: english
        ) : nil
        if WidgetSnapshotStore.publish(snapshot) {
            WidgetCenter.shared.reloadTimelines(ofKind: WidgetSnapshotStore.kind)
        }
    }

    private func prepareTransport() -> AuraTransport {
        if let transport { return transport }
        let new = AuraTransport()
        new.english = english
        new.onState = { [weak self] in self?.linkChanged($0) }
        new.onDiscovery = { [weak self] in self?.discoveries = $0 }
        new.onBattery = { [weak self] in self?.recordBattery($0) }
        new.onRSSI = { [weak self] in self?.rssi = $0 }
        new.onPacket = { [weak self] in self?.receive($0) }
        new.onInfo = { [weak self] key, value in
            guard let self, !value.isEmpty else { return }
            self.deviceInfo[key] = value
            if key == "model" { self.deviceModel = value }
        }
        transport = new
        return new
    }

    private func linkChanged(_ state: AuraLinkState) {
        guard state != link else { return }
        link = state
        guard state == .ready else {
            linkEpoch = UUID()
            batteryTimeout?.cancel()
            vibrationStop?.cancel()
            finishCableProbe()
            finishResponse(nil)
            batteryLive = false
            batteryRefreshing = false
            charging = nil
            vibrating = nil
            vibrationBusy = false
            deviceStatus = nil
            requestedVibration = nil
            rssi = nil
            modeReady = false
            snapshotHeating = false
            modeBusy = false
            modeConfirmed = false
            calibration = []
            calibrationBytes = []
            nextCalibrationChunk = 0x44
            activeProfile = nil
            writtenRecipe = nil
            heating = false
            sessionStart = nil
            observedUse = false
            if case .failed(let reason) = state { addEvent(reason) }
            return
        }
        if let selected {
            let differentDevice = prefs.deviceID != selected.id
            prefs.deviceID = selected.id
            if differentDevice {
                prefs.deviceName = ""
                prefs.battery = nil
                battery = nil
                prefs.lastWriteID = nil
                prefs.lastWriteSlot = nil
                prefs.lastConfirmedProfile = nil
            }
            self.selected = nil
            persist()
        }
        let epoch = linkEpoch
        addEvent(text("AURA 已连接", "AURA connected"))
        transport?.readBattery()
        Task { @MainActor in
            try? await Task.sleep(for: .milliseconds(600))
            guard self.linkEpoch == epoch, self.link == .ready else { return }
            var initialized = await self.send(AuraProtocol.encode(0xe3, [0]))
            if !initialized && self.linkEpoch == epoch {
                try? await Task.sleep(for: .milliseconds(800))
                if self.linkEpoch == epoch { initialized = await self.send(AuraProtocol.encode(0xe3, [0])) }
            }
            guard self.linkEpoch == epoch, self.link == .ready else { return }
            self.modeReady = initialized
            if initialized { self.refreshCableStatus() }
            if self.mayBeVibrating { self.setVibration(false) }
            else if initialized { self.refreshMode() }
        }
    }

    func refreshBattery() {
        guard link == .ready, !batteryRefreshing, !modeBusy else { return }
        batteryRefreshing = true
        transport?.readBattery()
        refreshCableStatus()
        batteryTimeout?.cancel()
        batteryTimeout = Task { @MainActor in
            try? await Task.sleep(for: .seconds(4))
            guard !Task.isCancelled else { return }
            batteryRefreshing = false
            batteryLive = false
        }
    }

    private func refreshCableStatus() {
        guard foreground, link == .ready, modeReady, !demo, !modeBusy, !vibrationBusy, cableProbe == nil else { return }
        let token = UUID()
        cableProbe = CableProbe(token: token)
        sendCableProbe(token, retry: true)
    }

    private func sendCableProbe(_ token: UUID, retry: Bool) {
        guard let transport else {
            finishCableProbe()
            return
        }
        transport.send(AuraProtocol.usbCableStatusRequest) { [weak self] written in
            guard let self, self.cableProbe?.token == token else { return }
            guard written else {
                self.finishCableProbe()
                return
            }
            self.cableProbeTimeout = Task { @MainActor [weak self] in
                try? await Task.sleep(for: .milliseconds(900))
                guard let self, !Task.isCancelled, let probe = self.cableProbe, probe.token == token else { return }
                if retry && probe.acceptsReading && !self.modeBusy && !self.vibrationBusy {
                    self.sendCableProbe(token, retry: false)
                } else {
                    self.finishCableProbe()
                }
            }
        }
    }

    private func finishCableProbe() {
        cableProbe = nil
        cableProbeTimeout?.cancel()
        cableProbeTimeout = nil
    }

    private func recordBattery(_ value: Int) {
        guard (0...100).contains(value) else { return }
        let previous = prefs.battery
        batteryTimeout?.cancel()
        batteryRefreshing = false
        battery = value
        batteryLive = true
        prefs.battery = value
        persist()
        if prefs.notifications, let previous, [20, 50].contains(where: { previous > $0 && value <= $0 }) {
            let payload = UNMutableNotificationContent()
            payload.title = text("AURA 电量提醒", "AURA battery alert")
            payload.body = text("剩余电量 \(value)%", "\(value)% battery remaining")
            UNUserNotificationCenter.current().add(
                UNNotificationRequest(identifier: "ploom.battery", content: payload, trigger: nil)
            )
        }
    }

    func refreshSignal() {
        if link == .ready { transport?.readRSSI() }
    }

    func setVibration(_ enabled: Bool) {
        guard link == .ready, !modeBusy, !demo, (!enabled || !vibrationBusy) else { return }
        if !enabled && !mayBeVibrating && vibrating != true { return }
        vibrationBusy = true
        requestedVibration = enabled
        vibrating = nil
        let epoch = linkEpoch
        if enabled {
            mayBeVibrating = true
            vibrationStop?.cancel()
            vibrationStop = Task { @MainActor in
                try? await Task.sleep(for: .seconds(30))
                guard !Task.isCancelled, self.linkEpoch == epoch else { return }
                self.setVibration(false)
            }
        }
        refreshSignal()
        transport?.send(AuraProtocol.encode(0x79, [enabled ? 1 : 0])) { [weak self] ok in
            guard let self, self.linkEpoch == epoch, self.requestedVibration == enabled else { return }
            if !ok {
                self.vibrationBusy = false
                self.requestedVibration = nil
                self.addEvent(self.text("震动发送失败", "Could not request vibration"))
                return
            }
            Task { @MainActor in
                try? await Task.sleep(for: .seconds(4))
                guard self.linkEpoch == epoch, self.requestedVibration == enabled else { return }
                self.vibrationBusy = false
                self.requestedVibration = nil
                self.addEvent(self.text("设备未确认震动状态", "Vibration not confirmed"))
            }
        }
    }

    private func receive(_ data: Data) {
        for frame in AuraProtocol.parse(data) {
            switch frame.command {
            case 0x30:
                if frame.payload.count > 4 {
                    let flags = frame.payload[4]
                    if charging == nil, flags & 0x10 != 0 { charging = true }
                    if deviceStatus == nil { snapshotHeating = flags & 0x60 != 0 }
                }
            case 0x31:
                if let status = AuraProtocol.deviceStatus(frame.payload.first) {
                    cableProbe?.acceptsReading = false
                    let previous = frame.payload.count > 1 ? AuraProtocol.deviceStatus(frame.payload[1]) : deviceStatus
                    updateHeat(status, previous: previous)
                }
            case 0x33:
                if let value = AuraProtocol.batteryHealth(frame.payload) { batteryHealth = value }
            case 0x34:
                if let value = AuraProtocol.charging(frame.payload) {
                    cableProbe?.acceptsReading = false
                    charging = value
                }
            case 0x35:
                let counts = AuraProtocol.logCounts(frame.payload)
                smokingLogs = counts.smoking
                chargingLogs = counts.charging
            case 0x44...0x46:
                collectCalibration(frame)
            case 0x7a:
                if let active = AuraProtocol.vibrating(frame.payload),
                   requestedVibration == nil || requestedVibration == active {
                    vibrating = active
                    vibrationBusy = false
                    requestedVibration = nil
                    mayBeVibrating = active
                    if !active { vibrationStop?.cancel() }
                }
            case 0xf0:
                if let step = frame.payload.first {
                    if sessionStart == nil { sessionStart = Date(); heatingEvents = [] }
                    heating = true
                    let elapsed = max(0, Date().timeIntervalSince(sessionStart ?? Date()))
                    let line = text("步进 \(step) · ", "Step \(step) · ") +
                        String(format: "%.1f", elapsed) + text(" 秒", " s")
                    if heatingEvents.last != line { heatingEvents.append(line) }
                }
            case 0xf2:
                if let probe = cableProbe, let plugged = AuraProtocol.usbCableConnected(frame) {
                    finishCableProbe()
                    if probe.acceptsReading { charging = plugged }
                }
            default:
                break
            }
            if response?.accepts(frame) == true { finishResponse(frame) }
        }
    }

    private func updateHeat(_ status: Int, previous: Int?) {
        let prior = deviceStatus
        deviceStatus = status
        snapshotHeating = false
        switch status {
        case 2, 4:
            if sessionStart == nil {
                sessionStart = Date()
                heatingEvents = [text("加热开始", "Heating started")]
            }
            heating = true
            if status == 4, prior != 4, let previous, previous != 4, paired && !demo {
                observedUse = true
            }
        case 0:
            if let start = sessionStart {
                let now = Date()
                let duration = Int(max(0, now.timeIntervalSince(start)))
                heatingEvents.append(text("结束 · \(duration) 秒", "Ended · \(duration) s"))
                if observedUse && link == .ready {
                    let key = UsageCalendar().key(for: now)
                    prefs.usage[key, default: 0] += 1
                    updateUsage()
                    persist()
                }
            }
            sessionStart = nil
            observedUse = false
            heating = false
        case 8:
            charging = true
            heating = false
            sessionStart = nil
            observedUse = false
        default:
            break
        }
    }

    private func updateUsage() { usage = UsageCalendar().week(ending: Date(), counts: prefs.usage) }

    private func collectCalibration(_ frame: AuraFrame) {
        if frame.command == 0x44 {
            calibrationBytes = []
            nextCalibrationChunk = 0x44
        }
        guard frame.command == nextCalibrationChunk else { return }
        calibrationBytes += frame.payload
        nextCalibrationChunk += 1
        if frame.command == 0x46 {
            if let values = AuraProtocol.calibration(calibrationBytes) { calibration = values }
            calibrationBytes = []
            nextCalibrationChunk = 0x44
        }
    }

    private func addEvent(_ message: String) {
        events.insert(message, at: 0)
        if events.count > 100 { events.removeLast(events.count - 100) }
    }

    private func send(_ data: Data) async -> Bool {
        guard let transport, link == .ready else { return false }
        return await withCheckedContinuation { continuation in
            transport.send(data) { continuation.resume(returning: $0) }
        }
    }

    private func request(_ data: Data, timeout: Duration = .seconds(3), accepts: @escaping (AuraFrame) -> Bool) async -> AuraFrame? {
        guard let transport, link == .ready, response == nil else { return nil }
        let token = UUID()
        return await withCheckedContinuation { continuation in
            response = Response(token: token, accepts: accepts, continuation: continuation)
            responseTimer = Task { @MainActor in
                try? await Task.sleep(for: timeout)
                guard !Task.isCancelled, self.response?.token == token else { return }
                self.finishResponse(nil)
            }
            transport.send(data) { [weak self] ok in
                if !ok, self?.response?.token == token { self?.finishResponse(nil) }
            }
        }
    }

    private func finishResponse(_ frame: AuraFrame?) {
        let pending = response
        response = nil
        responseTimer?.cancel()
        responseTimer = nil
        pending?.continuation.resume(returning: frame)
    }

    private func readCalibration(epoch: UUID) async -> [Int]? {
        calibrationBytes = []
        nextCalibrationChunk = 0x44
        for _ in 0..<3 {
            guard linkEpoch == epoch, link == .ready, safeToWriteProfile else { return nil }
            _ = await request(AuraProtocol.encode(0xa5, [0]), timeout: .milliseconds(1400)) {
                [weak self] frame in frame.command == 0x46 && self?.calibration.count == 20
            }
            if calibration.count == 20 { return calibration }
        }
        return nil
    }

    func readDeviceCalibration() {
        guard profileWritable, developerUnlocked else { return }
        modeBusy = true
        calibration = []
        let epoch = linkEpoch
        Task { @MainActor in
            let result = await readCalibration(epoch: epoch)
            guard linkEpoch == epoch else { return }
            modeBusy = false
            addEvent(result == nil ? text("未收到完整标定", "Calibration unavailable") :
                text("已读取 20 项设备标定值", "Read 20 device calibration values"))
        }
    }

    private func readModeSlot() async -> Int? {
        let source = await request(AuraProtocol.encode(0xa2, [0])) { $0.command == 0x3d }
        guard let source, let downloaded = AuraProtocol.downloadedMode(source.payload) else { return nil }
        if !downloaded { return 0 }
        let reply = await request(AuraProtocol.encode(0xa3, [0])) { $0.command == 0x3e }
        return reply.flatMap { AuraProtocol.downloadedSlot($0.payload) }
    }

    func refreshMode() {
        guard link == .ready, modeReady, !modeBusy, !vibrationBusy else { return }
        modeBusy = true
        let epoch = linkEpoch
        Task { @MainActor in
            let slot = await readModeSlot()
            guard linkEpoch == epoch else { return }
            modeBusy = false
            if let slot, let writtenRecipe, writtenRecipe.number == slot {
                modeConfirmed = true
                return
            }
            writtenRecipe = nil
            let previousCustom = slot != nil && prefs.lastWriteSlot == slot &&
                prefs.lastWriteID?.hasSuffix("_custom") == true
            activeProfile = previousCustom ? nil :
                HeatProfile.allCases.first { $0 != .comparison && $0.number == slot }
            modeConfirmed = activeProfile != nil
            modeMessage = modeConfirmed ? nil : text("配方内容未确认", "Profile contents unverified")
            if let activeProfile {
                prefs.lastConfirmedProfile = activeProfile.id
                persist()
            }
        }
    }

    func apply(_ profile: HeatProfile) {
        if profile == .comparison && !developerUnlocked { return }
        write(profile.recipe, profile: profile)
    }

    func applyCustom(base: HeatProfile, temperature: Int, duration: Int) {
        guard developerUnlocked, [.delicate, .intense, .batterySaver].contains(base) else { return }
        write(HeatProfile.custom(base, temperature: temperature, duration: duration), profile: nil)
    }

    private func write(_ recipe: HeatRecipe?, profile: HeatProfile?) {
        guard profileWritable else { return }
        modeBusy = true
        modeMessage = text("正在准备配方…", "Preparing profile…")
        let epoch = linkEpoch
        Task { @MainActor in
            let result = await transmit(recipe, epoch: epoch)
            guard linkEpoch == epoch else { return }
            modeBusy = false
            modeMessage = result ?? text("设备已确认生效槽位", "Device confirmed the active slot")
            if result == nil {
                prefs.lastWriteID = recipe?.id
                prefs.lastWriteSlot = recipe?.number ?? 0
                prefs.lastConfirmedProfile = profile?.id ?? "custom"
                activeProfile = profile
                writtenRecipe = recipe?.id.hasSuffix("_custom") == true ? recipe : nil
                modeConfirmed = true
                persist()
            }
            if let modeMessage { addEvent(modeMessage) }
        }
    }

    private func transmit(_ recipe: HeatRecipe?, epoch: UUID) async -> String? {
        let frames: [Data]
        if let recipe {
            let values = calibration.isEmpty ? await readCalibration(epoch: epoch) : calibration
            guard let values, let encoded = recipe.frames(calibration: values) else {
                return text("设备标定数据不完整，配方未发送", "Calibration incomplete. Profile not sent")
            }
            frames = encoded
        } else {
            frames = HeatProfile.factoryFrames
        }
        guard let commit = frames.last else { return text("配方为空", "Missing profile") }
        for (index, frame) in frames.dropLast().enumerated() {
            guard linkEpoch == epoch, link == .ready, safeToWriteProfile else {
                return text("设备不再待机，配方停止发送", "Device no longer idle. Transfer stopped")
            }
            modeMessage = text("发送 \(index + 1) / \(frames.count)", "Sending \(index + 1) / \(frames.count)")
            guard await send(frame) else { return text("蓝牙发送失败", "Bluetooth write failed") }
            try? await Task.sleep(for: .milliseconds(60))
        }
        guard linkEpoch == epoch, link == .ready, safeToWriteProfile else {
            return text("设备不再待机，配方未提交", "Device no longer idle. Profile not committed")
        }
        activeProfile = nil
        writtenRecipe = nil
        modeConfirmed = false
        modeMessage = text("等待设备确认…", "Waiting for device confirmation…")
        guard let reply = await request(commit, timeout: .seconds(5), accepts: { $0.command == 0x3f }),
              AuraProtocol.commitAccepted(reply.payload) == true else {
            return text("设备未确认提交，以下次回读为准", "Commit unconfirmed. Read the current mode again")
        }
        try? await Task.sleep(for: .milliseconds(600))
        guard linkEpoch == epoch, await readModeSlot() == (recipe?.number ?? 0) else {
            return text("回读未确认所选配方", "Readback did not confirm the selected profile")
        }
        return nil
    }
}
