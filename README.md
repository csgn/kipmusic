# kipmusic

Koşarken müzik, mesafe, süre ve tempo tek ekranda. Android için kişisel bir koşu ve müzik uygulaması.

<p>
  <img src="docs/gorseller/ana-ekran.jpg" width="19%" alt="Ana ekran: hava, çalan şarkı ve uygulama simgeleri">
  <img src="docs/gorseller/kosu.jpg" width="19%" alt="Koşu ekranı: koşan karakter, mesafe, tempo ve müzik tuşları">
  <img src="docs/gorseller/calar.jpg" width="19%" alt="Çalar: şarkı, ilerleme çubuğu ve tuşlar">
  <img src="docs/gorseller/takvim.jpg" width="19%" alt="Takvim: ayın koşuları ve günün özeti">
  <img src="docs/gorseller/ozet.jpg" width="19%" alt="Koşu özeti: mesafe, süre, tempo ve kalori">
</p>

- [Kullanıcılar için](#kullanıcılar-için)
- [Geliştiriciler için](#geliştiriciler-için)

## Kullanıcılar için

### Gerekenler

- Android 10 veya üstü, 64 bit ARM (arm64) işlemcili telefon ya da tablet.
- Mesafe için konum izni. İzin verilmezse yalnız süre ölçülür.

### Kurulum

1. GitHub'da **Actions → APK** açılır, en üstteki yeşil çalışma seçilir.
2. **Artifacts** altından `kipmusic-apk` indirilir, zip dosyasından APK çıkarılır.
3. APK telefonda açılır, "bilinmeyen uygulama yükleme" izni verilir.

Yeni sürüm eskisinin üstüne kurulur, veriler kalır. Bunun için iki APK'nın aynı anahtarla imzalanması gerekir. "İmza uyuşmuyor" hatası çıkarsa uygulama silinmeden önce **Ayarlar → Yedek** ile yedek alınır. Ayrıntı: [docs/kurulum.md](docs/kurulum.md).

### İlk koşu

1. **Müzik → Müzik ekle** ile telefondaki dosyalar veya bir YouTube linki eklenir. Müziksiz de koşulur.
2. **Koşu** açılır. Hedef seçilir: mesafe, haritada çizilen rota, süre veya serbest.
3. **Koşuya başla** tuşuna basılır. Üç saniye geri sayılır, koşu başlar. Telefon bu sırada cebe girebilir.
4. **Koşuyu durdur** mola verir. Molada bitirme tuşu görünür.

### Koşarken kontrol

| Nereden | Ne yapılır |
|---|---|
| Koşu ekranı | Koşu ve müzik tuşları, kamera, podcast kaydı, tam ekran, dokunma kilidi |
| Bildirim | Mesafe, süre, tempo, hedef ve şarkı görünür. Koşu durdurulur veya sürdürülür, müzik duraklatılır, sonraki şarkıya geçilir |
| Kulaklık | Tek basış oynatır veya duraklatır, çift basış sonraki, üçlü basış önceki şarkıya geçer. Çift ve üçlü basışın görevi ayarlardan değişir |

Bazı kulaklıklar üçlü basışı göndermez.

### Diğer özellikler

- **Müzik:** albümler, favoriler ve etiketlerden oluşan kipler. Eklenen şarkılar internetsiz çalar.
- **Başka uygulama:** Spotify, YT Music gibi uygulamaların müziği koşu ekranından yönetilir. Şarkı adı görünmez.
- **Takvim ve başarımlar:** hafta, ay ve yıl görünümü, seri, madalyalar, haftanın özeti.
- **Anılar:** koşuda çekilen fotoğraf ve videolar, notlar, paylaşılabilir kolaj.
- **Podcast:** koşarken mikrofonla kayıt.
- **Su ve kalori:** günlük su hedefi, hatırlatma, akşam gün raporu. Kalori değerleri yaklaşıktır.
- **Karakter ve sahne:** kıyafet, vücut ölçüleri, altı koşu yeri, hava ve tema rengi.
- **Ana ekran modu:** uygulama telefonun ana ekranı olur. Ayarlardan açılır.
- **Diller:** Türkçe, İngilizce, Almanca, İspanyolca.

### Veriler ve internet

Hesap yoktur. Koşular, müzik ve fotoğraflar telefonda durur, buluta yedeklenmez. **Ayarlar → Yedek** hepsini tek bir ZIP dosyasına yazar ve geri yükler. Telefon değişmeden veya uygulama silinmeden önce yedek alınır.

İnternet yalnız şunlar için kullanılır:

| İş | Servis | Gönderilen |
|---|---|---|
| Hava | Open-Meteo | Yaklaşık 1 km'ye yuvarlanmış konum |
| Semt ve şehir adı | Telefonun kendi adres servisi | Yaklaşık 100 metreye yuvarlanmış konum |
| Rota haritası | OpenFreeMap | Bakılan harita bölgesi |
| Rota çizimi | OpenStreetMap yürüyüş rotası servisi | Haritada dokunulan noktalar |
| YouTube linki | YouTube | İstenen video |

YouTube'dan izinsiz indirme, YouTube şartlarına aykırıdır. Sorumluluk kullanana aittir. YouTube değiştikçe indirme zaman zaman bozulabilir, eklenmiş müzik bundan etkilenmez.

### Sorun giderme

| Sorun | Çözüm |
|---|---|
| Mesafe artmıyor | Konum ve konum izni açılır. Koşu ekranındaki uyarı doğru ayara götürür |
| Bildirim görünmüyor | Telefonun ayarlarından kipmusic için bildirim izni verilir |
| Hava bilinmiyor | İnternet ve konum açılır veya hava karakter ekranından elle seçilir |
| Kısa koşu seriye sayılmadı | En az 100 metre veya 5 dakika koşu gerekir |

## Geliştiriciler için

### Gerekenler

- JDK 21
- Android SDK: Platform 37.2. Yolu `ANDROID_HOME` ile veya `local.properties` içinde `sdk.dir` ile verilir.
- Gradle ayrıca kurulmaz, `./gradlew` kullanılır.

### Komutlar

```bash
./gradlew :core:test :app:testDebugUnitTest   # bütün testler
./gradlew :app:testDebugUnitTest --tests '*BootTest*'   # tek test sınıfı
./gradlew :app:lintDebug                      # Android denetimi
./gradlew :app:assembleRelease                # APK: app/build/outputs/apk/release/
adb install -r app/build/outputs/apk/release/app-release.apk
```

Telefonda denemek için release derlemesi kullanılır, debug derlemesi belirgin biçimde yavaştır.

### Yapı

| Yol | Görev |
|---|---|
| `core/` | Saf Kotlin kuralları: koşu ölçümü, seri, birimler, kulaklık basışları, ışık ve hareket hesapları. Android içermez, bir test bunu denetler |
| `app/.../data` | Room veri tabanı, DataStore ayarları, şarkılar, indirme, yedek |
| `app/.../device` | Servisler ve telefon: çalma, koşu, bildirimler, kulaklık, konum, hava, YouTube |
| `app/.../ui` | Compose ekranları. `Root.kt` ekranlar arası geçişi, `Pages.kt` ekranların veriye bağlanmasını yönetir |
| `app/.../ui/scene` | Koşan karakter ve manzara çizimi |
| `app/schemas/` | Veri tabanı sürümlerinin şemaları |
| `design/` | Onaylanan dizayn, renk ve hareket değerleri |
| `docs/` | Kurulum, ürün belgesi, planlar, telefonda deneme listeleri |

`app/...` kısaltması `app/src/main/kotlin/dev/kipmusic` yoludur. Ortak nesneler `KipApp.kt` içindeki `Graph` sınıfında kurulur.

Kullanılan başlıca araçlar: Kotlin, Jetpack Compose, Media3, Room, DataStore, CameraX, Coil, MapLibre, youtubedl-android. Sürümler [`gradle/libs.versions.toml`](gradle/libs.versions.toml) dosyasındadır.

### Arka planda çalışan servisler

- `PlaybackService`: müzik. Arayüz ona yalnız `PlayerClient` üzerinden bağlanır.
- `RunService`: koşu sırasında konum, süre ve koşu bildirimi.
- `EpisodeService`: podcast dinleme.

### Testler

Testler telefon gerektirmez, Robolectric ile bilgisayarda çalışır. Ekran görüntüleri `app/build/shots/` klasörüne yazılır. `AuditTest` ekranları farklı dil ve ölçülerde taşma ve küçük tuş için denetler, `WalkTest` uygulamada rastgele gezinir.

Konum, kulaklık, kamera ve akıcılık gerçek telefonda denenir: [Aşama 1](docs/denemeler/asama-1.md), [Aşama 2-13](docs/denemeler/asama-2-13.md).

### Kurallar

- Kodda yorum, test adı ve değişken adı İngilizcedir. Türkçe yalnız `values-tr` ve `docs/` içindedir.
- Ekrandaki her yazı dört dilde eklenir: `values`, `values-tr`, `values-de`, `values-es`.
- Önce başarısız olan test, sonra kod yazılır.
- Veri tabanı değişirse sürüm artırılır, geçiş yazılır, yeni şema depoya eklenir.
- İmza anahtarı ve parolalar depoya girmez.

### Sürüm çıkarma

1. `app/build.gradle.kts` içindeki `versionName` artırılır.
2. Değişiklik gönderilir. Her gönderimde GitHub Actions testleri çalıştırır ve APK üretir.
3. APK, çalışmanın **Artifacts** bölümünden indirilir.

İmza için `KIP_KEYSTORE_BASE64`, `KIP_KEYSTORE_PASSWORD` ve `KIP_KEY_ALIAS` sırları gerekir. Sırlar yoksa APK deneme anahtarıyla imzalanır ve eski sürümün üstüne kurulamaz. Kurulumu: [docs/kurulum.md](docs/kurulum.md).

### Lisanslar

Depoda bir proje lisansı yoktur. Yazı tipi Geist, [OFL](docs/lisanslar/geist-OFL.txt) lisanslıdır. Diğer açık kaynak araçlar uygulamadaki **Hakkında** ekranında listelenir.
