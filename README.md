# WellBe

Kişisel kullanım için geliştirilen, Android ve macOS arasında eşitlenen sade ve minimalist yaşam kalitesi & alışkanlık takip uygulaması.

## Platform Doğrulama Bulguları ve Mimari Kararlar

### 1. macOS Ekran Süresi API Doğrulaması (Apple Resmî Belgeleri)
- **`FamilyControls`, `DeviceActivity`, `DeviceActivityData`, `FamilyActivityData`**: Apple’ın güncel belgelerine göre bu çerçeveler **`iOS 15.0+`, `iPadOS 15.0+`, `Mac Catalyst 15.0+`** (ve `DeviceActivityData` için `16.0+`) destekler; yerel macOS AppKit/SwiftUI hedeflerinde doğrudan mevcut değildir.
- Ayrıca `FamilyControls` dağıtım için Apple onaylı `com.apple.developer.family-controls` entitlement’ı gerektirir ve `DeviceActivityReport` / `FamilyActivityPicker` mahremiyet sanal alanı (sandbox) nedeniyle ham uygulama/alan adı verilerinin üçüncü parti bulut servislerine (ör. Firestore) aktarılmasına izin vermez.
- **Karar**: macOS uygulaması yerel **SwiftUI + `MenuBarExtra` + `WidgetKit`** olarak kuruldu. Toplam aktif bilgisayar süresi ve uygulama bazlı kullanım, kısıtlı entitlement gerektirmeyen yerel **AppKit gözlemcisi** (`NSWorkspace` aktif uygulama değişimi, sistem/ekran uyku ve oturum olayları + `CGEventSource` boşta kalma süresi) ile ölçülür.
- Tarayıcı alan adı (domain) takibi **varsayılan olarak kapalıdır**; kullanıcı isterse Otomasyon (Apple Events) izni vererek yalnızca alan adını (tam URL, sorgu parametresi veya sayfa başlığı olmadan) açabilir. Gizli/özel tarama pencereleri kaydedilmez.

### 2. Android Sağlık ve Kullanım Verileri
- **Redmi Watch 5 veri yolu**: `Mi Fitness → Health Connect → WellBe`. Eski Google Fit API’si kullanılmaz.
- **Health Connect SDK**: `androidx.health.connect:connect-client:1.1.0` (kararlı). Adım, uyku oturumu/aşamaları, egzersiz, kalp atışı, mesafe, kalori, kandaki oksijen ve dinlenik nabız izin ve kayıt türleri ayrı ayrı denetlenir.
- **Çift sayım önleme**: Kayıt kaynağı (`dataOrigin.packageName`) gösterilir; Mi Fitness (`com.xiaomi.wearable`) önceliklendirilir, diğer kaynaklar etiketlenir. İzin verilmezse veya saat ilgili veriyi yazmıyorsa veri `Eksik` veya `Manuel` olarak işaretlenir.
- **Arka plan okuma**: `READ_HEALTH_DATA_IN_BACKGROUND` yalnızca cihazda `FEATURE_READ_HEALTH_DATA_IN_BACKGROUND` özelliği destekleniyorsa istenir.
- **Telefon kullanım süresi**: `UsageStatsManager` + `PACKAGE_USAGE_STATS` (Kullanım Erişimi izni) ile okunur.

### 3. Eşitleme ve Gizlilik
- **Offline-first**: İnternet yokken tüm kayıtlar cihazdaki yerel depoda (`LocalWellBeStore`) saklanır.
- **Firebase Auth + UID kilitli Firestore**: `firebase/firestore.rules` yalnızca kimliği doğrulanmış kullanıcının kendi `users/{uid}/**` alt ağacına erişmesine izin verir.
- **Buluta yazılmayanlar**: Tam URL, sayfa başlığı, pencere başlığı, ham sensör örnekleri ve dakikalık olay akışı asla buluta gönderilmez.
- **Hassas azaltma kayıtları** (sigara, mastürbasyon): Varsayılan olarak widget’larda gösterilmez ve bulut eşitlemesi kullanıcı kontrolündedir.

## Depo Yapısı

```text
WellBe/
├── AGENTS.md                        # Proje kuralları
├── README.md                        # Mimari, doğrulama bulguları ve kurulum
├── shared/schema/sync-contract.json # Android ↔ macOS ortak Firestore sözleşmesi
├── firebase/firestore.rules         # UID kilitli Firestore güvenlik kuralları
├── android/                         # Kotlin + Jetpack Compose + Health Connect + UsageStatsManager + Glance
└── macos/                           # SwiftUI + MenuBarExtra + AppKit Gözlemci + WidgetKit
```

## Gerçek Cihaz Kurulumu ve Doğrulama Notları

### Android
1. Android Studio’da `android/` klasörünü açın (veya `cd android && ./gradlew :app:assembleDebug`).
2. Firebase eşitlemesini etkinleştirmek için Firebase Console’dan kendi `google-services.json` dosyanızı `android/app/google-services.json` konumuna koyun (repo dışıdır, `.gitignore` ile korunur). Dosya olmadan uygulama yerel (offline-first) modda sorunsuz çalışır.
3. Gerçek telefonda **Kaynaklar** sekmesinden **Health Connect** ve **Kullanım Erişimi** izinlerini verin; Redmi Watch 5 verilerinin Mi Fitness üzerinden Health Connect’e aktarıldığını kontrol edin.

### macOS
1. Xcode 15+ (macOS 14+) üzerinde `macos/WellBeMac.xcodeproj` projesini açın. Proje üç hedef içerir: `WellBeCore`, `WellBeMacApp` (uygulama + `MenuBarExtra`) ve gömülü `WellBeMacWidgetExtension` (WidgetKit uzantısı). Her iki hedefin entitlements dosyasında ortak App Group (`group.com.wellbe.shared`) tanımlıdır.
2. Firebase eşitlemesini etkinleştirmek için **Kaynaklar → Bulut Eşitleme** bölümünden kendi Firebase proje kimliği / Web API anahtarı ve e-posta hesabınızla oturum açın (gizli anahtarlar repoda saklanmaz).
3. `NSWorkspace` + boşta kalma gözlemcisi ek izin gerektirmeden çalışır. Tarayıcı alan adı takibini isterseniz **Kaynaklar** ekranından manuel olarak açabilirsiniz.
