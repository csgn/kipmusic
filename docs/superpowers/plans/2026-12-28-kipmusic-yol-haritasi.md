# kipmusic yol haritası

> **Uygulayan için:** Bu belge ana plandır. Her aşama için `docs/superpowers/plans/` altında adım adım görev planı yazılır (dosya yolları, imzalar, testler, komutlar). İlki: [Aşama 0 ve 1](2026-12-28-asama-0-1-iskelet-ve-muzik.md). Kod, ilgili aşama planı onaylanınca başlar. Görev planları superpowers:executing-plans veya superpowers:subagent-driven-development ile uygulanır.

**Hedef:** Koşarken tek uygulamayla müzik dinlenen, koşu kaydedilen ve her koşunun anı olarak saklandığı kişisel Android uygulaması.

**Mimari:** Dört katman. *Çekirdek* saf hesap ve kurallardır, telefon olmadan test edilir. *Veri* telefondaki kayıttır. *Cihaz* ses, konum, kamera, mikrofon, bildirim ve indirmeyi sarar. *Arayüz* yalnızca çekirdek ve veriyi gösterir. Koşu, müzik ve kayıt arka plan servisinde yaşar, arayüz kapansa da sürer.

**Teknoloji:** Kotlin + Jetpack Compose. Gerekçe: [teknoloji belgesi](../specs/2026-12-28-teknoloji-secenekleri.md).

| Katman | Yer | Araç |
|---|---|---|
| Çekirdek | `:core` modülü, saf Kotlin | Android sınıfı göremez. iOS sonraya kalınca aynı kod taşınır |
| Veri | `:app`, `data` paketi | Room, DataStore |
| Cihaz | `:app`, `device` paketi | Media3 (ses, kulaklık), Aşama 2'de youtubedl-android |
| Arayüz | `:app`, `ui` paketi | Jetpack Compose, sahne Compose Canvas ile |

Kesin sürümler ilk görev planındadır. Konum, kamera ve podcast araçları kendi aşama planında seçilir.

**Kaynaklar:** [Ürün belgesi](../specs/2026-12-28-kipmusic-design.md), [dizayn](../../../design/README.md).

## Değişmez kurallar

- Yalnızca kişisel kullanım. Hesap, sunucu, reklam, izleme yok. Bütün veri telefonda durur.
- Müzik, koşu kaydı ve podcast internetsiz çalışır. İnternet yalnızca hava ve YouTube indirme için gerekir.
- Verilmeyen izin yalnızca kendi özelliğini kapatır. Uygulama çökmez, ekran boş kalmaz.
- Zaman UTC ve saat dilimi adıyla saklanır. Süre, duvar saatinden değil sabit artan sayaçtan ölçülür.
- Saklama birimleri: metre, saniye, °C, kg, ml. Çevrim yalnızca gösterimdedir.
- Dokunma hedefi en az 44 dp, koşu ekranındaki ana tuşlar en az 100 dp yüksekliktedir.
- Yazı zeminle en az 4,5:1 karşıtlık taşır. Tuş yazısı zemine göre siyah veya beyaz seçilir.
- Uygulama zemini `#000000`, yazı tipi Geist. Renk ve tabloların kaynağı `design/degerler.json`, metinlerin kaynağı `design/metinler.json` dosyasıdır. Koddaki karşılıkları test ile bu dosyalara bağlanır.
- Geçiş ve sahne hedefi 60 kare/sn. Ekran kapalıyken hiçbir çizim çalışmaz.
- Animasyon anahtarı seçilene kadar telefonun hareket ayarını izler.
- Müzik, fotoğraf, koşu gibi kullanıcı verisi yalnızca kullanıcı isteğiyle silinir.

## Veri modeli

Adlar kodda aynen kullanılır.

