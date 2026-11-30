# 🍯 HoneyDay

Pooh / Hundred Acre Wood atmosferinde, **tamamen çevrimdışı** çalışan kişisel finans ve hatırlatıcı uygulaması (Android 10+).

Gelir/gider, banka hesapları ve nakit, kredi kartları, borç/alacak, düzenli ödemeler, bütçe, birikim hedefleri, takvim/hatırlatıcılar, aylık raporlar, PIN/parmak izi kilidi ve şifreli yedekleme tek uygulamada.

> **Pooh görselleri hakkında:** Disney'in Winnie the Pooh çizimleri telifli ve tescilli olduğu için uygulamaya gömülmedi.
> Bunun yerine 1926 tarihli orijinal kitabın kamu malı motiflerinden ("HUNNY" bal çömleği, mavi balon, arılar, Yüz Dönümlük Orman)
> esinlenen **özgün** çizimler kullanıldı (`app/src/main/res/drawable/art_*.xml`). Ayrıca **Ayarlar > Görünüm > Galeriden görsel seç**
> ile kullanıcı kendi sevdiği görseli (ör. kendi Pooh resmi) ana sayfaya ve kilit ekranına koyabilir; görsel yalnızca cihazda saklanır.

| Ana sayfa | Raporlar | Kart detayı | Takvim |
|---|---|---|---|
| ![](docs/screenshots/01_ana_sayfa.png) | ![](docs/screenshots/05_raporlar.png) | ![](docs/screenshots/07_kart_detay.png) | ![](docs/screenshots/04_takvim.png) |

Ekran görüntüleri, demo verisiyle `ScreenRenderTest` (Robolectric) tarafından üretilmiştir; tüm görüntüler `docs/screenshots/` klasöründedir.

---

## 1. Kurulum

### Hazır APK
`dist/HoneyDay-1.2.1.apk` — R8 ile küçültülmüş release derlemesi (arm64-v8a, armeabi-v7a, x86_64).
Telefona kopyalayıp "bilinmeyen kaynaklardan yükleme" iznini vererek kurabilirsiniz. Önceki sürüm kuruluysa üzerine güncelleme olarak kurulur, veriler korunur.

> APK, projedeki sabit `keystore/debug.keystore` anahtarıyla imzalanır; böylece her yeni sürüm öncekinin üzerine kurulabilir.
> Uygulamayı başkalarıyla dağıtacaksanız kendi gizli anahtarınızı oluşturun. İmza anahtarı değişirse uygulama güncelleme
> olarak kurulamaz; önce yedek alıp kaldırmanız gerekir.

### Kaynaktan derleme
Gereksinimler: Android Studio (Ladybug veya üzeri) ya da JDK 17+ ve Android SDK 35.

```bash
cd HoneyDay
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest    # tüm birim + entegrasyon + ekran testleri
```

Android Studio'da **File > Open > HoneyDay** klasörünü açmanız yeterlidir.

Kendi imza anahtarınız için `app/build.gradle.kts` içindeki `signingConfigs` bloğunu kendi anahtarınızla değiştirin.

### İlk açılış
1. Karşılama ekranında adınızı girin ve yedekleme uyarısını onaylayın (Android 13+ bildirim izni istenir).
2. **Menü > Hesaplar**'dan banka hesaplarınızı ve nakit cüzdanınızı başlangıç bakiyeleriyle ekleyin.
3. Kredi kartlarını mevcut borç, limit, ekstre ve son ödeme günleriyle ekleyin.
4. **Ayarlar > Bildirimler ve alarmlar** bölümünden tam zamanlı alarm iznini ve pil optimizasyonu muafiyetini kontrol edin.
5. **Ayarlar > Güvenlik**'ten PIN (ve isterseniz parmak izi) kilidi kurun.
6. Denemek için **Ayarlar > Demo verilerini yükle** (yalnızca boş uygulamada; demo modu varsayılan olarak kapalıdır).

---

### Alt menü
Varsayılan sekmeler: **Ana Sayfa · İşlemler · Hesaplar · Kartlar · Menü**. Ana Sayfa ve Menü sabittir; aradaki 3 sekme
**Ayarlar > Görünüm > Alt menü sekmeleri** bölümünden İşlemler, Hesaplar, Kartlar, Takvim, Raporlar, Borçlar, Alacaklar,
Bütçe, Birikim, Düzenli ödemeler veya Hatırlatıcılar ile değiştirilebilir. Tüm modüllere Menü'den de ulaşılır.

