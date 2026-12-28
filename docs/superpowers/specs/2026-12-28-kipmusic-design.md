# kipmusic: ürün planı

## Context

Koşu için kişisel müzik uygulaması. Tek kullanıcı, mağaza yayını yok. Depo şu an boş.

Çözülen iki sorun:
- Koşarken müzik kontrolü zor.
- Müzik, koşu takibi ve zamanlayıcı ayrı uygulamalarda.

Çalışma sırası: **özellikler (bu plan) → görsel dizayn → teknoloji → kod.**
Bu planın onayı kod yazımını başlatmaz.

## Verilen kararlar

| Konu | Karar |
|---|---|
| Dağıtım | Yalnızca kişisel kullanım |
| Platform | Önce Android. iOS sonraya kalır |
| Müzik kaynağı | Yerel dosya aktarma + YouTube linkiyle indirme |
| Kulaklık | Standart kontrol + özelleştirme |
| Koşu özellikleri | Koşu ekranı, aralıklı antrenman, GPS takibi, BPM eşleme |
| BPM davranışı ve özellik sırası | Ertelendi |

## Aşama 1: Müzik çekirdeği

"Öneri" işaretli maddeler kullanıcı kararı değil, değiştirilebilir.

**1. Kütüphane**
- Telefondan bir veya birden fazla ses dosyası seçilir, uygulamaya eklenir.
- Çalma listesi oluşturulur, sıralanır, silinir.
- Öneri: Dosyalar uygulama içine kopyalanır. Orijinali silinse de müzik çalar.

**2. YouTube linki**
- Link yapıştırılır, ses indirilir, kütüphaneye eklenir.
- Durum görünür: bekliyor, iniyor, hazır, hata. Hatalı indirme tekrar denenir.
- İndirilen müzik internetsiz çalar.
- Öneri: YouTube uygulamasındaki "Paylaş" menüsünden doğrudan gönderim.
- Öneri: İlk sürümde tek video. Oynatma listesi linki sonraya kalır.

**3. Çalar**
- Ekran kapalıyken ve uygulama arka plandayken çalar.
- Kilit ekranı ve bildirimde kontrol bulunur.
- Karıştırma ve tekrar desteklenir.
- Arama gelince durur, bitince devam eder. Kulaklık çıkınca durur (öneri).

**4. Kulaklık**
- Varsayılan: oynat/duraklat, sonraki, önceki.
- Ayarlarda sonraki ve önceki komutlarına başka görev atanır: 15 sn ileri/geri, liste değiştir, favorile.
- Sınır: Uygulama yalnızca kulaklığın gönderdiği komutu görür. Kulaklığın kendi asistan veya gürültü engelleme basışları değiştirilemez.

**5. Koşu ekranı**

```
┌──────────────────────┐
│ Liste: Sabah koşusu  │
│ Şarkı adı            │
│                      │
│   ┌──────────────┐   │
│   │  DURAKLAT    │   │
│   └──────────────┘   │
│ ┌────────┐┌────────┐ │
│ │ ÖNCEKİ ││SONRAKİ │ │
│ └────────┘└────────┘ │
│  Kilit: basılı tut   │
└──────────────────────┘
```

- Yalnızca dev tuşlar, yüksek kontrast, dokunma kilidi.
- Taslak yerleşimdir. Son görünüm dizayn aşamasında belirlenir.

## Sonraki aşamalar (sırası açık)

- **Aralıklı antrenman:** ısınma/hızlı/yavaş süreleri, müzik üstüne sesli uyarı.
- **GPS takibi:** mesafe, süre, tempo, koşu geçmişi.
- **BPM eşleme:** uygun şarkıyı seçme, hız ayarı veya ikisi. Karar ertelendi.

Dizayn aşamasında koşu ekranında bu üçü için yer ayrılır. Her biri kendi planını alır.

## Kapsam dışı

Hesap sistemi, bulut eşitleme, sosyal özellikler, mağaza yayını, reklam, YouTube içinde arama.

## Riskler

- **YouTube şartları:** İzinsiz indirme, kişisel kullanımda da şartlara aykırıdır. Risk kullanıcıya aittir.
- **YouTube değişiklikleri:** İndirme zaman zaman bozulur. Bu parça diğerlerinden ayrı tutulur. Bozulduğunda çalar ve dosya aktarma etkilenmez.
- **Android kurulum kuralı:** Google geliştirici doğrulaması Ocak 2027'den itibaren kademeli olarak dünyaya yayılıyor. Kişisel kullanım yolları açık: ücretsiz sınırlı dağıtım hesabı, bilgisayardan ADB ile kurulum veya tek seferlik gelişmiş akış (24 saat bekleme). Yol, teknoloji aşamasında seçilir.

## Onay sonrası adımlar

1. Bu içerik `docs/superpowers/specs/2026-12-28-kipmusic-design.md` olarak depoya yazılır ve `claude/zen-feynman-vnb5m1` dalına gönderilir.
2. Görsel dizayn: 2-3 farklı yön tıklanabilir taslak olarak hazırlanır. Ekranlar: kütüphane, link ekleme, çalar, koşu ekranı, kulaklık ayarı. Seçim kullanıcıda.
3. Teknoloji: seçenekler, artı/eksi ve öneri sunulur. Seçim kullanıcıda.
4. Aşama 1 için uygulama planı yazılır, ayrıca onaylanır. Kod bundan sonra başlar.

## Doğrulama

Dizayn aşaması: her taslak telefon boyutunda ekran görüntüsüyle kontrol edilir.

Aşama 1, gerçek telefonda şu senaryolarla tamamlanmış sayılır:
1. Yerel dosya eklenir, orijinali silinir, müzik yine çalar.
2. YouTube linkinden ses iner, uçak modunda çalar.
3. Geçersiz link anlaşılır hata verir, uygulama çalışmaya devam eder.
4. Ekran kapalı 60 dakika kesintisiz çalar.
5. Telefon cepteyken kulaklıkla duraklat, sonraki, önceki çalışır.
6. Atanan özel görev kulaklıktan çalışır, uygulama yeniden açılınca korunur.
7. Koşarken koşu ekranı tuşlarına bakmadan veya tek bakışta basılır. Kilitliyken cepte dokunma algılanmaz.
