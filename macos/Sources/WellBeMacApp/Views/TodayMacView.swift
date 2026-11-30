import SwiftUI
import WellBeCore

struct TodayMacView: View {
    @ObservedObject var viewModel: WellBeMacViewModel
    @State private var showBreakdown = false
    @State private var noteText = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                // Header & score ring
                HStack(spacing: 20) {
                    ZStack {
                        Circle()
                            .stroke(Color.secondary.opacity(0.2), lineWidth: 10)
                        Circle()
                            .trim(from: 0, to: CGFloat(viewModel.breakdown.totalScore ?? 0) / 100.0)
                            .stroke(Color.accentColor, style: StrokeStyle(lineWidth: 10, lineCap: .round))
                            .rotationEffect(.degrees(-90))
                        VStack(spacing: 2) {
                            Text(viewModel.breakdown.totalScore.map(String.init) ?? "—")
                                .font(.title.bold())
                            Text("/ 100")
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                        }
                    }
                    .frame(width: 96, height: 96)

                    VStack(alignment: .leading, spacing: 6) {
                        Text("Bugün • \(viewModel.today.date)")
                            .font(.headline)
                        if !viewModel.breakdown.missingDomains.isEmpty {
                            Text("Eksik kaynak (\(viewModel.breakdown.missingDomains.map(\.labelTr).joined(separator: ", "))) sıfır sayılmadı.")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Button(showBreakdown ? "Hesabı gizle" : "Puan nasıl hesaplandı?") {
                            showBreakdown.toggle()
                        }
                        .buttonStyle(.link)
                        .font(.caption)
                    }
                    Spacer()
                }
                .padding()
                .background(.quaternary.opacity(0.4), in: RoundedRectangle(cornerRadius: 12))

                if showBreakdown {
                    VStack(alignment: .leading, spacing: 8) {
                        ForEach(viewModel.breakdown.details) { item in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("\(item.domain.labelTr) (%\(item.weightPercent)) • \(item.status.labelTr)")
                                        .font(.subheadline.weight(.medium))
                                    Text(item.explanation)
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                Text(item.score.map(String.init) ?? "Eksik")
                                    .font(.subheadline.bold())
                            }
                        }
                    }
                    .padding()
                    .background(.quaternary.opacity(0.3), in: RoundedRectangle(cornerRadius: 12))
                }

                // Core indicators
                LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 12) {
                    MacMetricTile(
                        icon: "desktopcomputer",
                        title: "Mac Aktif",
                        value: viewModel.today.digitalBalance.macActiveMinutes.map { "\($0) dk" } ?? "Ölçülüyor",
                        subtitle: viewModel.today.digitalBalance.macStatus.labelTr
                    )
                    MacMetricTile(
                        icon: "hourglass",
                        title: "Sosyal Medya",
                        value: "\(viewModel.today.digitalBalance.macSocialMinutes ?? 0) / \(viewModel.persisted.routineGoals.socialMediaDailyLimitMinutes) dk",
                        subtitle: viewModel.persisted.macTrackingSettings.enableBrowserDomainTracking ? "Uygulama + Domain" : "Yalnızca uygulama"
                    )
                    MacMetricTile(
                        icon: "moon.stars",
                        title: "Uyku",
                        value: viewModel.today.health.sleepMinutes.map { "\($0 / 60)s \($0 % 60)dk" } ?? "Eksik",
                        subtitle: viewModel.today.health.sourceLabel
                    )
                    MacMetricTile(
                        icon: "figure.walk",
                        title: "Hareket",
                        value: viewModel.today.health.steps.map { "\($0) adım" } ?? "Eksik",
                        subtitle: viewModel.today.health.sourceLabel
                    )
                }

                // Gentle social media threshold alert
                let socialMin = viewModel.today.digitalBalance.macSocialMinutes ?? 0
                let socialLimit = viewModel.persisted.routineGoals.socialMediaDailyLimitMinutes
                if socialMin >= Int(Double(socialLimit) * 0.8) {
                    Label(
                        "Sosyal medya süresi günlük hedefe yaklaştı (\(socialMin) / \(socialLimit) dk). Kısa bir mola iyi gelebilir.",
                        systemImage: "bell"
                    )
                    .font(.caption)
                    .padding(10)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color.accentColor.opacity(0.12), in: RoundedRectangle(cornerRadius: 10))
                }

                // Supportive mood check-in
                VStack(alignment: .leading, spacing: 10) {
                    Label("Ruh hâli check-in", systemImage: "face.smiling")
                        .font(.subheadline.weight(.semibold))
                    HStack(spacing: 8) {
                        ForEach(1...5, id: \.self) { level in
                            let selected = viewModel.today.checkIn.moodLevel == level
                            Button(WellBeScoreCalculator.moodLabelTr(level)) {
                                viewModel.updateCheckIn(mood: level)
                            }
                            .buttonStyle(.bordered)
                            .tint(selected ? .accentColor : .secondary)
                        }
                    }
                    if let mood = viewModel.today.checkIn.moodLevel, mood <= 2 {
                        Text("Zor bir gün normaldir; kayıt tutmak bile kendin için iyi bir adım.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    TextField("Kısa not (isteğe bağlı)", text: $noteText)
                        .textFieldStyle(.roundedBorder)
                        .onChange(of: noteText) { _, newValue in
                            viewModel.updateCheckIn(note: newValue)
                        }
                }
                .padding()
                .background(.quaternary.opacity(0.35), in: RoundedRectangle(cornerRadius: 12))

                // Today's tasks
                VStack(alignment: .leading, spacing: 8) {
                    Text("Bugünün görevleri")
                        .font(.subheadline.weight(.semibold))
                    ForEach(viewModel.persisted.habits.filter { !$0.isArchived }) { habit in
                        let status = viewModel.today.taskStatuses[habit.id] ?? .notDone
                        HStack {
                            Image(systemName: habit.iconKey)
                                .foregroundStyle(Color.accentColor)
                            VStack(alignment: .leading) {
                                Text(habit.title).font(.subheadline)
                                Text(habit.frequency.labelTr).font(.caption).foregroundStyle(.secondary)
                            }
                            Spacer()
                            Button(status.labelTr) {
                                viewModel.cycleHabitStatus(habit.id)
                            }
                            .buttonStyle(.bordered)
                            .controlSize(.small)
                        }
                        .padding(10)
                        .background(.quaternary.opacity(0.25), in: RoundedRectangle(cornerRadius: 10))
                    }
                }
            }
            .padding()
        }
        .onAppear {
            noteText = viewModel.today.checkIn.note
        }
    }
}

private struct MacMetricTile: View {
    let icon: String
    let title: String
    let value: String
    let subtitle: String

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Label(title, systemImage: icon)
                .font(.caption)
                .foregroundStyle(.secondary)
            Text(value)
                .font(.headline)
            Text(subtitle)
                .font(.caption2)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(.quaternary.opacity(0.35), in: RoundedRectangle(cornerRadius: 10))
    }
}
