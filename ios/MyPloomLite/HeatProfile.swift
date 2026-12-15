import Foundation

enum HeatProfile: String, CaseIterable, Identifiable, Codable {
    case balanced, delicate, intense, batterySaver, comparison

    var id: String { rawValue }
    var number: Int { recipe?.number ?? 0 }
    var steps: [HeatStep] { recipe?.steps ?? [] }

    var recipe: HeatRecipe? {
        switch self {
        case .balanced: return nil
        case .delicate: return Self.delicateRecipe
        case .intense: return Self.intenseRecipe
        case .batterySaver: return Self.batteryRecipe
        case .comparison: return Self.comparisonRecipe
        }
    }

    static func custom(_ base: HeatProfile, temperature: Int, duration: Int) -> HeatRecipe {
        guard let recipe = base.recipe else {
            preconditionFailure("The AURA factory profile has no editable curve")
        }
        return recipe.adjustingHold(
            id: recipe.id + "_custom",
            temperature: temperature,
            duration: duration
        )
    }

    static let factoryFrames = [AuraProtocol.encode(0xA4, [0x00])]

    private static let delicateRecipe = HeatRecipe(
        id: "delicate", number: 1,
        steps: [
            HeatStep(60, 300), HeatStep(19, 300), HeatStep(15, 300, -0.013),
            HeatStep(15, -220), HeatStep(9, 221), HeatStep(231, 240, 0.009),
            HeatStep(75, 250, 0.009), HeatStep(15, 0, 0.025)
        ],
        d: 19, voltages: [3390, 3435, 3520, 4775, 4730, 4593],
        thresholds: [3340, 3315, 3300], d4: 24, d5: 20000
    )

    private static let intenseRecipe = HeatRecipe(
        id: "intense", number: 2,
        steps: [
            HeatStep(60, 320), HeatStep(23, 320), HeatStep(20, 320, -0.01),
            HeatStep(11, -255), HeatStep(6, 256), HeatStep(143, 275, 0.009)
        ],
        d: 23, voltages: [3425, 3470, 3555, 4810, 4765, 4628],
        thresholds: [3375, 3350, 3335], d4: 29, d5: 23100
    )

    private static let batteryRecipe = HeatRecipe(
        id: "battery", number: 3,
        steps: [
            HeatStep(60, 320), HeatStep(18, 320), HeatStep(20, 320, -0.012),
            HeatStep(14, -245), HeatStep(7, 245), HeatStep(4, 245, 0.01),
            HeatStep(110, 240, 0.009), HeatStep(25, 255, 0.009)
        ],
        d: 18, voltages: [3390, 3435, 3520, 4775, 4730, 4593],
        thresholds: [3340, 3315, 3300], d4: 24, d5: 22100
    )

    private static let comparisonRecipe = delicateRecipe.adjustingHold(
        id: "iluma_reference_custom", temperature: 245, duration: 231
    )
}

struct HeatStep: Equatable {
    let duration: Int
    let temperature: Int
    let gradient: Double

    init(_ duration: Int, _ temperature: Int, _ gradient: Double = 1000.0) {
        self.duration = duration
        self.temperature = temperature
        self.gradient = gradient
    }
}

struct HeatRecipe: Equatable {
    let id: String
    let number: Int
    let steps: [HeatStep]
    fileprivate let d: UInt8
    fileprivate let voltages: [Int]
    fileprivate let thresholds: [Int]
    fileprivate let d4: UInt8
    fileprivate let d5: Int

    fileprivate func adjustingHold(id: String, temperature: Int, duration: Int) -> HeatRecipe {
        var revised = steps
        let hold = steps.indices.filter { steps[$0].temperature > 0 && steps[$0].duration >= 30 }
            .max { steps[$0].duration < steps[$1].duration } ?? (steps.count - 1)
        revised[hold] = HeatStep(
            min(max(duration, 30), 255),
            min(max(temperature, 240), 320),
            steps[hold].gradient
        )
        return HeatRecipe(
            id: id, number: number, steps: revised, d: d, voltages: voltages,
            thresholds: thresholds, d4: d4, d5: d5
        )
    }

