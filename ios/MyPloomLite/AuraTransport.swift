import CoreBluetooth
import Foundation

enum AuraLinkState: Equatable {
    case idle
    case unavailable(String)
    case scanning
    case connecting
    case ready
    case failed(String)
}

struct AuraPeripheral: Identifiable, Equatable {
    let id: UUID
    let name: String
    let rssi: Int
}

// The transport and its delegate callbacks run on the main queue.
final class AuraTransport: NSObject {
    var english = false
    var onState: ((AuraLinkState) -> Void)?
    var onDiscovery: (([AuraPeripheral]) -> Void)?
    var onPacket: ((Data) -> Void)?
    var onBattery: ((Int) -> Void)?
    var onRSSI: ((Int) -> Void)?
    var onInfo: ((String, String) -> Void)?

    private enum UUIDs {
        static let command = CBUUID(string: "53654011-A391-4A65-83FA-BC58084ACA28")
        static let indication = CBUUID(string: "53654012-A391-4A65-83FA-BC58084ACA28")
        static let battery = CBUUID(string: "2A19")
        static let info: [CBUUID: String] = [
            CBUUID(string: "2A24"): "model",
            CBUUID(string: "2A29"): "manufacturer",
            CBUUID(string: "2A26"): "firmware",
            CBUUID(string: "2A28"): "software",
            CBUUID(string: "2A25"): "serial"
        ]
        static let characteristics = [command, indication, battery] + Array(info.keys)
    }

    private enum Action: Equatable {
        case scan
        case connect(UUID)
    }

    private struct Write {
        let data: Data
        let completion: (Bool) -> Void
        var offset = 0
    }

    private enum BatteryStage { case standard, aura }

    private let scanTimeout: TimeInterval = 12
    private let connectTimeout: TimeInterval = 15
    private let writeTimeout: TimeInterval = 3
    private var manager: CBCentralManager?
    private var state: AuraLinkState = .idle
    private var pendingAction: Action?
    private var scanAction: Action?
    private var selectedID: UUID?
    private var discovered: [UUID: (AuraPeripheral, CBPeripheral)] = [:]
    private var peripheral: CBPeripheral?
    private var retiring: CBPeripheral?
    private var pendingServices = Set<ObjectIdentifier>()
    private var command: CBCharacteristic?
    private var indication: CBCharacteristic?
    private var battery: CBCharacteristic?
    private var deviceInfo: [CBCharacteristic] = []
    private var linkDeadline: DispatchWorkItem?
    private var retryWork: DispatchWorkItem?
    private var writes: [Write] = []
    private var chunkEnd: Int?
    private var writeDeadline: DispatchWorkItem?
    private var batteryDeadline: DispatchWorkItem?
    private var batteryRead: (token: UUID, stage: BatteryStage)?

    func startScan() {
        selectedID = nil
        request(.scan)
    }

    func connect(_ id: UUID) {
        selectedID = id
        if peripheral?.identifier != id || scanAction != nil {
            request(.connect(id))
        }
    }

    func reconnect(_ id: UUID) {
        guard scanAction != .scan, pendingAction != .scan,
              peripheral?.identifier != id, scanAction != .connect(id) else { return }
        connect(id)
    }

    func stopScan() {
        if pendingAction == .scan { pendingAction = nil }
        if scanAction == .scan {
            endScan()
            publish(.idle)
        }
    }

    func disconnect() {
        selectedID = nil
        pendingAction = nil
        retryWork?.cancel()
        endScan()
        closeLink(.idle, cancelConnection: true)
    }

    func send(_ data: Data, completion: @escaping (Bool) -> Void) {
        guard state == .ready, !data.isEmpty, peripheral != nil, command != nil else {
            completion(false)
            return
        }
        writes.append(Write(data: data, completion: completion))
        pumpWrites()
    }

    func readBattery() {
        guard state == .ready, let peripheral, batteryRead == nil else { return }
        batteryRead = (UUID(), .standard)
        if let battery {
            peripheral.readValue(for: battery)
            scheduleBatteryDeadline(after: 0.8) { [weak self] in self?.requestAuraBattery() }
        } else {
            requestAuraBattery()
        }
    }

    func readRSSI() {
        if state == .ready { peripheral?.readRSSI() }
    }

