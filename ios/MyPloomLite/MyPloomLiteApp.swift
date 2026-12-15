import SwiftUI

@main
struct MyPloomLiteApp: App {
    @StateObject private var model = AppModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootScreen(model: model)
                .preferredColorScheme(.dark)
                .tint(.ploomAccent)
                .onAppear { model.activate() }
                .onChange(of: scenePhase) { _, phase in
                    if phase == .active { model.activate() }
                    else if phase == .background { model.background() }
                }
        }
    }
}

extension Color {
    static let ploomBackground = Color(red: 0.067, green: 0.071, blue: 0.08)
    static let ploomPanel = Color(red: 0.106, green: 0.114, blue: 0.126)
    static let ploomAccent = Color(red: 0.855, green: 0.71, blue: 0.455)
}

private struct RootScreen: View {
    @ObservedObject var model: AppModel
    @State private var tab = RootScreen.initialTab

    private static var initialTab: Int {
        #if DEBUG && targetEnvironment(simulator)
        let args = ProcessInfo.processInfo.arguments
        if args.contains("--heat-tab") { return 1 }
        if args.contains("--usage-tab") { return 2 }
        if args.contains("--settings-tab") { return 3 }
        #endif
        return 0
    }

    var body: some View {
        if !model.accepted || !model.registered || !model.paired {
            SetupScreen(model: model)
        } else {
            TabView(selection: $tab) {
                DeviceScreen(model: model)
                    .tag(0).tabItem { Label(model.text("设备", "Device"), systemImage: "bolt.circle") }
                HeatScreen(model: model)
                    .tag(1).tabItem { Label(model.text("加热", "Heat"), systemImage: "flame") }
                UsageScreen(model: model)
                    .tag(2).tabItem { Label(model.text("统计", "Usage"), systemImage: "chart.bar.xaxis") }
                NavigationStack { SettingsScreen(model: model) }
                    .tag(3).tabItem { Label(model.text("设置", "Settings"), systemImage: "gearshape") }
            }
        }
    }
}

struct PloomPanel<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 14) { content }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(18)
            .background(Color.ploomPanel, in: RoundedRectangle(cornerRadius: 20))
            .overlay {
                RoundedRectangle(cornerRadius: 20).strokeBorder(.white.opacity(0.08))
            }
    }
}
