import SwiftUI
import WellBeCore

@main
struct WellBeMacApp: App {
    @StateObject private var viewModel = WellBeMacViewModel()

    var body: some Scene {
        // Main minimalist window with detailed tabs
        WindowGroup("WellBe") {
            TabView {
                TodayMacView(viewModel: viewModel)
                    .tabItem { Label("Bugün", systemImage: "house") }
                TrendsMacView(viewModel: viewModel)
                    .tabItem { Label("Trendler", systemImage: "chart.bar") }
                HabitsMacView(viewModel: viewModel)
                    .tabItem { Label("Hedefler", systemImage: "checkmark.circle") }
                SourcesMacView(viewModel: viewModel)
                    .tabItem { Label("Kaynaklar", systemImage: "slider.horizontal.3") }
            }
            .frame(minWidth: 580, minHeight: 520)
        }

        // Menu bar companion (separate from desktop WidgetKit widget)
        MenuBarExtra {
            MenuBarPopoverView(viewModel: viewModel)
        } label: {
            let scoreText = viewModel.breakdown.totalScore.map { "\($0)" } ?? "—"
            Label("WellBe \(scoreText)", systemImage: "leaf.circle")
        }
        .menuBarExtraStyle(.window)
    }
}