    private func request(_ action: Action) {
        retryWork?.cancel()
        endScan()
        pendingAction = action
        if manager == nil {
            manager = CBCentralManager(delegate: self, queue: .main, options: [
                CBCentralManagerOptionShowPowerAlertKey: false
            ])
        }
        if peripheral != nil {
            closeLink(.connecting, cancelConnection: true)
        }
        runPendingAction()
    }

    private func runPendingAction() {
        guard let manager, let action = pendingAction, retiring == nil else { return }
        switch manager.state {
        case .poweredOn:
            pendingAction = nil
        case .unknown, .resetting:
            return
        default:
            publish(.unavailable(bluetoothMessage(for: manager.state)))
            return
        }
        switch action {
        case .scan:
            discovered.removeAll()
            onDiscovery?([])
            beginScan(.scan)
        case let .connect(id):
            if let known = discovered[id]?.1 ?? manager.retrievePeripherals(withIdentifiers: [id]).first {
                beginConnection(known)
            } else {
                beginScan(.connect(id))
            }
        }
    }

    private func beginScan(_ action: Action) {
        scanAction = action
        manager?.scanForPeripherals(withServices: nil, options: nil)
        scheduleLinkDeadline(after: scanTimeout) { [weak self] in
            guard let self else { return }
            self.endScan()
            if action == .scan && !self.discovered.isEmpty {
                self.publish(.idle)
            } else {
                self.publish(.failed(self.message(
                    "未找到 Ploom AURA。请确认设备蓝灯正在慢闪。",
                    "Ploom AURA wasn't found. Check that the blue light is blinking slowly."
                )))
            }
        }
        publish(action == .scan ? .scanning : .connecting)
    }

    private func endScan() {
        guard scanAction != nil else { return }
        if manager?.state == .poweredOn { manager?.stopScan() }
        scanAction = nil
        linkDeadline?.cancel()
        linkDeadline = nil
    }

    private func beginConnection(_ device: CBPeripheral) {
        endScan()
        peripheral = device
        device.delegate = self
        manager?.connect(device)
        scheduleConnectionDeadline()
        publish(.connecting)
    }

    private func scheduleConnectionDeadline() {
        scheduleLinkDeadline(after: connectTimeout) { [weak self] in
            guard let self else { return }
            self.failLink(self.message(
                "连接超时。请确认 AURA 在附近且未连接其他客户端。",
                "Connection timed out. Keep AURA nearby and disconnect it from any other app."
            ))
        }
    }

    private func scheduleLinkDeadline(after delay: TimeInterval, _ action: @escaping () -> Void) {
        linkDeadline?.cancel()
        let work = DispatchWorkItem(block: action)
        linkDeadline = work
        DispatchQueue.main.asyncAfter(deadline: .now() + delay, execute: work)
    }

    private func failLink(_ message: String) {
        closeLink(.failed(message), cancelConnection: true)
    }

    private func closeLink(_ nextState: AuraLinkState, cancelConnection: Bool) {
        let previous = peripheral
        peripheral = nil
        previous?.delegate = nil
        if cancelConnection, let previous, manager?.state == .poweredOn {
            retiring = previous
            manager?.cancelPeripheralConnection(previous)
        }
        linkDeadline?.cancel()
        linkDeadline = nil
        pendingServices.removeAll()
        command = nil
        indication = nil
        battery = nil
        deviceInfo.removeAll()
        finishBatteryRequest()
        writeDeadline?.cancel()
        writeDeadline = nil
        chunkEnd = nil
        let abandoned = writes
        writes.removeAll()
        publish(nextState)
        abandoned.forEach { $0.completion(false) }
    }

    private func didClose(_ device: CBPeripheral, error: Error?) {
        if retiring === device {
            retiring = nil
            runPendingAction()
            return
        }
        guard peripheral === device else { return }
        let reconnectID = state == .ready ? selectedID : nil
        let reason = error?.localizedDescription ?? message("设备连接已断开。", "The device disconnected.")
        closeLink(.failed(reason), cancelConnection: false)
        if let reconnectID, selectedID == reconnectID, peripheral == nil, scanAction == nil {
            let work = DispatchWorkItem { [weak self] in
                guard let self, self.selectedID == reconnectID else { return }
                self.reconnect(reconnectID)
            }
            retryWork = work
            DispatchQueue.main.asyncAfter(deadline: .now() + 1, execute: work)
        }
    }

    private func publish(_ nextState: AuraLinkState) {
        guard state != nextState else { return }
        state = nextState
        onState?(nextState)
    }

