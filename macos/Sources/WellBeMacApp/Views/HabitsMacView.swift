import SwiftUI
import WellBeCore

struct HabitsMacView: View {
    @ObservedObject var viewModel: WellBeMacViewModel
    @State private var newTitle = ""
    @State private var newFreq: HabitFrequency = .daily
    @State private var newReminder = ""
    @State private var smokeTrigger = ""
    @State private var mastTrigger = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Hedefler & Alışkanlıklar")
                    .font(.title2.bold())

                // Add habit
                VStack(alignment: .leading, spacing: 8) {
                    Text("Yeni görev veya alışkanlık").font(.headline)
                    HStack {
                        TextField("Başlık", text: $newTitle)
                            .textFieldStyle(.roundedBorder)
                        Picker("", selection: $newFreq) {
                            ForEach(HabitFrequency.allCases, id: \.self) { f in
                                Text(f.labelTr).tag(f)
                            }
                        }
                        .frame(width: 120)
                        TextField("Saat (ör. 22:30)", text: $newReminder)
                            .textFieldStyle(.roundedBorder)
                            .frame(width: 110)
                        Button("Ekle") {
                            viewModel.addHabit(title: newTitle, frequency: newFreq, reminder: newReminder)
                            newTitle = ""
                            newReminder = ""
                        }
                        .disabled(newTitle.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                }
                .padding()
                .background(.quaternary.opacity(0.3), in: RoundedRectangle(cornerRadius: 12))

                // Habits list
                ForEach(viewModel.persisted.habits.filter { !$0.isArchived }) { habit in
                    let status = viewModel.today.taskStatuses[habit.id] ?? .notDone
                    HStack {
                        Image(systemName: habit.iconKey).foregroundStyle(Color.accentColor)
                        VStack(alignment: .leading) {
                            Text(habit.title).font(.subheadline.weight(.medium))
                            Text([habit.frequency.labelTr, habit.reminderTime].compactMap { $0 }.joined(separator: " • "))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        Button(status.labelTr) {
                            viewModel.cycleHabitStatus(habit.id)
                        }
                        .buttonStyle(.bordered)
                    }
                    .padding(10)
                    .background(.quaternary.opacity(0.25), in: RoundedRectangle(cornerRadius: 10))
                }

                Divider()

                // Non-judgmental reduction goals
                Text("Azaltma hedefleri (özel alan)")
                    .font(.headline)
                Text("Yargılamayan takip: İstek veya hedef dışı olay yaşam kalitesi puanından düşülmez ve seri sıfırlama cezası yoktur.")
                    .font(.caption)
                    .foregroundStyle(.secondary)

                // Smoking
                let settings = viewModel.persisted.reductionSettings
                let red = viewModel.today.reduction
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("Sigara azaltma").font(.subheadline.weight(.semibold))
                        Spacer()
                        Text("\(red.smokingCount ?? 0) / hedef \(settings.smokingTargetDaily)")
                            .font(.subheadline.bold())
                    }
                    let avoided = max(0, settings.smokingBaselineDaily - (red.smokingCount ?? 0))
                    let savedTry = Int((Double(avoided) * (settings.cigarettePackPriceTry / Double(max(settings.cigarettesPerPack, 1)))).rounded())
                    Text("Bugün yaklaşık tasarruf: \(savedTry) TL (baz: \(settings.smokingBaselineDaily) adet/gün)")
                        .font(.caption)
                        .foregroundStyle(Color.accentColor)

                    HStack {
                        Button("-1") { viewModel.logSmoking(delta: -1) }
                        Button("+1 kayıt") { viewModel.logSmoking(delta: 1) }
                            .buttonStyle(.borderedProminent)
                        Spacer()
                        Text("İstek:").font(.caption)
                        ForEach(1...5, id: \.self) { lvl in
                            Button("\(lvl)") { viewModel.logSmoking(delta: 0, craving: lvl) }
                                .buttonStyle(.bordered)
                                .tint(red.smokingCravingLevel == lvl ? .accentColor : .secondary)
                        }
                    }

                    TextField("Tetikleyici notu (ör. kahve, stres)", text: $smokeTrigger)
                        .textFieldStyle(.roundedBorder)
                        .onChange(of: smokeTrigger) { _, v in viewModel.logSmoking(delta: 0, trigger: v) }
                }
                .padding()
                .background(.quaternary.opacity(0.3), in: RoundedRectangle(cornerRadius: 12))

                // Masturbation
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("Mastürbasyon azaltma").font(.subheadline.weight(.semibold))
                        Spacer()
                        Text("Bugün: \(red.masturbationCount ?? 0) • Haftalık hedef: ≤\(settings.masturbationWeeklyTarget)")
                            .font(.caption.bold())
                    }
                    HStack {
                        Button("-1") { viewModel.logMasturbation(delta: -1) }
                        Button("+1 kayıt") { viewModel.logMasturbation(delta: 1) }
                            .buttonStyle(.borderedProminent)
                        Spacer()
                        Text("İstek:").font(.caption)
                        ForEach(1...5, id: \.self) { lvl in
                            Button("\(lvl)") { viewModel.logMasturbation(delta: 0, craving: lvl) }
                                .buttonStyle(.bordered)
                                .tint(red.masturbationCravingLevel == lvl ? .accentColor : .secondary)
                        }
                    }
                    TextField("Tetikleyici notu (ör. geç saat)", text: $mastTrigger)
                        .textFieldStyle(.roundedBorder)
                        .onChange(of: mastTrigger) { _, v in viewModel.logMasturbation(delta: 0, trigger: v) }
                }
                .padding()
                .background(.quaternary.opacity(0.3), in: RoundedRectangle(cornerRadius: 12))

                // Privacy toggles
                VStack(alignment: .leading, spacing: 8) {
                    Toggle("Widget'ta azaltma özetini göster (varsayılan kapalı)", isOn: Binding(
                        get: { viewModel.persisted.reductionSettings.showSensitiveInWidget },
                        set: { val in viewModel.updateReductionSettings { $0.showSensitiveInWidget = val } }
                    ))
                    Toggle("Azaltma özetini Firestore'a eşitle (varsayılan kapalı)", isOn: Binding(
                        get: { viewModel.persisted.reductionSettings.syncSensitiveToCloud },
                        set: { val in viewModel.updateReductionSettings { $0.syncSensitiveToCloud = val } }
                    ))
                }
                .font(.caption)
                .padding()
                .background(.quaternary.opacity(0.25), in: RoundedRectangle(cornerRadius: 12))
            }
            .padding()
        }
        .onAppear {
            smokeTrigger = viewModel.today.reduction.smokingTrigger
            mastTrigger = viewModel.today.reduction.masturbationTrigger
        }
    }
}
