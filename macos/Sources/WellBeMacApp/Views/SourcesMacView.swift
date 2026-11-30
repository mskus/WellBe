import SwiftUI
import WellBeCore

struct SourcesMacView: View {
    @ObservedObject var viewModel: WellBeMacViewModel
    @State private var socialDomainsCsv = ""
    @State private var excludedAppsCsv = ""
    @State private var excludedDomainsCsv = ""

    @State private var email = ""
    @State private var password = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Kaynaklar & İzinler")
                    .font(.title2.bold())

                // 1. Native AppKit Usage Observer
                VStack(alignment: .leading, spacing: 10) {
                    Text("macOS Aktif Kullanım Gözlemcisi (AppKit)")
                        .font(.headline)
                    Text("Durum: \(viewModel.observerStatus)")
                        .font(.subheadline)
                    Text("NSWorkspace aktif uygulama geçişi, uyku/ekran uyku/oturum kilit olayları ve boşta kalma süresiyle kısıtlı Screen Time yetkisi gerektirmeden ölçülür.")
                        .font(.caption)
                        .foregroundStyle(.secondary)

                    Toggle("Kullanım takibini duraklat", isOn: Binding(
                        get: { viewModel.persisted.macTrackingSettings.paused },
                        set: { paused in viewModel.updateTrackingSettings { $0.paused = paused } }
                    ))

                    Toggle("Tarayıcı alan adı (domain) takibini aç (isteğe bağlı, varsayılan kapalı)", isOn: Binding(
                        get: { viewModel.persisted.macTrackingSettings.enableBrowserDomainTracking },
                        set: { enabled in viewModel.updateTrackingSettings { $0.enableBrowserDomainTracking = enabled } }
                    ))

                    Text("Açıldığında Safari/Chrome/Arc/Brave için macOS Otomasyon (Apple Events) izni istenir. Yalnızca alan adı (örn. x.com) alınır; tam URL, sorgu parametresi, sayfa başlığı ve gizli/özel pencereler kaydedilmez.")
                        .font(.caption2)
                        .foregroundStyle(.secondary)

                    if !viewModel.today.digitalBalance.macTopApps.isEmpty {
                        Divider()
                        Text("Bugün öne çıkan uygulamalar:").font(.caption.weight(.semibold))
                        ForEach(viewModel.today.digitalBalance.macTopApps.prefix(6)) { app in
                            HStack {
                                Text(app.name).font(.caption)
                                Spacer()
                                Text("\(app.minutes) dk").font(.caption.bold())
                            }
                        }
                    }

                    Divider()
                    TextField("Sosyal medya alan adları (virgülle)", text: $socialDomainsCsv)
                        .textFieldStyle(.roundedBorder)
                    TextField("Hariç tutulan uygulama bundle ID'leri (virgülle)", text: $excludedAppsCsv)
                        .textFieldStyle(.roundedBorder)
                    TextField("Hariç tutulan alan adları (virgülle)", text: $excludedDomainsCsv)
                        .textFieldStyle(.roundedBorder)
                    Button("Filtreleri kaydet") {
                        viewModel.updateTrackingSettings { s in
                            s.socialDomains = splitCsv(socialDomainsCsv)
                            s.excludedBundleIds = splitCsv(excludedAppsCsv)
                            s.excludedDomains = splitCsv(excludedDomainsCsv)
                        }
                    }
                }
                .padding()
                .background(.quaternary.opacity(0.3), in: RoundedRectangle(cornerRadius: 12))

                // 2. Firebase Auth & UID-locked Firestore Sync
                VStack(alignment: .leading, spacing: 10) {
                    Text("Bulut Eşitleme (Firebase • UID Kilitli)")
                        .font(.headline)
                    Text(viewModel.syncStatusMessage)
                        .font(.caption)
                        .foregroundStyle(.secondary)

                    Text("Buluta yazılan alanlar: günlük puan, check-in özeti, toplam Mac aktif ve sosyal dakika.\nBuluta ASLA yazılmayanlar: tam URL, sayfa/pencere başlığı, ham sensör veya dakikalık olay akışı.\nHassas azaltma kayıtları: \(viewModel.persisted.reductionSettings.syncSensitiveToCloud ? "Kullanıcı izniyle açık" : "Kapalı (yalnızca bu cihazda)").")
                        .font(.caption2)
                        .foregroundStyle(.secondary)

                    if viewModel.authSession == nil {
                        TextField("Firebase Project ID", text: $viewModel.firebaseConfig.projectId)
                            .textFieldStyle(.roundedBorder)
                        SecureField("Firebase Web API Key (yerel kullanım, repoda saklanmaz)", text: $viewModel.firebaseConfig.webApiKey)
                            .textFieldStyle(.roundedBorder)
                        TextField("E-posta", text: $email)
                            .textFieldStyle(.roundedBorder)
                        SecureField("Parola", text: $password)
                            .textFieldStyle(.roundedBorder)
                        Button("Giriş yap") {
                            viewModel.signInFirebase(email: email, password: password)
                        }
                    } else {
                        HStack {
                            Button("Şimdi eşitle") { viewModel.syncNow() }
                                .buttonStyle(.borderedProminent)
                            Button("Çıkış yap") { viewModel.signOutFirebase() }
                        }
                    }
                }
                .padding()
                .background(.quaternary.opacity(0.3), in: RoundedRectangle(cornerRadius: 12))
            }
            .padding()
        }
        .onAppear {
            let s = viewModel.persisted.macTrackingSettings
            socialDomainsCsv = s.socialDomains.joined(separator: ", ")
            excludedAppsCsv = s.excludedBundleIds.joined(separator: ", ")
            excludedDomainsCsv = s.excludedDomains.joined(separator: ", ")
        }
    }

    private func splitCsv(_ text: String) -> [String] {
        text.split(separator: ",").map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
    }
}
