# HoneyDay — Devir Notu (önceki sohbetin tam özeti)

Bu dosya, HoneyDay uygulamasının geliştirildiği uzun sohbetin yerine geçer. Yeni bir oturum işe
başlamadan önce bunu ve `HoneyDay/README.md` dosyasını okumalıdır. Kullanıcıyla **Türkçe** konuşulur.

## 1. Proje ve kullanıcı

- **Ne:** Android için tamamen çevrimdışı kişisel finans + hatırlatıcı uygulaması. Kullanıcı (Hüseyin)
  uygulamayı kız arkadaşı için yaptırıyor; kendi telefonunda da test ediyor.
- **Tema:** Winnie the Pooh / Hundred Acre Wood havası; sıcak, pastel, sevimli ama profesyonel.
  **Disney'in telifli/tescilli Pooh çizimleri uygulamaya gömülmez.** Bunun yerine 1926 kitabının kamu malı
  motiflerinden esinlenen özgün vektör çizimler var (HUNNY çömlekli ayıcık, balon, arı, petek, ağaç) ve
  kullanıcı Ayarlar > Görünüm'den galeriden kendi görselini (ör. kendi Pooh resmi) ana sayfa/kilit ekranına koyabilir.
- **Kullanıcı tercihleri:** İşlerin doğrudan yapılmasını istiyor ("sen yap"). Kısa, net Türkçe açıklama bekliyor.
  Hata bildirirken ekran görüntüsü gönderiyor.
- **Cihaz:** Xiaomi 11 Lite 5G NE (adb seri: `5628c1eb`), Windows PC `DESKTOP-7NSES7N`. 1.2.1 bu telefona
  `adb install -r` ile yerel Claude Code oturumu tarafından kuruldu ve çökmeden açıldı.

## 2. Orijinal gereksinimler (özet)

Kotlin, Jetpack Compose, Material 3, MVVM + Repository, Room, DataStore, Navigation Compose, WorkManager,
AlarmManager, Coroutines/Flow, Compose uyumlu grafik kütüphanesi, Hilt. minSdk 29. İnternet gerekmez,
banka entegrasyonu yok. Modüller: ana sayfa (varlık, borç, alacak, net durum, bu ay gelir/gider, yaklaşan
ödemeler/hatırlatmalar, son işlemler, birikim), gelir/gider (kategoriler, filtre, düzenle/sil), borç/alacak
(kısmi ödeme/tahsilat, her ödeme ayrı kayıt, geçmiş, hatırlatıcı), kredi kartı (limit, dönem borcu, asgari,
ekstre/son ödeme günü, ödeme geçmişi, iade, kart ödemesi gider değil), banka hesapları + nakit + transfer,
takvim (aylık/haftalık/günlük) ve hatırlatıcılar (kategoriler, tekrar, bildirim zamanı, açılışta yeniden kurma,
exact alarm, çift bildirim engeli, geçmiş), düzenli ödemeler ("Ödendi" ile işlem oluşur), bütçe ve birikim
hedefleri, aylık raporlar ve grafikler, PIN + parmak izi, şifreli yedek/geri yükleme, JSON dışa aktarma,
para Long kuruş, TL formatı "12.500,50 ₺", Türkçe tarih, unit testler, demo modu varsayılan kapalı.

## 3. Teknik yapı

- Proje: `HoneyDay/` (depo kökündeki Python botundan bağımsız). Paket `com.honeyday.app`.
- Sürümler: AGP 8.7.3, Gradle 8.14.3 (wrapper), Kotlin 2.1.0, KSP 2.1.0-1.0.29, Hilt 2.54, Compose BOM 2025.01.00,
  Room 2.6.1, Vico 2.0.1, SQLCipher 4.6.1, Robolectric 4.14.1. compileSdk/targetSdk 35, minSdk 29.
- `settings.gradle.kts` içinde Google'ın Maven Central aynası ve Hilt eklentisi için `resolutionStrategy` var
  (bulut ortamında Central aralıklı 404 veriyordu). Kaldırma.
- Testler: `./gradlew testDebugUnitTest` — bulut ortamında `-ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2`
  gerekti. Ekran görüntüsü için `-PscreenshotDir=<klasör>` (ScreenRenderTest PNG yazar).