| Kayıt | Alanlar |
|---|---|
| `Song` | id, file, title, artist, durationSec, coverFile?, source (`file`, `youtube`), sourceUrl?, favorite, addedAt |
| `Tag`, `SongTag` | id, name; songId, tagId |
| `Album`, `AlbumSong` | id, name, color; albumId, songId, position |
| `Kip`, `KipTag` | id, name, color; kipId, tagId |
| `Download` | id, url, status (`queued`, `running`, `done`, `failed`), progress, error?, songId? |
| `Run` | id, startUtc, endUtc?, zoneId, distanceM, activeSec, kcal, place, weather, tempC?, goalType (`distance`, `time`, `free`), goalValue?, note, state (`active`, `paused`, `finished`) |
| `RunPoint` | runId, tSec, lat, lon, speedMps, accuracyM |
| `Breather` | runId, startSec, durationSec |
| `Play` | runId?, songId?, title, artist, startUtc |
| `Media` | id, runId?, type (`photo`, `video`), file, takenUtc, zoneId, durationSec?, inMemory |
| `Show`, `Episode` | id, name, color; id, showId, runId?, title, voiceFile, durationSec, musicVolume, recordedUtc |
| `EpisodeMusic` | episodeId, songId?, offsetSec, songPositionSec, durationSec |
| `Water` | id, utc, zoneId, ml |
| `Settings` | karakter, tema, birimler, dil, saat, konum, animasyon, kulaklık, hedefler, dinlenme sınırı, su hatırlatıcı, ağırlık |

- `Song.file`, içeriğin SHA-256 özetidir, tekildir. Aynı dosya bu yolla tanınır.
- `Play.title` ve `Play.artist` kopyadır. Şarkı silinse de eski koşunun listesi okunur.
- Başarım, seri, toplam ve özet saklanmaz, `Run` kayıtlarından hesaplanır.
- Şarkı silinince albüm ve etiket bağı silinir, `Play` kalır.

## Çekirdek kurallar ve örnek sonuçlar

Aşama planlarındaki testler bu satırlardan yazılır.

**Hız → hareket** `gaitOf(kmh)`

| Girdi | Sonuç |
|---|---|
| 0,9 | duruyor |
| 1,0 ve 6,4 | yürüyor |
| 6,5 ve 14,0 | koşuyor |
| 14,1 | depar |

**Tempo ve süre** `paceText(meters, seconds, unit)`, `timeText(seconds)`

| Girdi | Sonuç |
|---|---|
| 6400 m, 2189 sn, km | `5:42` |
| 6400 m, 2189 sn, mil | `9:10` |
| 5 m, 10 sn | `--:--` (10 metreden kısa) |
| 59 sn, 1758 sn, 3661 sn | `0:59`, `29:18`, `1:01:01` |

**Kalori** `kcal(meters, kg) = km × kg × 1,036`, tam sayıya yuvarlanır. 6400 m ve 70 kg → 464.

**Mola** 10:00 başlar, 10:10-10:12 mola, 10:30 biter → etkin süre 28:00, mola 2:00. Molada kat edilen yol sayılmaz.

**Seri** `streak(runDays, today, maxRest)`, `maxRest` varsayılan 2

| Koşu günleri | Bugün | Sonuç |
|---|---|---|
| 1, 2, 4, 7 Aralık | 9 Aralık | 4 |
| 1, 2, 4, 7 Aralık | 10 Aralık | 4 (iki dinlenme günü doldu) |
| 1, 2, 4, 7 Aralık | 11 Aralık | 0 |
| 1, 5, 6 Aralık | 6 Aralık | 2 (arada 3 dinlenme) |
| Aynı gün iki koşu | aynı gün | 1 |

**Gün ve saat dilimi** Koşunun günü kendi `zoneId` değerine göredir.

| Girdi | Sonuç |
|---|---|
| 2026-12-28 22:30 UTC, Europe/Istanbul | 29 Aralık |
| Aynı koşu, telefon sonra New York'ta | yine 29 Aralık |
| Berlin, 28 Mart 2027, 01:30-03:30 yerel | süre 1:00:00 (yaz saati geçişi) |

**Kip** Seçilen etiketlerden en az birini taşıyan her şarkı girer. Etiketsiz kip oluşturulamaz.

**Kulaklık** Çift basış `next`, üçlü basış `previous` komutu olarak gelir. Atanabilir görevler: şarkı değiştir, 15 sn atla, liste değiştir, favorile. Tek basış her zaman oynat/duraklat.

**Su hatırlatıcı** 09:00-22:00, 2 saatte bir → 09, 11, 13, 15, 17, 19, 21, günde 7. Hedef dolunca o gün durur.

**Işık** `lightAt(hour, sunrise, sunset)`: güneş doğuşta solda, batışta sağdadır. Gölge ışığın tersine düşer, öğlen en kısadır. Güneş altındayken hilal görünür. Kutup günleri için gün uzunluğu sınırlanır.

