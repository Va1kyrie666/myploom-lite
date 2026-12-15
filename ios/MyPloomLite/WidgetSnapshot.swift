import Foundation

struct WidgetSnapshot: Codable, Equatable {
    let battery: Int?
    let lastConfirmedProfile: String?
    let english: Bool
}

enum WidgetSnapshotStore {
    static let kind = "MyPloomLite.DeviceStatus"
    private static let key = "ploom.widget.snapshot.v1"

    static func load() -> WidgetSnapshot? {
        decode(defaults()?.data(forKey: key))
    }

    /// Returns true when the shared data changed and the widget can reload.
    @discardableResult
    static func publish(_ snapshot: WidgetSnapshot?) -> Bool {
        guard let defaults = defaults() else { return false }
        let previous = defaults.data(forKey: key)
        if let snapshot {
            guard decode(previous) != snapshot,
                  let data = try? JSONEncoder().encode(snapshot) else { return false }
            defaults.set(data, forKey: key)
        } else {
            guard previous != nil else { return false }
            defaults.removeObject(forKey: key)
        }
        return true
    }

    private static func defaults() -> UserDefaults? {
        guard let suite = Bundle.main.object(forInfoDictionaryKey: "PloomWidgetAppGroup") as? String,
              suite.hasPrefix("group."),
              FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: suite) != nil else { return nil }
        return UserDefaults(suiteName: suite)
    }

    private static func decode(_ data: Data?) -> WidgetSnapshot? {
        data.flatMap { try? JSONDecoder().decode(WidgetSnapshot.self, from: $0) }
    }
}
