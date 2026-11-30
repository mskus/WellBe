import SwiftUI
import WellBeCore

struct TrendsMacView: View {
    @ObservedObject var viewModel: WellBeMacViewModel
    @State private var rangeDays = 7

    private var summaries: [DailySummary] {
        (0..<rangeDays)
            .map { WellBeDate.string(daysAgo: $0) }
            .compactMap { viewModel.persisted.summaries[$0] }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    Text("Trendler")
                        .font(.title2.bold())
                    Spacer()
                    Picker("Aralık", selection: $rangeDays) {
                        Text("7 Gün").tag(7)
                        Text("30 Gün").tag(30)
                    }
                    .pickerStyle(.segmented)
                    .frame(width: 180)
                }

                Text("Metrikler birlikte incelenebilir; birlikte görünüm neden-sonuç ilişkisi kurmaz.")
                    .font(.caption)
                    .foregroundStyle(.secondary)

                if summaries.isEmpty {
                    Text("Seçilen aralıkta henüz kayıtlı gün yok.")
                        .foregroundStyle(.secondary)
                        .padding()
                } else {
                    ForEach(summaries) { day in
                        let bd = WellBeScoreCalculator.calculate(
                            summary: day,
                            habits: viewModel.persisted.habits,
                            weights: viewModel.persisted.scoreWeights,
                            goals: viewModel.persisted.routineGoals
                        )
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text(day.date).font(.subheadline.weight(.medium))
                                Spacer()
                                Text(bd.totalScore.map { "Puan: \($0) / 100" } ?? "Puan: Eksik")
                                    .font(.subheadline.bold())
                            }
                            if let score = bd.totalScore {
                                ProgressView(value: Double(score), total: 100.0)
                            }
                            let macTxt = day.digitalBalance.macActiveMinutes.map { "\($0) dk" } ?? "—"
                            let moodTxt = day.checkIn.moodLevel.map(WellBeScoreCalculator.moodLabelTr) ?? "—"
                            let sleepTxt = day.health.sleepMinutes.map { "\($0 / 60)s \($0 % 60)dk" } ?? "—"
                            Text("Mac: \(macTxt) • Uyku: \(sleepTxt) • Ruh: \(moodTxt)")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        .padding(12)
                        .background(.quaternary.opacity(0.3), in: RoundedRectangle(cornerRadius: 10))
                    }
                }

                // Customizable score weights
                VStack(alignment: .leading, spacing: 8) {
                    Text("Puan ağırlıkları")
                        .font(.headline)
                    WeightControlRow(label: "Ruh hâli", value: Binding(
                        get: { Double(viewModel.persisted.scoreWeights.mood) },
                        set: { v in
                            var w = viewModel.persisted.scoreWeights
                            w.mood = Int(v.rounded())
                            viewModel.updateScoreWeights(w)
                        }
                    ))
                    WeightControlRow(label: "Uyku", value: Binding(
                        get: { Double(viewModel.persisted.scoreWeights.sleep) },
                        set: { v in
                            var w = viewModel.persisted.scoreWeights
                            w.sleep = Int(v.rounded())
                            viewModel.updateScoreWeights(w)
                        }
                    ))
                    WeightControlRow(label: "Hareket", value: Binding(
                        get: { Double(viewModel.persisted.scoreWeights.movement) },
                        set: { v in
                            var w = viewModel.persisted.scoreWeights
                            w.movement = Int(v.rounded())
                            viewModel.updateScoreWeights(w)
                        }
                    ))
                    WeightControlRow(label: "Görevler", value: Binding(
                        get: { Double(viewModel.persisted.scoreWeights.tasks) },
                        set: { v in
                            var w = viewModel.persisted.scoreWeights
                            w.tasks = Int(v.rounded())
                            viewModel.updateScoreWeights(w)
                        }
                    ))
                    WeightControlRow(label: "Dijital denge", value: Binding(
                        get: { Double(viewModel.persisted.scoreWeights.digitalBalance) },
                        set: { v in
                            var w = viewModel.persisted.scoreWeights
                            w.digitalBalance = Int(v.rounded())
                            viewModel.updateScoreWeights(w)
                        }
                    ))
                }
                .padding()
                .background(.quaternary.opacity(0.3), in: RoundedRectangle(cornerRadius: 12))
            }
            .padding()
        }
    }
}

private struct WeightControlRow: View {
    let label: String
    @Binding var value: Double

    var body: some View {
        HStack {
            Text(label).frame(width: 110, alignment: .leading).font(.caption)
            Slider(value: $value, in: 0...50, step: 5)
            Text("%\(Int(value))").frame(width: 40, alignment: .trailing).font(.caption.bold())
        }
    }
}