### İşlem geçmişi
Listede gelir, gider, transfer, kart harcama/iade/ödemeleri, **hesap açılış bakiyeleri**, yeni borç/alacak kayıtları,
borç ödemeleri, tahsilatlar ve birikim hareketleri birlikte görünür; ay, tür, kategori ve metne göre filtrelenebilir.
Açılış bakiyeleri, transferler, kart/borç ödemeleri ve birikimler gelir/gider toplamına katılmaz.

### Kredi kartı ödemesi
Ödeme ekranında **istenen herhangi bir tutar** yazılabilir. "Dönem borcu", "Asgari" ve "Tüm borç" çipleri yalnızca tutar
alanını dolduran kısayollardır. Borçtan fazla ödenirse fark karta alacak bakiyesi olarak kalır.

### Taksitli kart harcaması
Harcama eklerken **Tek çekim** veya **Taksitli** seçilir; taksitlide taksit sayısı (2–36) ve **toplam ödenecek tutar** girilir.
- Toplam tutar alışveriş anında kullanılabilir limitten düşer.
- Taksitler alışverişten sonraki ilk ekstre kesim tarihinden başlayarak her ekstreye bir taksit olarak eklenir
  (kuruş artığı ilk taksite). Dönem borcu ve asgari ödeme yalnızca ekstreye gelmiş taksitlerle hesaplanır.
- Gider ve bütçe hesaplarında her taksit ekstreye geldiği ayın gideridir; toplam tutar ikinci kez sayılmaz.
- Kart detayında "Gelecek ekstrelere kalan taksitler" ve her alışverişin kaç taksitinin ekstreye geldiği görünür.

### Kart eklerken mevcut borç
"Karttaki mevcut borç" kartın eklendiği tarihten sonraki ilk ekstreye yansır; böylece yeni eklenen kart için geçmiş bir
ekstre "gecikti" olarak görünmez. Son ekstre kesilmiş ama henüz ödenmemişse, "kesilmiş, ödenmemiş ekstreye ait kısmı"
alanına o dönem borcu yazılır; son ödeme tarihi ve asgari ödeme o ekstreye göre hesaplanır.

### Kart ekstresi uyarıları
- Ekstre kesim gününde bildirim: dönem borcu, asgari ödeme ve son ödeme tarihi.
- Dönem borcu ödenene kadar ana sayfada kapatılamayan uyarı kartı (son 2 gün ve gecikmede kırmızı).
- Son ödeme tarihinden 3 gün önce, son gün ve gecikince bildirim.

## 2. Mimari

```
com.honeyday.app
├── core/            Money (kuruş ⇄ "12.500,50 ₺"), DateUtils (Türkçe), Recurrence (tekrar kuralları)
├── data/
│   ├── db/          Room: 16 entity, DAO'lar, TypeConverter, migration altyapısı, varsayılan kategoriler
│   ├── repository/  SnapshotRepository (tek reaktif kaynak), FinanceRepository (doğrulamalı yazma işlemleri)
│   └── DemoDataSeeder
├── domain/          Saf Kotlin hesaplayıcılar: Finance/Card/Budget/Savings/Recurring/Reminder/Calendar/Ledger
├── notifications/   AlarmManager zamanlayıcı, BroadcastReceiver'lar, WorkManager worker'ları
├── security/        PIN hash (PBKDF2), SQLCipher anahtarı (Keystore), yedek şifreleme (AES-GCM), kilit yöneticisi
├── backup/          JSON yedek modeli, şifreli/şifresiz dışa aktarma, geri yükleme
├── settings/        DataStore tercihleri
├── di/              Hilt modülleri
└── ui/              Compose + Material 3: tema, bileşenler, navigasyon, ekranlar ve ViewModel'ler
```

| Katman | Teknoloji |
|---|---|
| Dil / UI | Kotlin 2.1, Jetpack Compose, Material 3 |
| Mimari | MVVM + Repository; tek yönlü veri akışı (Flow → StateFlow → Compose) |
| Veritabanı | Room 2.6 + **SQLCipher** (AES-256 şifreli veritabanı) |
| DI | Hilt (KSP) |
| Ayarlar | DataStore Preferences |
| Navigasyon | Navigation Compose |
| Arka plan | WorkManager (periyodik kontrol, yeniden zamanlama) + AlarmManager (hatırlatıcılar) |
| Grafik | Vico 2 (sütun grafikleri) + Compose Canvas (donut grafik) |
| Serileştirme | kotlinx.serialization (yedek JSON) |
| Test | JUnit4, Robolectric, Compose UI test |

