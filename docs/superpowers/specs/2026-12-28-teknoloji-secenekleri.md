# kipmusic: teknoloji seçenekleri

Durum: **A. Kotlin + Jetpack Compose** seçildi (28 Aralık 2026). Sürümler ve paket içerikleri 28 Aralık 2026'da kontrol edildi.

## Seçimi belirleyen işler

1. Ekran kapalıyken müzik, konum ve mikrofon aynı anda çalışır.
2. Kulaklığın "sonraki" ve "önceki" komutlarına başka görev atanır.
3. YouTube indirici bozulunca hızlı güncellenir.
4. 60 kare/sn çizilen sahne, karakter ve 3B kamera geçişi.
5. iOS sonraya kalır, ama yolu kapanmaz.

## Seçenekler

| | A. Kotlin + Jetpack Compose | B. Flutter | C. React Native + Expo |
|---|---|---|---|
| Müzik ve kulaklık | Media3. Google'ın kendi kütüphanesi, kulaklık komutları araya girilerek değiştirilir | `audio_service` 0.18.19, `just_audio` 0.10.6. Kulaklık komutları değiştirilebilir | `react-native-track-player` 4.1.2 (Ağustos 2025). 5. sürüm hâlâ deneme aşamasında |
| Konum, mikrofon, kamera | Doğrudan Android | Ayrı eklentiler, tek serviste birleştirme ek iş | Ayrı eklentiler, tek serviste birleştirme ek iş |
| YouTube | `youtubedl-android` 0.18.1 doğrudan. İndirici uygulama içinden güncellenir | `youtube_explode_dart` 3.1.0 veya A'daki parçaya köprü | A'daki parçaya köprü yazılır |
| Sahne çizimi | Compose Canvas, elle taşınır | CustomPainter, elle taşınır | Skia. Prototip JavaScript'inin bir kısmı kullanılır |
| iOS | Çekirdek ve arayüz Compose Multiplatform ile paylaşılabilir. Ses, konum, kamera yeniden yazılır | Kodun çoğu ortak | Kodun çoğu ortak |
| Ana zayıflık | iOS'ta en çok ek iş | Arka plan işleri eklentilere bağlı | Müzik kütüphanesi en zayıf halka |

## Öneri: A

- En riskli işlerin hepsi Android sistem servisidir. A'da arada eklenti yoktur.
- YouTube parçası doğrudan kullanılır. Bu, en sık bozulacak yerdir.
- iOS yolu açık kalır: çekirdek modül baştan Android'e bağlanmadan yazılır.

iOS yakın zamanda isteniyorsa B daha uygundur.

## Seçimden bağımsız sınırlar

- Android, konum ve mikrofon servisinin uygulama arka plandayken başlatılmasını kısıtlar. Koşu ve podcast kaydı uygulama ekrandayken başlar, sonra ekran kapanabilir. ([Android belgesi](https://developer.android.com/develop/background-work/services/fgs/service-types))
- YouTube indirme artık bir JavaScript motoru gerektirir. ([yt-dlp duyurusu](https://github.com/yt-dlp/yt-dlp/issues/15012)) `youtubedl-android` 0.18.1 paketinde bu motorun bulunduğu dosya içeriğinden doğrulandı. Gerçek indirme telefonda denenmedi.
- Bu indirici Python içerir, kurulum dosyasını onlarca MB büyütür. iOS'ta bu yolla çalışmaz.
- Derleme için `dl.google.com` erişimi gerekir (Android SDK ve Google kütüphaneleri).

## Seçimden sonra

1. [Yol haritası](../plans/2026-12-28-kipmusic-yol-haritasi.md) güncellendi.
2. Aşama 0 ve 1 için [görev planı](../plans/2026-12-28-asama-0-1-iskelet-ve-muzik.md) yazıldı. Sürümler deneme projesinde birlikte derlendi.
3. Plan onaylanınca kod başlar.
