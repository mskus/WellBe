# WellBe Web Sitesi (GitHub Pages)

Bu klasör, WellBe Android ve macOS uygulamalarının tanıtım, indirme ve yasal belgelerini barındırır:

- `index.html` — Tanıtım, etkileşimli ekran önizlemesi, indirme bağlantıları, WellBe Pro planları ve SSS
- `privacy.html` — Gizlilik Politikası (Google Health Connect Sınırlı Kullanım, AdMob/UMP, Yerel Paylaşım, Firebase ve KVKK/GDPR)
- `terms.html` — Kullanıcı Sözleşmesi ve Kullanım Koşulları
- `delete-account.html` — Google Play Veri Güvenliği uyumlu Hesap ve Veri Silme rehberi

## Yayınlama Adımları (GitHub Pages)

1. `website/app.js` dosyasındaki `window.WELLBE_CONFIG` alanını kendi GitHub depo adınız, sürümünüz ve iletişim e-postanızla kontrol edin:
   ```js
   window.WELLBE_CONFIG = {
     githubRepo: "mskus/WellBe",
     latestVersion: "v0.6.0",
     playStoreUrl: "https://play.google.com/store/apps/details?id=com.wellbe.app",
     contactEmail: "msafakkus@gmail.com",
   };
   ```
2. Değişiklikleri `main` dalına gönderin.
3. GitHub deponuzda **Settings → Pages → Build and deployment → Source** seçeneğini **GitHub Actions** yapın.
4. `.github/workflows/pages.yml` iş akışı `website/` klasörünü otomatik olarak yayınlar.

## Google Play Console Bağlantıları

Yayınlandıktan sonra aşağıdaki adresleri doğrudan Google Play Console’a girebilirsiniz:

- **Gizlilik Politikası:** `https://<kullanici-adi>.github.io/<depo-adi>/privacy.html`
- **Kullanım Koşulları:** `https://<kullanici-adi>.github.io/<depo-adi>/terms.html`
- **Hesap Silme URL’si:** `https://<kullanici-adi>.github.io/<depo-adi>/delete-account.html`