**Veri akışı:** `SnapshotRepository`, 17 Room `Flow`'unu tek bir `FinanceSnapshot` içinde birleştirir. Herhangi bir tabloya
yazıldığında anlık görüntü yeniden üretilir; böylece bir işlem kaydedildiği anda ana sayfa, raporlar, takvim ve listeler
otomatik güncellenir. Tüm hesaplamalar `domain/` altındaki saf Kotlin nesnelerinde yapılır ve birim testleriyle doğrulanır.

---

## 3. Veritabanı

16 tablo: `accounts, transactions, debts, debt_payments, receivables, receivable_collections, credit_cards,
card_transactions, card_payments, budgets, savings_goals, savings_transactions, reminders, recurring_payments,
categories, special_dates`

- **Para:** tüm tutarlar **kuruş cinsinden `Long`** (12.500,50 ₺ = `1250050`). Double/Float kullanılmaz.
  Tutarlar her zaman pozitiftir; yönü kayıt türü belirler (gelir/gider, harcama/iade). Tek istisna birikim hareketleridir (+ ekleme, − çekme).
- **Tarihler:** `LocalDate` → epoch günü (`Long`). Hatırlatıcılar tarih + gün içi dakika olarak saklanır; böylece saat dilimi değişse de yerel saatte tetiklenir.
- **İlişkiler (foreign key):**
  - Hesaplara bağlı tüm hareketler `RESTRICT`: hareketi olan hesap silinemez (arşivlenebilir). Aynı kural kartlar için de geçerlidir.
  - `debt_payments → debts`, `receivable_collections → receivables`, `savings_transactions → savings_goals`: `CASCADE` (kayıt silinince alt hareketleri de silinir, bakiyeler otomatik geri döner).
  - `transactions.recurringPaymentId`: `SET NULL` (plan silinse de gerçekleşmiş ödemeler korunur).
  - `budgets.categoryId` benzersiz: kategori başına tek aylık bütçe.
- **Transaction:** çok adımlı her işlem (`withTransaction`) atomiktir: düzenli ödeme "Ödendi", borcun son ödemesi + hatırlatıcı kapatma, yedekten geri yükleme, tamamlanan tekrarlayan hatırlatıcının geçmişe kopyalanması vb.
- **Migration:** `exportSchema = true`, şema JSON'ları `app/schemas/` altında. Veri silen (destructive) geçiş **kullanılmaz**.
  v1 → v2: `card_transactions.installments` (mevcut harcamalar tek çekim); v2 → v3: `credit_cards.openingStatementDebt`
  (varsayılan 0). Her iki geçiş `MigrationTest` ile doğrulanır.
- **Şifreleme:** veritabanı SQLCipher ile şifrelenir; rastgele 32 baytlık parola Android Keystore'daki AES-GCM anahtarıyla sarılarak saklanır.

---

## 4. Finansal hesaplama kuralları

**Bakiyeler saklanmaz, her seferinde hareketlerden hesaplanır.** Bu, tutarsız bakiye ve çift kayıt riskini ortadan kaldırır.

### Hesap bakiyesi
```
Bakiye = Başlangıç bakiyesi
       + Gelirler − Giderler
       − Giden transferler + Gelen transferler
       + Hesaba alınan borç − Hesaptan yapılan borç ödemeleri
       − Hesaptan verilen borç (alacak) + Hesaba yapılan tahsilatlar
       − Hesaptan yapılan kredi kartı ödemeleri
```
(Tek bir SQL sorgusuyla hesaplanır: `AccountDao.observeFlows`.)

### Net durum
```
Toplam varlık = Σ banka + nakit bakiyeleri
Net Durum     = Toplam varlık + Kalan alacaklar − Kalan borçlar − Kredi kartı borçları
```

### Çift sayımı önleyen kurallar
| İşlem | Hesap bakiyesi | Kart borcu | Borç/Alacak | Aylık gider/gelir |
|---|---|---|---|---|
| Gider (nakit/banka) | − | | | **gider** |
| Kart harcaması | | + | | **gider** |
| Kart iadesi/iptali | | − | | gideri azaltır |
| **Kart ödemesi** | − | − | | **gider değil** (borç kapatma / transfer) |
| Hesaplar arası transfer | − / + | | | yok, toplam varlık değişmez |
| Borç alma (hesaba) | + | | borç + | **gelir değil**, net durum değişmez |
| Borç ödemesi | − | | borç − | **gider değil** |
| Borç verme (hesaptan) | − | | alacak + | gider değil, net durum değişmez |
| Tahsilat | + | | alacak − | gelir değil |
| Düzenli ödeme planı | etkilemez | | | etkilemez |
| Düzenli ödeme "Ödendi" | − | | | **gider** (bir işlem oluşturur) |
| Birikime ekleme/çekme | etkilemez | | | etkilemez (sanal hedef, net varlığa eklenmez) |

