# Kurulum

## 1. İmza anahtarı (bir kez)

> Anahtar değişirse uygulama güncellenemez, silinip kurulur ve müzikler gider. Gerçek müzik eklemeden önce anahtar kurulur.

JDK kurulu bir bilgisayarda:

```bash
keytool -genkeypair -v -keystore kipmusic.jks -alias kipmusic -keyalg RSA -keysize 4096 -validity 10000 -storetype PKCS12
base64 -w0 kipmusic.jks > kipmusic.txt     # macOS: base64 -i kipmusic.jks -o kipmusic.txt
```

GitHub deposunda **Settings → Secrets and variables → Actions → New repository secret** ile üç sır eklenir:

| Ad | Değer |
|---|---|
| `KIP_KEYSTORE_BASE64` | `kipmusic.txt` içeriği |
| `KIP_KEYSTORE_PASSWORD` | `keytool` sırasında verilen parola |
| `KIP_KEY_ALIAS` | `kipmusic` |

`kipmusic.jks` ve parola depo dışında, güvenli bir yerde saklanır. `kipmusic.txt` silinir. Anahtar kaybolursa geri getirilemez.

Sırlar yoksa derleme yine çalışır, fakat her seferinde farklı anahtarla imzalanan deneme APK'sı üretir. Yeni sürüm eskisinin üstüne kurulamaz.

## 2. APK'yı indirme

1. GitHub'da **Actions → APK** açılır, en üstteki yeşil çalışma seçilir.
2. **Artifacts** altından `kipmusic-apk` indirilir. Zip dosyasıdır, içinden APK çıkarılır.

## 3. Telefona kurma

1. APK telefonda açılır.
2. Android, dosyayı açan uygulama için "bilinmeyen uygulama yükleme" izni ister. İzin verilir.
3. Bilgisayar varsa diğer yol: `adb install -r app-release.apk`.

## Başka uygulamanın müziği

Spotify, YT Music gibi uygulamaların koşu ekranından yönetilmesi için bildirim erişimi gerekir. Bildirimler okunmaz.

1. **Yeni koşu → Başka uygulama → Erişim ver** ile Android ayarı açılır, kipmusic anahtarı açılır.
2. Anahtar griyse (Android 13 ve sonrası, APK ile kurulum): **Ayarlar → Uygulamalar → kipmusic → üç nokta → Kısıtlanmış ayarlara izin ver**. Sonra 1. adım yinelenir.
