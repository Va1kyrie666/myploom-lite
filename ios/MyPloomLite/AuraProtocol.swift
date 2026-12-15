import Foundation

struct AuraFrame: Equatable {
    let command: UInt8
    let payload: [UInt8]
}

enum AuraProtocol {
    static func encode(_ command: UInt8, _ payload: [UInt8] = []) -> Data {
        precondition(payload.count < 255, "AURA frames use a one-byte length")
        return Data([UInt8(payload.count + 1), command] + payload)
    }

    static func parse(_ data: Data) -> [AuraFrame] {
        let bytes = Array(data)
        var frames: [AuraFrame] = []
        var offset = 0
        while bytes.count - offset >= 2 {
            let length = Int(bytes[offset])
            let end = offset + 1 + length
            guard length > 0, end <= bytes.count else { break }
            frames.append(AuraFrame(
                command: bytes[offset + 1],
                payload: Array(bytes[(offset + 2)..<end])
            ))
            offset = end
        }
        return frames
    }

    static func word(_ bytes: [UInt8], _ offset: Int = 0) -> Int? {
        guard bytes.indices.contains(offset), bytes.count - offset >= 2 else { return nil }
        return Int(bytes[offset]) | (Int(bytes[offset + 1]) << 8)
    }

    static func deviceStatus(_ value: UInt8?) -> Int? {
        guard let value else { return nil }
        let highestBit = 0x80 >> value.leadingZeroBitCount
        switch highestBit {
        case 0x00, 0x40: return 0x00
        case 0x01, 0x02, 0x04, 0x08, 0x10, 0x20: return highestBit
        default: return nil
        }
    }

    static func batteryLevel(_ payload: [UInt8]) -> Int? {
        guard let level = word(payload), level <= 100 else { return nil }
        return level
    }

    static func batteryHealth(_ payload: [UInt8]) -> Int? {
        guard let health = payload.first, health <= 100 else { return nil }
        return Int(health)
    }

    static func charging(_ payload: [UInt8]) -> Bool? {
        guard payload.count >= 2 else { return nil }
        switch payload[1] {
        case 0...6: return true
        case 7: return false
        default: return nil
        }
    }

    static let usbCableStatusRequest = encode(0xf1, [0x07, 0xff, 0xff])

    static func usbCableConnected(_ frame: AuraFrame) -> Bool? {
        // The ADC record is [type, sequence] followed by seven little-endian words.
        guard frame.command == 0xf2, frame.payload.count == 16, frame.payload[0] == 7,
              let cc1 = word(frame.payload, 4), let cc2 = word(frame.payload, 6) else { return nil }
        let strongestCC = max(cc1, cc2)
        // A sleeping ADC can return zeros. Unplugged lines normally read around 28.
        return strongestCC == 0 ? nil : strongestCC > 100
    }

    static func vibrating(_ payload: [UInt8]) -> Bool? {
        payload.first.map { $0 == 0 }
    }

    static func logCounts(_ payload: [UInt8]) -> (smoking: Int?, charging: Int?) {
        (word(payload, 0), word(payload, 2))
    }

    static func downloadedMode(_ payload: [UInt8]) -> Bool? {
        switch payload.first {
        case 0: return false
        case 1: return true
        default: return nil
        }
    }

    static func downloadedSlot(_ payload: [UInt8]) -> Int? {
        guard payload.count >= 2 else { return nil }
        return Int(payload[1])
    }

    static func commitAccepted(_ payload: [UInt8]) -> Bool? {
        payload.first.map { $0 == 0 }
    }

    static func calibration(_ payload: [UInt8]) -> [Int]? {
        guard payload.count == 40 else { return nil }
        return stride(from: 0, to: payload.count, by: 2).map { offset in
            Int(payload[offset]) | (Int(payload[offset + 1]) << 8)
        }
    }
}
