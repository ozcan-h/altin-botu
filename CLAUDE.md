# Depo rehberi

Bu depoda iki proje var:
- Kökteki `altin_bot.py` vb.: kullanıcının eski Python altın fiyatı botu (HoneyDay ile ilgisi yok, dokunma).
- `HoneyDay/`: Android kişisel finans ve hatırlatıcı uygulaması (Kotlin + Jetpack Compose). Aktif proje bu.

HoneyDay üzerinde çalışmadan önce mutlaka şunları oku:
1. `HoneyDay/HANDOFF.md` — önceki uzun geliştirme sohbetinin tam özeti: kararlar, sürüm geçmişi, açık konular, çalışma kuralları.
2. `HoneyDay/README.md` — kurulum, mimari, finansal hesaplama kuralları, testler.

Kullanıcıyla Türkçe konuş. Değişikliklerden sonra testleri çalıştır, sürüm çıkarırken HANDOFF.md'deki adımları izle
ve imza anahtarını (`HoneyDay/keystore/debug.keystore`) asla değiştirme.
