# kipmusic: onaylanan dizayn

Onay tarihi: 28 Aralık 2026. Seçilen yön: A "Sahil". Davranış kuralları [ürün belgesinde](../docs/superpowers/specs/2026-12-28-kipmusic-design.md), yapım sırası [yol haritasında](../docs/superpowers/plans/2026-12-28-kipmusic-yol-haritasi.md).

Tıklanabilir taslak: https://claude.ai/artifact/TQqCyKXGzBdhiJithQop6M (yalnızca sahibine açık)

## Klasörler

| Yol | İçerik | Uygulamada kullanımı |
|---|---|---|
| `ekranlar/` | 60 ekran görüntüsü, 390x844 telefon, 2 kat çözünürlük | Görünüm karşılaştırması |
| `degerler.json` | Renkler, gün ve hava değerleri, hız ve adım tabloları, dolap seçenekleri, süreler | Olduğu gibi veri olarak alınır |
| `metinler.json` | Türkçe, İngilizce, Almanca, İspanyolca arayüz metinleri (ana ekran, koşu, ayarlar) | Çeviri dosyasının başlangıcı |
| `prototip/` | Taslağın ana sayfaları ve pano dizini | Çizim yolları ve hareket formülleri buradan taşınır |
| `kaynak/` | Taslağı üreten betikler | Yalnızca taslak yeniden üretilecekse |

`degerler.json` ve `metinler.json` prototipten otomatik çıkarıldı. Değer değişirse önce taslak, sonra bu dosyalar güncellenir.

## Ekranlar

| Bölüm | Ekranlar |
|---|---|
| Müzik | [Koşu ekranı](ekranlar/Main.jpg), [Çalar](ekranlar/Calar.jpg), [Kütüphane](ekranlar/Kutuphane.jpg), [Müzik ekle](ekranlar/Ekle.jpg), [Kulaklık](ekranlar/Kulaklik.jpg) |
| Karakter, hava, hız | [Karakter](ekranlar/Karakter.jpg), [Hava bilinmiyor](ekranlar/Sahne.jpg), [Sabah, yağmur, yürüyüş](ekranlar/Sabah.jpg), [Gündüz, açık, depar](ekranlar/Gunduz.jpg), [Gün batımı, kar, koşu](ekranlar/Kar.jpg) |
| Tema | [Tema ayarı](ekranlar/Tema.jpg), [Gece](ekranlar/Gece.jpg), [Dolu renk](ekranlar/Dolu.jpg) |
| Tam ekran ve kilit | [Tam ekran, tuşlar gizli](ekranlar/Tam.jpg), [Tam ekran, tuşlar açık](ekranlar/TamTus.jpg), [Tam ekran, kilitli](ekranlar/Kilit.jpg) |
| Yeni koşu, özet, ayarlar | [Yeni koşu](ekranlar/YeniKosu.jpg), [Takvim](ekranlar/Takvim.jpg), [Koşu özeti](ekranlar/Ozet.jpg), [Ayarlar](ekranlar/Ayarlar.jpg) |
| Koşu yerleri | [Yer seçimi](ekranlar/Yer.jpg), [Orman](ekranlar/Orman.jpg), [Sahil yolu, gün batımı](ekranlar/Yol.jpg), [Şehir, gece, yağmur](ekranlar/Sehir.jpg), [Dağ, sabah, kar](ekranlar/Dag.jpg), [Çöl](ekranlar/Col.jpg) |
| Dolap | [Cinsiyet](ekranlar/Cinsiyet.jpg), [Üst giyim](ekranlar/Ust.jpg), [Alt giyim](ekranlar/Alt.jpg), [Başlıklar](ekranlar/Baslik.jpg), [Kulaklık, kablo seçimi](ekranlar/KulaklikSec.jpg), [Çantalar](ekranlar/Canta.jpg), [Takılar](ekranlar/Taki.jpg) |
| Ana ekran | [Ana ekran](ekranlar/Menu.jpg), [Ana ekran, koşu sürerken](ekranlar/MenuKosu.jpg) |
| Takvim, galeri, anılar | [Takvim, hafta](ekranlar/TakvimHafta.jpg), [Takvim, yıl](ekranlar/TakvimYil.jpg), [Galeri](ekranlar/Galeri.jpg), [Fotoğraf](ekranlar/Foto.jpg), [Koşu anısı](ekranlar/Ani.jpg), [Koşuda gerçek kamera](ekranlar/Kamera.jpg), [Çekimden sonra seçim](ekranlar/Cekim.jpg) |
| Seri, başarımlar, su | [Başarımlar ve seri](ekranlar/Basarim.jpg), [Haftanın özeti](ekranlar/Hafta.jpg), [Su](ekranlar/Su.jpg), [Su, hatırlatıcı](ekranlar/SuHatirlat.jpg) |
| Albüm, etiket, kip | [Albümler](ekranlar/Album.jpg), [Şarkı, albüm ve etiket](ekranlar/Sarki.jpg), [Kipler](ekranlar/Kip.jpg), [Yeni kip](ekranlar/YeniKip.jpg) |
| Podcast | [Koşarken kayıt](ekranlar/PodKayit.jpg), [Podcast](ekranlar/Podcast.jpg), [Bölüm](ekranlar/Bolum.jpg) |
| Birim, saat, dil | [Ölçü birimleri](ekranlar/Birim.jpg), [Saat, konum, yaz saati](ekranlar/Saat.jpg), [Dil](ekranlar/Dil.jpg) |
| Işık ve nefes molası | [Bir gün, hızlandırılmış](ekranlar/GunAkisi.jpg), [Sabah ışığı](ekranlar/Isik9.jpg), [Akşamüstü ışığı](ekranlar/Isik16.jpg), [Nefes molası](ekranlar/Mola.jpg) |

## Taslakta temsili olanlar

- Fotoğraf ve videodaki karakter yer tutucudur. Uygulama telefonun gerçek kamerasını açar.
- Konum, hız, hava, mikrofon ve bildirim taklit edilir. Şarkılar, koşular ve sayılar örnektir.
- Panolar arasında bilgi taşınmaz.
- Çeviriler anadil konuşuru tarafından denetlenmedi.

## Prototipten taşınacak parçalar

`prototip/Main.dc.html` içindeki yerler:

| Ad | Görevi |
|---|---|
| `GP`, `CAD`, `STR`, `gait` | Hıza göre adım. Basan ayak yere sabit kalır |
| `lightAt`, `phase`, `TIMES` | Saate göre güneş, ay, gölge ve gökyüzü rengi |
| `zoneOf`, `setZone` | Saat dilimi, yaz saati, doğuş ve batış |
| `PLACES`, `draw3` | Altı koşu yeri, yandan ve göz hizasından aynı çizim |
| `self` | Koşarken selfie karakterinin hareketi |
| `defs` içindeki `fl*`, `ft*`, `fh*`, `th*`, `sn*` | Dolap parçalarının çizimleri, önden ve yandan |

## Taslağı yeniden üretme

```bash
cd design/kaynak && mkdir -p project && sh build.sh
```

Python 3 ve Node gerekir. Çıktı `project/` klasörüne yazılır ve depoya eklenmez. Betikler sırayla birbirinin üstüne yama uygular, uygulama koduna örnek alınmaz. B ve C yönlerinin panoları yalnızca çevrimiçi taslaktadır.