- Önemli dosyalar:
  - `data/db/Entities.kt`, `Daos.kt`, `HoneyDayDatabase.kt` (VERSION=3, MIGRATION_1_2, MIGRATION_2_3), `DefaultCategories.kt`
  - `domain/` saf hesaplayıcılar: `FinanceCalculator`, `CardCalculator` (ekstre, taksit, açılış borcu), `BudgetCalculator`,
    `SavingsCalculator`, `RecurringLogic`, `ReminderLogic`, `CalendarLogic`, `Ledger` (birleşik işlem listesi), `FinanceSnapshot`
  - `data/repository/FinanceRepository.kt` (tüm yazma işlemleri + doğrulama, transaction), `SnapshotRepository.kt` (17 Flow → tek snapshot)
  - `notifications/` AlarmReminderScheduler, Receivers (alarm, "Tamamlandı" aksiyonu, boot/saat değişimi), Workers (6 saatte bir kontrol)
  - `security/` PinHasher, BackupCrypto (AES-GCM), DatabaseKeyManager (SQLCipher anahtarı Keystore'da), LockManager
  - `backup/BackupManager.kt`, `settings/UserPreferences.kt`, `settings/HeaderImageStore.kt`
  - `ui/HoneyDayRoot.kt` (NavHost, alt menü, kilit, ilk açılış), `ui/navigation/Routes.kt` (TabOption), `ui/components/`, `ui/screens/*`
  - Görseller: `res/drawable/art_*.xml`, `ic_launcher_foreground.xml`

## 4. Temel finansal kurallar (çift sayım yok)

- Bakiyeler saklanmaz; başlangıç bakiyesi + hareketlerden hesaplanır (tek SQL: `AccountDao.observeFlows`).
- Net = banka + nakit + kalan alacak − kalan borç − kart borcu. Birikim hedefleri sanaldır, net varlığa eklenmez.
- Kart harcaması gider; **kart ödemesi gider değil** (hesaptan karta borç kapatma). Borç alma/verme ve ödemeleri gelir/gider değil.
- Transfer toplam varlığı değiştirmez. Düzenli ödeme planı para düşürmez; "Ödendi" bir gider işlemi oluşturur ve vadeyi ilerletir.
- **Taksit (1.2.0):** `card_transactions.installments` (1 = tek çekim, `amount` = toplam). Toplam tutar limitten hemen düşer.
  Taksitler alışverişten sonraki ilk ekstre kesim tarihinden itibaren her ekstreye birer tane yansır (kuruş artığı ilk taksitte).
  Dönem borcu/asgari yalnızca yansımış taksitlerle; gider/bütçe/rapor her taksiti ekstre ayında sayar
  (`CardCalculator.expandForAccounting`, `FinanceSnapshot.cardPostings`).
- **Açılış borcu (1.2.1):** Kart eklenirken girilen `openingDebt`, kartın `createdAt` tarihinden sonraki ilk ekstreye yansır.
  İsteğe bağlı `openingStatementDebt` = kart eklenirken kesilmiş ama ödenmemiş son ekstre kısmı; o ekstrenin vadesi kullanılır.

## 5. Sürüm geçmişi (kullanıcı geri bildirimiyle)

| Sürüm | Değişiklik |
|---|---|
| 1.0.0 | İlk tam uygulama (tüm modüller, 74 test) |
| 1.1.0 | İşlem listesine hesap açılış bakiyeleri, yeni borç/alacak ve birikim hareketleri eklendi (kullanıcı "2 hesap ekledim, bir bakiye göründü" dedi). Kart ödemesinde serbest tutar (çipler yalnızca tutarı doldurur). Alt menü: Ana Sayfa + 3 seçilebilir sekme + Menü (varsayılan İşlemler/Hesaplar/Kartlar), Ayarlar > Görünüm'den değiştirilir. Pooh teması: HUNNY ayıcık, akan bal, günlük mesajlar, galeriden görsel seçme. Sabit imza anahtarı repoya eklendi. |
| 1.2.0 | Taksitli kart harcaması (2–36 taksit, toplam tutar). Ekstre günü bildirimi, gecikme bildirimi, dönem borcu ödenene kadar ana ekranda kapatılamayan uyarı kartı (her kart ayrı). DB v2. |
| 1.2.1 | Yeni eklenen kartlarda yanlış "son ödeme tarihi geçti" uyarısı düzeltildi (açılış borcu geçmiş ekstreye yazılıyordu). `openingStatementDebt` alanı (DB v3). Uyarı kartı opak (iç içe kutu görüntüsü giderildi), "Asgari ödendi ✓". Kart ödeme diyaloğu kısaltıldı (tutar, kısayol çipleri, hesap, tek satır tarih). 93 test. |

## 6. Verilen önemli kararlar

1. Bakiye hesaplanır, saklanmaz. 2. Kart ödemesi gider değil. 3. Borç/alacak gelir/gider değil.
4. Birikim sanal. 5. Bütçe kategori başına sabit aylık limit, %80'de uyarı. 6. Düzenli ödemede "son ödeme tarihi" = plan bitiş tarihi.
7. Hareketi olan hesap/kart silinmez, arşivlenir. 8. Taksit gideri ekstre aylarına dağıtılır (kullanıcıya "toplamı alışveriş ayına yazalım mı" diye soruldu, cevap gelmedi).
9. Veritabanı SQLCipher ile şifreli, uygulamada INTERNET izni yok, allowBackup=false.
10. Bildirimler (düzenli ödeme, kart, borç, özel gün, bütçe) WorkManager ile günde birkaç kez kontrol edilir → saat değişken. Hatırlatıcılar AlarmManager ile tam saatinde.

## 7. Açık konular / önerilip yapılmayanlar

- **Düzenli ödemeler için kalıcı ana ekran uyarısı + vadesi geçince ek hatırlatma** (kart ekstresindeki gibi) önerildi; kullanıcı henüz "yap" demedi. Şu an düzenli ödeme bildirimi vade başına bir kez gelir; gecikmiş olan ana ekrandaki "Yaklaşan ödemeler" listesinde kırmızı görünür.
- Birden fazla kartın aynı anda uyarı gösterdiğini doğrulayan test/ekran görüntüsü önerildi (kod destekliyor).
- **Emülatörde uçtan uca test** istendi ama yapılmadı (bulut ortamında KVM yoktu). PC'de Android Studio emülatörüyle yapılabilir.
- Gerçek cihazda kapsamlı manuel test henüz yapılmadı: bildirim/alarm zamanlaması, parmak izi, SQLCipher, dosya seçici, yedek/geri yükleme.
- Kullanıcının kendi verisi: "bonus kart" (33.000 ₺) ve "qnb" (20.000 ₺) kartları açılış borcuyla eklenmişti; 1.2.1 ile yanlış gecikme uyarısı kalkmalı. 20 Kasım ekstresi gerçekten ödenmediyse kart düzenlenip `openingStatementDebt` girilmeli.

## 8. Çalışma yöntemi (bu projede uyulan kurallar)

- Her değişiklikten sonra: `./gradlew testDebugUnitTest` (hepsi geçmeli), gerekirse ScreenRenderTest ile ekran görüntüsü alıp gözle kontrol.
- Robolectric: native graphics modunda diyalog pencereleri "idle" olmuyor → diyalogları ayrı (native olmayan) testte doğrula; ekran görüntüsü için içerik bileşenini (ör. `CardPaymentContent`) normal yüzeyde çiz.
  `runBlocking` içeren test adlarında Türkçe karakter kullanma (lambda sınıf adı dosya sistemi hatası).
- Sürüm çıkarma: `app/build.gradle.kts` içinde `versionCode`/`versionName` artır → `./gradlew assembleRelease` →
  `dist/` içindeki eski APK'yı sil, `app/build/outputs/apk/release/app-release.apk` dosyasını `dist/HoneyDay-<sürüm>.apk` olarak kopyala →
  README'de APK adını ve test sayısını güncelle → commit + push.
- **İmza anahtarı:** `HoneyDay/keystore/debug.keystore` (parola `android`). Asla değiştirme; değişirse güncelleme telefona kurulamaz.
  Sertifika SHA-256: `ffbbdd69d48d5a8fe154b8001b10411a219fb6be71d168b4f5bd496ce66e8954`.
- DB şeması değişirse: VERSION artır, yeni `Migration` ekle (yıkıcı geçiş yok), `MigrationTest`'e test ekle, `app/schemas/*.json` commit et.
- Telefona kurulum: `adb install -r HoneyDay/dist/HoneyDay-<sürüm>.apk` (veriler korunur).
- Git dalı: `ccr-e10e5e87-q79n9t` (ozcan-h/altin-botu). Commit mesajları İngilizce, kullanıcıyla konuşma Türkçe.
