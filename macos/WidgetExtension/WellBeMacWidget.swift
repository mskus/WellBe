import SwiftUI
import WidgetKit
import WellBeCore

struct WellBeTimelineEntry: TimelineEntry {
    let date: Date
    let snapshot: WidgetSnapshot?
}

struct WellBeWidgetProvider: TimelineProvider {
    func placeholder(in context: Context) -> WellBeTimelineEntry {
        WellBeTimelineEntry(date: Date(), snapshot: nil)
    }

    func getSnapshot(in context: Context, completion: @escaping (WellBeTimelineEntry) -> Void) {
        completion(WellBeTimelineEntry(date: Date(), snapshot: loadSnapshot()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<WellBeTimelineEntry>) -> Void) {
        let entry = WellBeTimelineEntry(date: Date(), snapshot: loadSnapshot())
        // Battery-friendly 30-minute refresh cadence for desktop & Notification Center
        let nextUpdate = Calendar.current.date(byAdding: .minute, value: 30, to: Date()) ?? Date().addingTimeInterval(1800)
        completion(Timeline(entries: [entry], policy: .after(nextUpdate)))
    }

    private func loadSnapshot() -> WidgetSnapshot? {
        let defaults = UserDefaults(suiteName: LocalWellBeStore.appGroupId) ?? UserDefaults.standard
        guard let data = defaults.data(forKey: LocalWellBeStore.widgetSnapshotKey) else { return nil }
        return try? JSONDecoder().decode(WidgetSnapshot.self, from: data)
    }
}

struct WellBeMacWidgetView: View {
    let entry: WellBeTimelineEntry

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Label("WellBe", systemImage: "leaf.circle")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.secondary)
                Spacer()
                Text(entry.snapshot?.score.map { "\($0)/100" } ?? "—")
                    .font(.title3.bold())
            }

            if let snap = entry.snapshot {
                HStack(spacing: 12) {
                    Label("\(snap.macActiveMinutes ?? 0) dk", systemImage: "desktopcomputer")
                    Label(snap.sleepMinutes.map { "\($0 / 60)s \($0 % 60)dk" } ?? "—", systemImage: "moon.stars")
                }
                .font(.caption)

                if let mood = snap.moodLabel {
                    Label("Ruh hâli: \(mood)", systemImage: "face.smiling")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }

                if snap.missingDomainsCount > 0 {
                    Text("\(snap.missingDomainsCount) kaynak eksik")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }

                // Sensitive reduction records are hidden by default unless user explicitly opts in
                if snap.showSensitive {
                    Text("Azaltma: \(snap.smokingCount ?? 0) / \(snap.smokingTarget)")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }
            } else {
                Text("Özet bekleniyor")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .padding()
        .containerBackground(.fill.tertiary, for: .widget)
    }
}

@main
struct WellBeMacWidget: Widget {
    let kind: String = "WellBeMacWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: WellBeWidgetProvider()) { entry in
            WellBeMacWidgetView(entry: entry)
        }
        .configurationDisplayName("WellBe Günlük Özet")
        .description("Günlük yaşam kalitesi puanı ve aktif süre özeti (hassas kayıtlar varsayılan gizlidir).")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