**Madalyalar** 100, 500, 1000 km; tek koşuda 10 km ve 21,1 km; haftada 4 koşu; ilk ve 200. koşu; 100.000 kcal; yağmurda, karda ve gece (19:00 ve sonrası) koşu.

**Konum süzme (öneri)** Doğruluğu 30 metreden kötü nokta ve 30 km/sa üstü sıçrama atılır. Hız 1 km/sa altındayken mesafe artmaz.

## Aşamalar

Her aşama telefona kurulabilen, tek başına işe yarayan bir sürüm üretir. Sıra öneridir: önce koşuda kullanılabilir hale gelir, görsel zenginlik ve anılar üstüne eklenir.

| Aşama | Teslim | Bağlı |
|---|---|---|
| 0. İskelet | Boş uygulama telefonda açılır, testler ve kurulum dosyası GitHub'da otomatik üretilir | Teknoloji |
| 1. Müzik | Dosya ekleme, çalar, arka plan, kilit ekranı, kulaklık | 0 |
| 2. YouTube | Linkten ses indirme, kuyruk, hata ve tekrar | 1 |
| 3. Koşu kaydı | Konumla mesafe, süre, tempo, mola, koşu ekranı (sade zemin), takvim listesi | 1 |
| 4. Sahne | Altı yer, hava, gün, ışık, hıza uyan karakter, tam ekran, kilit | 3 |
| 5. Göz kamerası | Ana ekran, elde telefon, 3B geçiş, akan arka plan | 4 |
| 6. Karakter ve tema | Dolap, selfie, dış kamera, tema | 5 |
| 7. Hedef ve geçmiş | Yeni koşu, takvim görünümleri, seri, başarımlar, hafta özeti | 3 |
| 8. Kamera ve anılar | Gerçek kamera, anı kararı, galeri, koşu anısı | 7 |
| 9. Müzik düzeni | Albüm, etiket, kip | 1 |
| 10. Podcast | Koşarken kayıt, müzik karışımı, bölümler | 3, 8 |
| 11. Su | Kayıt, hedef, hatırlatıcı | 0 |
| 12. Dünya ayarları | Birim, dil, saat dilimi, yaz saati, otomatik hava | 4, 7 |
| 13. Yedek ve saha | Dışa aktarma, geri yükleme, pil ve gerçek koşu denemesi | hepsi |

Sonraya kalanlar: aralıklı antrenman, harita, BPM eşleme, iOS. Her biri kendi planını alır.

### Aşama 0: İskelet

Görev planı: [Aşama 0 ve 1](2026-12-28-asama-0-1-iskelet-ve-muzik.md).

- Çekirdek ayrı modüldür, cihaz koduna bağlanamaz.
- Her gönderimde testler çalışır, kurulabilir APK üretilir. İmza anahtarı depoya girmez.
- Tasarım değerleri ve metinler kodda tek yerdedir, test `design/` dosyalarıyla karşılaştırır.
- **Tamam:** APK telefona kurulur, siyah zeminde Geist yazı görünür.

### Aşama 1: Müzik

Durum: kod ve otomatik testler tamam, [telefon denemesi](../../denemeler/asama-1.md) bekliyor.

- Dosyalar uygulama klasörüne kopyalanır, etiket bilgisi ve kapak okunur. Aynı dosya ikinci kez eklenmez.
- Çalma sırası, karıştırma, tekrar, kaldığı yer kapanınca korunur.
- Arama gelince durur, bitince sürer. Kulaklık çıkınca durur, kendiliğinden başlamaz.
- Ekranlar: Kutuphane, Ekle, Calar, Kulaklik.
- **Tamam:** Ürün belgesi doğrulama 1, 4, 5, 6, 22.

Aşama 2-13 durumu: kod ve otomatik testler tamam, [telefon denemesi](../../denemeler/asama-2-13.md) bekliyor. Ayrı görev planı yazılmadı, bu belge ve onaylı ekranlar uygulandı.

### Aşama 2: YouTube
- İndirme parçası tek arayüzün arkasındadır: `download(url) → ilerleme → dosya veya hata`. Bozulunca yalnızca bu parça değişir.
- İndirici, uygulama yeniden kurulmadan güncellenir.
- Hata metni nedeni söyler: bağlantı, geçersiz link, kaldırılmış video, indirici eski.
- **Tamam:** Doğrulama 2, 3.

