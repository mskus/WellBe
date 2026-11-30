import SwiftUI
import WellBeCore

struct MenuBarPopoverView: View {
    @ObservedObject var viewModel: WellBeMacViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("WellBe")
                        .font(.headline)
                    Text(viewModel.observerStatus)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Text(viewModel.breakdown.totalScore.map { "\($0)/100" } ?? "—")
                    .font(.title2.bold())
            }

            Divider()

            HStack(spacing: 12) {
                Label(
                    "\(viewModel.today.digitalBalance.macActiveMinutes ?? 0) dk",
                    systemImage: "desktopcomputer"
                )
                Spacer()
                Label(
                    "Sosyal: \(viewModel.today.digitalBalance.macSocialMinutes ?? 0) dk",
                    systemImage: "hourglass"
                )
            }
            .font(.subheadline)

            // Quick supportive mood check-in
            VStack(alignment: .leading, spacing: 6) {
                Text("Hızlı ruh hâli")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                HStack(spacing: 6) {
                    ForEach([1, 2, 3, 4, 5], id: \.self) { level in
                        let selected = viewModel.today.checkIn.moodLevel == level
                        Button {
                            viewModel.updateCheckIn(mood: level)
                        } label: {
                            Text(WellBeScoreCalculator.moodLabelTr(level))
                                .font(.caption)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 4)
                        }
                        .buttonStyle(.bordered)
                        .tint(selected ? .accentColor : .secondary)
                    }
                }
            }

            Divider()

            HStack {
                Toggle(
                    "Takibi duraklat",
                    isOn: Binding(
                        get: { viewModel.persisted.macTrackingSettings.paused },
                        set: { paused in viewModel.updateTrackingSettings { $0.paused = paused } }
                    )
                )
                .toggleStyle(.switch)
                .controlSize(.small)

                Spacer()

                Button("Çıkış") {
                    NSApplication.shared.terminate(nil)
                }
                .buttonStyle(.borderless)
                .font(.caption)
            }
        }
        .padding(14)
        .frame(width: 320)
    }
}