### Kredi kartı
- Güncel borç = mevcut borç (kart eklenirken) + harcamalar − iadeler − ödemeler
- Kullanılabilir limit = Toplam limit − Kullanılan limit (fazla ödemede borç negatif olur, limit taşmaz)
- Son ekstre tarihi: ekstre kesim günü (kısa aylarda ayın son günü). Ekstre borcu = ekstre tarihi sonundaki borç
- Kalan dönem borcu = ekstre borcu − ekstreden sonraki ödemeler (güncel borcu aşamaz)
- Asgari ödeme = ekstre borcu × asgari oran (%20 varsayılan, kart bazında değiştirilebilir) − ekstreden sonraki ödemeler
- Son ödeme tarihi: ekstreden sonraki ilk "son ödeme günü"

### Tekrarlar
Her tekrar, kayma olmaması için başlangıç tarihinden hesaplanır (`Recurrence.occurrence(anchor, n)`):
31 Ocak → 28 Şubat → 31 Mart; 29 Şubat → 28 Şubat (artık olmayan yıllar).

### Bütçe
Kategori harcaması = giderler + kart harcamaları − kart iadeleri (ay içinde). %80'de uyarı, %100 üstünde "aşıldı".

---

## 5. Bildirimler ve hatırlatıcılar

- **Hatırlatıcılar:** her hatırlatıcı için tek bir `AlarmManager` alarmı (requestCode = id) kurulur → aynı hatırlatıcı için alarm birikmez.
  Alarm tetiklendiğinde bildirim gösterilir, `lastNotifiedDate` kaydedilir (aynı tekrar için ikinci bildirim gönderilmez) ve sıradaki tekrar kurulur.
  Bildirimdeki **"Tamamlandı"** düğmesi hatırlatıcıyı uygulamayı açmadan tamamlar.