    private func bluetoothMessage(for state: CBManagerState) -> String {
        switch state {
        case .poweredOff:
            return message("请在 iPhone 上开启蓝牙。", "Turn on Bluetooth on your iPhone.")
        case .unauthorized:
            return message(
                "请在 iPhone 设置中允许 My Ploom Lite 使用蓝牙。",
                "Allow My Ploom Lite to use Bluetooth in iPhone Settings."
            )
        case .unsupported:
            return message("当前环境不支持低功耗蓝牙。", "Bluetooth Low Energy is unavailable on this device.")
        default:
            return message("蓝牙暂不可用。", "Bluetooth is temporarily unavailable.")
        }
    }

    private func message(_ chinese: String, _ translation: String) -> String {
        english ? translation : chinese
    }

    private func pumpWrites() {
        guard state == .ready, chunkEnd == nil, let peripheral, let command, let write = writes.first else { return }
        let chunkSize = min(244, peripheral.maximumWriteValueLength(for: .withResponse))
        guard chunkSize > 0 else {
            failLink(message("设备蓝牙写入通道不可用。", "The Bluetooth write channel is unavailable."))
            return
        }
        let end = min(write.offset + chunkSize, write.data.count)
        let startIndex = write.data.index(write.data.startIndex, offsetBy: write.offset)
        let endIndex = write.data.index(write.data.startIndex, offsetBy: end)
        let work = DispatchWorkItem { [weak self] in
            guard let self else { return }
            self.failLink(self.message("蓝牙写入超时，连接已断开。", "A Bluetooth write timed out. The device was disconnected."))
        }
        chunkEnd = end
        writeDeadline = work
        DispatchQueue.main.asyncAfter(deadline: .now() + writeTimeout, execute: work)
        peripheral.writeValue(write.data.subdata(in: startIndex..<endIndex), for: command, type: .withResponse)
    }

    private func requestAuraBattery() {
        guard let request = batteryRead, request.stage == .standard else { return }
        batteryDeadline?.cancel()
        batteryRead = (request.token, .aura)
        send(AuraProtocol.encode(0x7b, [0x00])) { [weak self] written in
            guard let self, self.batteryRead?.token == request.token else { return }
            if written {
                self.scheduleBatteryDeadline(after: 2) { [weak self] in self?.finishBatteryRequest() }
            } else {
                self.finishBatteryRequest()
            }
        }
    }

    private func scheduleBatteryDeadline(after delay: TimeInterval, _ action: @escaping () -> Void) {
        batteryDeadline?.cancel()
        let work = DispatchWorkItem(block: action)
        batteryDeadline = work
        DispatchQueue.main.asyncAfter(deadline: .now() + delay, execute: work)
    }

    private func finishBatteryRequest() {
        batteryDeadline?.cancel()
        batteryDeadline = nil
        batteryRead = nil
    }

    private func receiveBattery(_ percent: Int) {
        guard (0...100).contains(percent) else { return }
        finishBatteryRequest()
        onBattery?(percent)
    }

    private func receiveAuraPacket(_ data: Data) {
        for frame in AuraProtocol.parse(data) where frame.command == 0x3c {
            if let level = AuraProtocol.batteryLevel(frame.payload) { receiveBattery(level) }
        }
        if state == .ready { onPacket?(data) }
    }
}

extension AuraTransport: CBCentralManagerDelegate {
    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        switch central.state {
        case .poweredOn:
            guard peripheral == nil, scanAction == nil else { return }
            if pendingAction == nil, let selectedID { pendingAction = .connect(selectedID) }
            if pendingAction == nil { publish(.idle) }
            runPendingAction()
        case .unknown:
            break
        default:
            retryWork?.cancel()
            if pendingAction == nil { pendingAction = scanAction }
            endScan()
            retiring = nil
            closeLink(.unavailable(bluetoothMessage(for: central.state)), cancelConnection: false)
        }
    }

    func centralManager(
        _ central: CBCentralManager,
        didDiscover device: CBPeripheral,
        advertisementData: [String: Any],
        rssi: NSNumber
    ) {
        guard let scanAction else { return }
        if case let .connect(id) = scanAction {
            if device.identifier == id { beginConnection(device) }
            return
        }
        let names = [advertisementData[CBAdvertisementDataLocalNameKey] as? String, device.name]
        guard let name = names.compactMap({ $0 }).first(where: { $0.lowercased().hasPrefix("ploom") }) else { return }
        let result = AuraPeripheral(id: device.identifier, name: name, rssi: rssi.intValue)
        discovered[device.identifier] = (result, device)
        onDiscovery?(discovered.values.map(\.0).sorted {
            if $0.rssi != $1.rssi { return $0.rssi > $1.rssi }
            if $0.name != $1.name { return $0.name < $1.name }
            return $0.id.uuidString < $1.id.uuidString
        })
    }

    func centralManager(_ central: CBCentralManager, didConnect device: CBPeripheral) {
        guard peripheral === device else { return }
        scheduleConnectionDeadline()
        device.discoverServices(nil)
    }

    func centralManager(_ central: CBCentralManager, didFailToConnect device: CBPeripheral, error: Error?) {
        didClose(device, error: error)
    }

    func centralManager(_ central: CBCentralManager, didDisconnectPeripheral device: CBPeripheral, error: Error?) {
        didClose(device, error: error)
    }
}

