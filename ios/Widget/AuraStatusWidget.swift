import SwiftUI
import WidgetKit

private struct AuraStatusEntry: TimelineEntry {
    let date: Date
    let snapshot: WidgetSnapshot?
}

private struct AuraStatusProvider: TimelineProvider {
    func placeholder(in context: Context) -> AuraStatusEntry {
        let english = Locale.preferredLanguages.first?.hasPrefix("zh") != true
        let profile = english ? "Delicate" : "柔和"
        return AuraStatusEntry(
            date: .now,
            snapshot: WidgetSnapshot(battery: 72, lastConfirmedProfile: profile, english: english)
        )
    }

    func getSnapshot(in context: Context, completion: @escaping (AuraStatusEntry) -> Void) {
        completion(context.isPreview ? placeholder(in: context) : current())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<AuraStatusEntry>) -> Void) {
        let entry = current()
        completion(Timeline(entries: [entry], policy: .after(entry.date.addingTimeInterval(30 * 60))))
    }

    private func current() -> AuraStatusEntry {
        AuraStatusEntry(date: .now, snapshot: WidgetSnapshotStore.load())
    }
}

private struct AuraStatusView: View {
    @Environment(\.widgetFamily) private var family
    let entry: AuraStatusEntry

    private var english: Bool {
        entry.snapshot?.english ?? (Locale.preferredLanguages.first?.hasPrefix("zh") != true)
    }

    private var battery: Int? { entry.snapshot?.battery }
    private var profile: String? { entry.snapshot?.lastConfirmedProfile }
    private var accent: Color { Color(red: 0.86, green: 0.73, blue: 0.51) }
    private var secondary: Color { .white.opacity(0.68) }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Label("Ploom AURA", systemImage: "capsule.portrait")
                .font(.caption.weight(.semibold))
                .foregroundStyle(accent)

            if family == .systemMedium {
                HStack(alignment: .center, spacing: 14) {
                    batteryReading
                    Divider().overlay(.white.opacity(0.14))
                    profileReading
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                .frame(maxHeight: .infinity)
            } else {
                batteryReading
                    .frame(maxHeight: .infinity, alignment: .center)
                profileReading
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .foregroundStyle(.white)
        .containerBackground(for: .widget) {
            Color(red: 0.09, green: 0.09, blue: 0.10)
        }
    }

    private var batteryReading: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(english ? "Last battery" : "最近电量")
                .font(.caption2)
                .foregroundStyle(secondary)
            Text(battery.map { "\($0)%" } ?? "—")
                .font(.system(size: 35, weight: .semibold, design: .monospaced))
                .fontWidth(.condensed)
                .lineLimit(1)
                .minimumScaleFactor(0.65)
        }
        .accessibilityElement(children: .combine)
    }

    private var profileReading: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(english ? "Last confirmed profile" : "上次确认模式")
                .font(.caption2)
                .foregroundStyle(secondary)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            Text(profile ?? "—")
                .font(.subheadline.weight(.semibold))
                .lineLimit(family == .systemMedium ? 2 : 1)
                .minimumScaleFactor(0.7)
        }
        .accessibilityElement(children: .combine)
    }
}

@main
struct AuraStatusWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: WidgetSnapshotStore.kind, provider: AuraStatusProvider()) { entry in
            AuraStatusView(entry: entry)
        }
        .configurationDisplayName("Ploom AURA")
        .description("Shows the last known battery level and confirmed heating profile.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