### Aşama 3: Koşu kaydı
- Koşu durumları: `active → paused → active → finished`. Her nokta anında kaydedilir.
- Uygulama veya telefon kapanırsa yarım koşu açılışta bulunur: "Sürdür" veya "Kaydet".
- Koşu servisi uygulama görünürken başlar, ekran kapanınca konum almayı sürdürür.
- **Tamam:** Doğrulama 16, 17, 20, 25 ve bilinen 1 km parkurda en çok %3 sapma (öneri).

### Aşama 4: Sahne
- Prototipteki çizim ve adım formülleri taşınır, `degerler.json` tabloları kullanılır.
- Zemin hızı ile adım aynı saate bağlıdır. Basan ayak kaymaz, gövde sıçramaz.
- Hava ve gün önce elle seçilir. Otomatik hava Aşama 12'dedir.
- **Tamam:** Doğrulama 7, 8, 9, 12, 19, 24.

### Aşama 5: Göz kamerası
- Yandan görünüm ve göz görünümü aynı yer listesini çizer. Geçiş yaklaşık 2 saniyedir.
- **Tamam:** Doğrulama 14, 17, 21, 33.

### Aşama 6: Karakter ve tema
- Dolap parçaları tek yerde tanımlanır: önden, yandan ve küçük resim aynı kaynaktan gelir.
- **Tamam:** Doğrulama 10, 11, 13, 18, 23.

### Aşama 7: Hedef ve geçmiş
- **Tamam:** Doğrulama 15, 28 ve yukarıdaki seri, kalori, gün tabloları.

### Aşama 8: Kamera ve anılar
- Telefonun gerçek kamerası uygulama içinde açılır. Müzik ve koşu kaydı kesilmez.
- Çekim `inMemory=false` ile kaydedilir, yalnızca "Anıya ekle" bunu değiştirir.
- Silme 6 saniye geri alınabilir, sonra dosya gerçekten silinir.
- **Tamam:** Doğrulama 26, 27.

### Aşama 9: Müzik düzeni
- **Tamam:** Doğrulama 31.

### Aşama 10: Podcast
- Ses ayrı dosyadır. Müzik kaydedilmez, `EpisodeMusic` ile hangi şarkının nereden çaldığı tutulur. Bu sayede müzik sesi sonradan değişir.
- Kayıt parça parça diske yazılır. Çökme en çok son birkaç saniyeyi kaybettirir.
- Şarkı silinmişse bölüm yalnızca sesle çalar.
- **Tamam:** Doğrulama 29.

### Aşama 11: Su
- **Tamam:** Doğrulama 30.

### Aşama 12: Dünya ayarları
- Hava sağlayıcısı seçilir. Gönderilen konum yaklaşık 1 km'ye yuvarlanır (öneri).
- **Tamam:** Doğrulama 7, 32.

### Aşama 13: Yedek ve saha
- Tek dosyada bütün veri ve medya. Geri yükleme var olan veriyi silmeden önce sorar.
- **Tamam:** Yedek boş telefona geri yüklenir, bütün anılar açılır. 60 dakikalık gerçek koşu, ekran çoğunlukla kapalı, kesintisiz tamamlanır.

## Riskli girdiler

Belgelerde açıkça yazmayan, en olası sorunlar. Her satır, sahibi olan aşamanın testlerine girer.

1. Koşu sırasında uygulamanın sistemce kapatılması → koşu kaybolmaz, sürdürülür (Aşama 3).
2. Tünelde veya binalar arasında konum kaybı → süre akar, mesafe sıçramaz, sonra düzelir (Aşama 3).
3. Depolama dolunca indirme, video veya podcast → anlaşılır uyarı, var olan veri bozulmaz (Aşama 2, 8, 10).
4. Bozuk, etiketsiz veya desteklenmeyen ses dosyası → dosya adı gösterilir veya nedenle reddedilir, sıra durmaz (Aşama 1).
5. Koşarken arama, alarm veya navigasyon sesi → müzik kısılır ya da durur, podcast kaydı bozulmaz (Aşama 1, 10).

## Onay bekleyen varsayımlar

- Kip, etiketlerden oluşan çalma biçimidir.
- Seri en fazla art arda 2 dinlenme gününe izin verir.
- Karar verilmeden kapatılan çekim yalnızca galeride kalır.
- "Bitir" tuşu Mola ekranındadır.
