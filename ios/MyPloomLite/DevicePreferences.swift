import Foundation

enum BodyColor: String, CaseIterable, Identifiable, Codable {
    case jetBlack, roseGold, navyBlue, silver, glacierWhite
    case amberHaze, bronzeRoyal, aquaGreen, purpleDusk, fuchsiaFlare
    case crimsonRed, tealElectricPop, urbanBorealis, ocean, iris

    var id: String { rawValue }

    private var details: (zh: String, en: String, rgb: UInt32) {
        switch self {
        case .jetBlack: return ("曜石黑", "Jet Black", 0x4A4D54)
        case .roseGold: return ("玫瑰金", "Rose Gold", 0xD7AEA5)
        case .navyBlue: return ("海军蓝", "Navy Blue", 0x5376A5)
        case .silver: return ("月光银", "Luna Silver", 0xBFC6D0)
        case .glacierWhite: return ("冰川白", "Glacier White", 0xF6F6F1)
        case .amberHaze: return ("琥珀黄", "Amber Haze", 0xF5C54C)
        case .bronzeRoyal: return ("皇家铜", "Bronze Royal", 0xC08D68)
        case .aquaGreen: return ("水漾绿", "Aqua Green", 0x519680)
        case .purpleDusk: return ("暮光紫", "Purple Dusk", 0x8057A6)
        case .fuchsiaFlare: return ("艳粉色", "Fuchsia Flare", 0xDF5397)
        case .crimsonRed: return ("绯红", "Crimson Red", 0xCC304A)
        case .tealElectricPop: return ("电光青", "Teal Electric Pop", 0x28C2BC)
        case .urbanBorealis: return ("都市极光", "Urban Borealis", 0x8558AB)
        case .ocean: return ("深海蓝", "Ocean Blue", 0x5F8FBA)
        case .iris: return ("暮紫", "Evening Violet", 0xA68EC6)
        }
    }

    var zh: String { details.zh }
    var en: String { details.en }
    private var end: UInt32 { self == .urbanBorealis ? 0x368C7B : details.rgb }
    var red: Double { Double((details.rgb >> 16) & 0xff) / 255 }
    var green: Double { Double((details.rgb >> 8) & 0xff) / 255 }
    var blue: Double { Double(details.rgb & 0xff) / 255 }
    var endRed: Double { Double((end >> 16) & 0xff) / 255 }
    var endGreen: Double { Double((end >> 8) & 0xff) / 255 }
    var endBlue: Double { Double(end & 0xff) / 255 }
}

struct UsageDay: Identifiable, Equatable {
    let date: Date
    let sessions: Int
    var id: Date { date }
}

struct DevicePreferences: Codable {
    var english = false
    var accepted = false
    var serial = ""
    var deviceID: UUID?
    var deviceName = ""
    var bodyColor = BodyColor.silver
    var developerUnlocked = false
    var notifications = false
    var demo = false
    var battery: Int?
    var usage: [String: Int] = [:]
    var lastWriteID: String?
    var lastWriteSlot: Int?
    var lastConfirmedProfile: String?
}

struct UsageCalendar {
    let calendar: Calendar

    init(timeZone: TimeZone = .current) {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        self.calendar = calendar
    }

    func key(for date: Date) -> String {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year!, parts.month!, parts.day!)
    }

    func week(ending now: Date, counts: [String: Int]) -> [UsageDay] {
        let today = calendar.startOfDay(for: now)
        return (-6...0).compactMap { offset in
            guard let date = calendar.date(byAdding: .day, value: offset, to: today) else { return nil }
            return UsageDay(date: date, sessions: counts[key(for: date), default: 0])
        }
    }
}