    func frames(calibration: [Int]) -> [Data]? {
        guard calibration.count >= 16,
              calibration.prefix(16).allSatisfy({ (0...65535).contains($0) }),
              let leaflet = Self.leaflet(for: calibration[7]) else { return nil }

        let stepFrames = (0..<20).map { index in
            let step = index < steps.count ? steps[index] : HeatStep(0, 0, 0)
            var payload: [UInt8] = index == 0 ? [0x01] : []
            payload += Self.littleEndian(Self.resistance(for: step.temperature, calibration: calibration))
            payload.append(UInt8(step.duration))
            payload += Self.littleEndian(step.temperature)
            payload += Self.littleEndian(Int(step.gradient * 1000.0), byteCount: 4)
            payload.append(0xFF)
            return AuraProtocol.encode(0xA7 + UInt8(index), payload)
        }

        let profile = [UInt8(number), 0x00, 0x0F, UInt8(steps.count), d, 0x00]
        let fixedFrames = [
            AuraProtocol.encode(0xBB, profile + Self.words([2215, 2176])),
            AuraProtocol.encode(0xBC, Self.words([100, 10, 10], byteCount: 4)),
            AuraProtocol.encode(0xBD, Self.words([100, 10], byteCount: 4)),
            AuraProtocol.encode(0xBE, Self.words([0, 0, 0, 150, 140, 117])),
            AuraProtocol.encode(0xC7, Self.words(voltages)),
            AuraProtocol.encode(0xC8, Self.words([64, 65, 68, 64, 65, 68])),
            AuraProtocol.encode(0xC9, Self.words(thresholds + thresholds + [70, 75, 85])),
            AuraProtocol.encode(0xD4, Array(repeating: d4, count: 10)),
            AuraProtocol.encode(0xD5, Self.words(Array(repeating: d5, count: 5))),
            AuraProtocol.encode(0xD6, Self.words(Array(repeating: d5, count: 5))),
            AuraProtocol.encode(0xD7, Array(repeating: 0, count: 10)),
            AuraProtocol.encode(0xD8, Array(repeating: 0, count: 10)),
            AuraProtocol.encode(0xFB, [number == 8 ? 1 : 0]),
            AuraProtocol.encode(0xCB, [1, 92, 3, 80, 55, 8, 8, 70, leaflet, 165, 13, 219, 26, 60, 100, 0, 10]),
            AuraProtocol.encode(0xCC, [1, 20, 5, 100, 0, 0, 10, 238, 2, 144, 31, 238, 2, 144, 31, 0, 0]),
            AuraProtocol.encode(0xCD, [1, 232, 3, 0, 0, 45, 7, 232, 3, 25, 1, 223, 0, 222, 3]),
            AuraProtocol.encode(0xCE, [1, 160, 15, 208, 7, 62, 168, 11]),
            AuraProtocol.encode(0xA4, [0x01])
        ]
        return stepFrames + fixedFrames
    }

    private static func resistance(for temperature: Int, calibration: [Int]) -> Int {
        if temperature == 0 || temperature == 1000 { return temperature }
        let target = abs(temperature)
        let magnitude: Int
        switch target {
        case 245: magnitude = calibration[3]
        case 250: magnitude = calibration[2]
        case 275: magnitude = calibration[1]
        case 320: magnitude = calibration[14]
        default:
            let low = Double(calibration[11] * (320 - target)) / 75.0
            let high = Double(calibration[15] * (target - 245)) / 75.0
            let slope = (low + high) / 1000.0
            let base = target == 300 ? 306.0 : Double(target)
            let divisor = calibration[8]
            let ratio = divisor == 0 ? 0 : Double(calibration[7]) / Double(divisor)
            let result = Double(calibration[3]) + slope * ratio * (base - Double(calibration[4]) / 10.0)
            let rounded = floor(abs(result) + 0.5)
            magnitude = Int(result < 0 ? -rounded : rounded)
        }
        return temperature < 0 ? -magnitude : magnitude
    }

    private static func leaflet(for value: Int) -> UInt8? {
        switch value {
        case 1294...1330: return 60
        case 1269...1293: return 62
        case 1245...1268: return 64
        case 1195...1244: return 65
        case 1171...1194: return 66
        case 1146...1170: return 68
        case 1122...1145: return 70
        default: return nil
        }
    }

    private static func littleEndian(_ value: Int, byteCount: Int = 2) -> [UInt8] {
        (0..<byteCount).map { UInt8(truncatingIfNeeded: value >> (8 * $0)) }
    }

    private static func words(_ values: [Int], byteCount: Int = 2) -> [UInt8] {
        values.flatMap { littleEndian($0, byteCount: byteCount) }
    }
}