- Tamamlanan tek seferlik hatırlatıcılar geçmişte kalır; tekrarlayanlarda tamamlanan tekrar geçmişe kopyalanır, hatırlatıcı sonraki tekrara geçer.
- **Exact alarm:** Android 12+'da izin varsa `setExactAndAllowWhileIdle`, yoksa `setAndAllowWhileIdle` (birkaç dakika gecikebilir). Ayarlar ekranı izin durumunu gösterir ve izin sayfasını açar.
- **Yeniden başlatma:** `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, saat/saat dilimi değişimi ve exact alarm izni değişiminde tüm alarmlar WorkManager ile yeniden kurulur.
- **Periyodik kontrol (WorkManager, 6 saatte bir):** düzenli ödeme vadeleri, kart son ödeme tarihleri (3 gün önce ve son gün), borç vadeleri, alacak tahsilat günleri, özel günler ve bütçe uyarıları. Her olay bir kez bildirilir.
- Android 13+ `POST_NOTIFICATIONS` izni ilk açılışta ve hatırlatıcı eklerken istenir. Pil optimizasyonu muafiyeti için sistem ayar sayfası açılır.

---

## 6. Güvenlik ve yedekleme

- Uygulama **INTERNET izni istemez**; hiçbir veri cihaz dışına gönderilmez.
- `allowBackup=false` ve veri çıkarma kuralları: veriler Google bulut yedeğine/cihaz aktarımına dahil edilmez.
- **PIN:** 4–6 hane, PBKDF2-HMAC-SHA256 + rastgele tuz ile hash'lenir; 5 hatalı denemede 30 saniye bekleme.
- **Parmak izi:** AndroidX Biometric (PIN kurulu olmalıdır).
- **Otomatik kilit:** uygulama arka plana alınınca seçilen süre sonunda kilitlenir. İsteğe bağlı ekran görüntüsü engelleme (`FLAG_SECURE`).
- **Şifreli yedek:** tüm tablolar JSON'a dönüştürülür, AES-256-GCM ile şifrelenir (anahtar PBKDF2 ile paroladan türetilir, 120.000 iterasyon).
  Yanlış parola/bozuk dosya GCM etiketiyle tespit edilir.
- **Şifresiz JSON dışa aktarma** (uyarıyla) ve **geri yükleme** (mevcut veriler tek transaction'da yedekle değiştirilir, alarmlar yeniden kurulur).
- Ana sayfa, 30 gündür yedek alınmadıysa uyarı gösterir.

---

## 7. Test sonuçları

`./gradlew testDebugUnitTest` — **93 test, 93 başarılı, 0 hata** (bu depoda çalıştırılan son koşu).

| Test sınıfı | Test | Kapsam |
|---|---|---|
| MoneyTest | 4 | TL biçimlendirme, girdi ayrıştırma, geçersiz girdiler, yüzdeler |
| RecurrenceTest | 6 | Aylık/yıllık/haftalık/günlük/özel aralık tekrarları, ay sonu ve artık yıl |
| FinanceCalculatorTest | 8 | Hesap bakiyesi, transfer, kısmi borç, toplam borç/alacak, net varlık, kart giderleri, borç/alacak değişimi |
| CardInstallmentTest | 4 | Taksit bölme, ekstre tarihleri, limit/dönem borcu/gelecek taksitler, giderin aylara dağılımı |
| MigrationTest | 2 | v1→v2 ve v2→v3 geçişlerinin veri kaybı olmadan yapılması |
| CardOpeningDebtTest | 2 | Yeni eklenen kartta yanlış gecikme uyarısı olmaması, ödenmemiş ekstrenin doğru vadesi |
| CardCalculatorTest | 7 | Ekstre/son ödeme tarihleri, harcama, iade, ödeme, dönem borcu, asgari ödeme, fazla ödeme |
| BudgetSavingsTest | 4 | Bütçe seviyeleri ve durumları, birikim ilerlemesi, çekim sınırı |
| ReminderAndRecurringTest | 12 | Alarm zamanı, çift bildirim engeli, tamamlanan tekrar, tekrarlayan ödeme tarihleri ve bitiş |
| SecurityTest | 5 | PIN hash, AES-GCM, şifreli/şifresiz yedek kodlama, geçersiz dosya |
| LedgerTest | 4 | İşlem listesinde açılış bakiyeleri, borç/alacak ve birikim kayıtları; alt menü sekme ayarları |
| CardPaymentDialogTest | 3 | Kart ödemesinde serbest tutar, asgari kısayolu, boş tutar engeli |
| RepositoryIntegrationTest | 15 | Gerçek Room SQL'i ile: transfer, kart ödemesi çift sayımı, kısmi ödeme/tahsilat, FK kısıtları, düzenli ödeme, hatırlatıcı geçmişi, yedek/geri yükleme |
| ScreenRenderTest | 17 | 17 ekranın demo verisiyle hatasız çizilmesi (ve ekran görüntüleri) |

Kısıtlı ağlarda Robolectric'in Android jar'larını farklı bir Maven aynasından indirmesi için:
`./gradlew testDebugUnitTest -ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2`

---

## 8. Önemli tasarım kararları

1. **Bakiye hesaplanır, saklanmaz** — çift sayım ve tutarsızlık imkânsız hale gelir.
2. **Kart ödemesi gider değildir**; harcama anında gider yazılır.
3. **Borç alma/verme gelir/gider değildir**; yalnızca varlık ↔ yükümlülük hareketidir. İsterseniz hesabı etkilemeden de borç kaydedilebilir.
4. **Birikim hedefleri sanaldır** — banka bakiyesini değiştirmez, net varlığa eklenmez.
5. **Bütçeler kategori başına aylık sabit limittir** (her ay için geçerli); raporlarda geçmiş aylar da aynı limitle kıyaslanır.
6. **Düzenli ödemelerde "Son ödeme tarihi"**, planın bitiş tarihi olarak yorumlandı (ör. son kredi taksiti). Her vade tarihi zaten bir ödeme tarihidir.
7. **Hareketi olan hesap/kart silinemez**, arşivlenir (finansal geçmiş korunur).
8. **Tek para birimi TL**, varsayılan ve tek dil Türkçe; ilk sürümde yalnızca açık tema.
9. Asgari ödeme oranı kart bazında ayarlanabilir (%20 varsayılan; Türkiye'de limite göre %20/%40).

## 9. Bilinen sınırlamalar

- Bu geliştirme ortamında Android emülatörü/cihaz olmadığından uygulama gerçek bir cihazda çalıştırılarak denenmedi.
  Doğrulama; derleme, R8 release derlemesi, JVM/Robolectric testleri ve Robolectric üzerinde ekran çizimleriyle yapıldı.
  AlarmManager, bildirimler, biyometrik doğrulama, SQLCipher ve dosya seçici gibi cihaza bağlı akışları ilk kurulumda elle denemeniz önerilir.
- Xiaomi/Huawei gibi bazı üreticiler arka plan işlerini agresif kısıtlayabilir; uygulamayı pil kısıtlamasından muaf tutun.
- Çoklu para birimi yoktur. Bildirimler WorkManager ile günde birkaç kez kontrol edildiğinden ekstre günü bildirimi gün içinde değişken bir saatte gelir.