extension AuraTransport: CBPeripheralDelegate {
    func peripheral(_ device: CBPeripheral, didDiscoverServices error: Error?) {
        guard peripheral === device else { return }
        guard error == nil, let services = device.services, !services.isEmpty else {
            failLink(message("无法发现设备的蓝牙服务。", "Could not discover the device's Bluetooth services."))
            return
        }
        pendingServices = Set(services.map(ObjectIdentifier.init))
        services.forEach { device.discoverCharacteristics(UUIDs.characteristics, for: $0) }
    }

    func peripheral(_ device: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        guard peripheral === device, pendingServices.remove(ObjectIdentifier(service)) != nil else { return }
        if error == nil {
            for characteristic in service.characteristics ?? [] {
                let uuid = characteristic.uuid
                if uuid == UUIDs.command, characteristic.properties.contains(.write) {
                    command = characteristic
                } else if uuid == UUIDs.indication, !characteristic.properties.intersection([.indicate, .notify]).isEmpty {
                    indication = characteristic
                } else if characteristic.properties.contains(.read) {
                    if uuid == UUIDs.battery { battery = characteristic }
                    if UUIDs.info[uuid] != nil { deviceInfo.append(characteristic) }
                }
            }
        }
        guard pendingServices.isEmpty else { return }
        guard command != nil, let indication else {
            failLink(message("未找到 AURA 的蓝牙通道。请确认设备型号。", "AURA's Bluetooth channels are missing. Check the device model."))
            return
        }
        device.setNotifyValue(true, for: indication)
    }

    func peripheral(_ device: CBPeripheral, didUpdateNotificationStateFor characteristic: CBCharacteristic, error: Error?) {
        guard peripheral === device, indication === characteristic else { return }
        guard error == nil, characteristic.isNotifying else {
            failLink(message("无法订阅 AURA 的设备上报。", "Could not subscribe to AURA's device updates."))
            return
        }
        linkDeadline?.cancel()
        linkDeadline = nil
        deviceInfo.forEach { device.readValue(for: $0) }
        publish(.ready)
    }

    func peripheral(_ device: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        guard peripheral === device, state == .ready else { return }
        guard error == nil, let value = characteristic.value else {
            if battery === characteristic { requestAuraBattery() }
            return
        }
        if indication === characteristic {
            receiveAuraPacket(value)
        } else if battery === characteristic, let percent = value.first {
            receiveBattery(Int(percent))
        } else if let key = UUIDs.info[characteristic.uuid], let text = String(data: value, encoding: .utf8) {
            let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines.union(.controlCharacters))
            if !trimmed.isEmpty { onInfo?(key, trimmed) }
        }
    }

    func peripheral(_ device: CBPeripheral, didWriteValueFor characteristic: CBCharacteristic, error: Error?) {
        guard peripheral === device, command === characteristic, let end = chunkEnd, !writes.isEmpty else { return }
        if let error {
            failLink(error.localizedDescription)
            return
        }
        writeDeadline?.cancel()
        writeDeadline = nil
        chunkEnd = nil
        writes[0].offset = end
        if end == writes[0].data.count {
            let completed = writes.removeFirst()
            completed.completion(true)
        }
        pumpWrites()
    }

    func peripheral(_ device: CBPeripheral, didReadRSSI rssi: NSNumber, error: Error?) {
        guard peripheral === device, state == .ready, error == nil, (-127...0).contains(rssi.intValue) else { return }
        onRSSI?(rssi.intValue)
    }
}
