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
| Görünüm | Siyah zeminli, modern. Seçilen yerde koşan karakter, sonsuz döngü |
| Sahne | Saate ve havaya göre değişir. Hava bilinmiyorsa elle seçilir |
| Koşu yeri | Sahil, sahil yolu, orman, dağ, şehir, çöl. Elle seçilir. Dağ, şehir ve çöl öneridir |
| Havanın zemine etkisi | Yağmurda yol ıslanır, karda yol kar tutar |
| Karakter | Tamamen özelleştirilebilir |
| Tema | Tuş renkleri seçilir. Tuşlar her zaman dolu renktir |
| Tam ekran | Koşu ekranında sahneye dokununca açılır. Tuşlar gizlidir, dokununca görünür |
| Kilit | Tam ekranda bulunur |
| Karakter hareketi | Gerçek hıza uyar: durur, yürür, koşar. Hareket akıcıdır |
| Kamera | Menüler karakterin gözünden, elindeki telefonda. Koşu yandan görünür. Arada 3B kamera geçişi |
| Karakter ve çevre düzenleme | Klasik kamera uygulaması düzeni: giyside selfie, çevrede dış çekim. Kayıt tuşu alt ortada deklanşör |
| Çalar görseli | Albüm kapağı. Karakterin uzaktan görünümü yalnızca koşuda ve koşu önizlemesinde |
| Animasyonlar | Bütün uygulamada. Açılıp kapanır, başlangıçta telefonun ayarını izler |
| Takvim ve hedef | Koşular kaydedilir, takvimde gün gün görünür. Hedef girilir |
| Koşu başlangıcı | "Yeni koşu": hedef, müzik, görünüm seçilir, sonra başlar. Müzik sonra da eklenir |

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
- Üstte albüm kapağı durur. Öneri: Dosyanın kendi kapağı varsa o kullanılır, yoksa çizilmiş kapak gösterilir.
- Arama gelince durur, bitince devam eder. Kulaklık çıkınca durur (öneri).

**4. Kulaklık**
- Varsayılan: oynat/duraklat, sonraki, önceki.
- Ayarlarda sonraki ve önceki komutlarına başka görev atanır: 15 sn ileri/geri, liste değiştir, favorile.
- Sınır: Uygulama yalnızca kulaklığın gönderdiği komutu görür. Kulaklığın kendi asistan veya gürültü engelleme basışları değiştirilemez.

**5. Koşu ekranı**
- Üstte şarkı adı ve kalan süre, ortada sahne, altta önceki ve sonraki tuşları.
- Gökyüzü ekranın en üstüne kadar uzanır, başlık onun üzerinde durur. Yazı rengi gökyüzüne göre siyah veya beyaz olur.
- Sahneye dokunmak tam ekranı açar. Oynat/duraklat ayrı ve büyük bir tuştur.
- Yalnızca dev tuşlar, yüksek kontrast, dokunma kilidi.

**Tam ekran**
- Sahne bütün ekranı kaplar, telefonun durum çubuğu gizlenir.
- Tuşlar görünmez. Gizliyken hiçbir tuş çalışmaz: ilk dokunuş yalnızca tuşları gösterir.
- Görünen tuşlar: oynat/duraklat, önceki, sonraki, kilit, tam ekrandan çık.
- Öneri: Tuşlar 4 saniye dokunulmazsa gizlenir. Boş yere dokunmak hemen gizler.
- Öneri: Mesafe, süre ve tempo tam ekranda hep görünür.
- Mesafe, süre ve tempo birim yazısı olmadan simgeyle gösterilir: konum işareti, kronometre, hız göstergesi. Koşu ekranında da aynıdır.

**Kilit**
- Kilitliyken dokunuş hiçbir müzik tuşunu göstermez, yalnızca "Açmak için basılı tut" çıkar.
- Öneri: Kilit yaklaşık 1 saniye basılı tutunca açılır.
- Kulaklık tuşları kilitliyken de çalışır.
- Sınır: Kilit yalnızca uygulama içi dokunuşları engeller. Android ana ekran hareketi ve güç tuşu uygulamadan kapatılamaz.

**6. Sahne**
- Altı koşu yeri vardır, hepsi sonsuz akar. Başlangıçta sahil seçilidir.
  - Sahil: dalga, kum, palmiye.
  - Sahil yolu: deniz, korkuluk, şeritli yol, geçen araçlar. Karakter kaldırımda koşar.
  - Orman: çam, meşe, eğrelti, toprak patika.
  - Dağ: karlı zirveler, çit, çayır.
  - Şehir: binalar, sokak lambası, geçen araçlar. Gece pencereler yanar.
  - Çöl: kaya tepeler, kaktüs, kum.
- Güneş, şarkı ilerledikçe gökyüzünü geçer. Gece güneşin yerini hilal alır.
- Gün: sabah 05-09, gündüz 09-17, gün batımı 17-20, gece 20-05. Telefon saatinden gelir, elle sabitlenebilir. Saat aralıkları öneridir.
- Hava: açık, bulutlu, yağmurlu, fırtınalı, karlı, sisli. Konuma göre otomatik gelir.
- Yağmur ve fırtınada zemin koyulaşır, su birikintisi oluşur, damlalar halka bırakır.
- Karda zemin ve bitkiler kar tutar. Asfaltta tekerlek izi, koşucunun arkasında ayak izi kalır.
- Hava alınamazsa sahnede "Hava bilinmiyor, seç" görünür ve elle seçilir. İnternet olmaması müziği veya koşuyu engellemez.
- Öneri: Son bilinen hava kısa süre kullanılır, sonra bilinmiyor sayılır.

**7. Karakter**
- Vücut: ten, beden, saç, saç rengi, sakal.
- Giysi: üst, alt, ayakkabı ve renkleri.
- Aksesuar: başlık, kulaklık, gözlük ve renkleri.
- Her renkte hazır tonlar ve serbest renk seçimi bulunur. Seçimler telefonda saklanır.

**8. Hıza göre hareket**
- Karakter müziğe değil gerçek hıza uyar. Müzik dursa da koşan kişi koşar görünür.
- Eşikler (öneri): 1 km/sa altı durur, 6,5 altı yürür, 14'e kadar koşar, üstü depar. Geçişler yumuşaktır.
- Hız ölçümü için konum veya adım algılayıcı gerekir. Bu yüzden anlık hız Aşama 1'e girer.
- Hız bilinmiyorsa karakter durur (öneri).
- Basan ayak yere sabit kalır, zemin aynı hızda akar. Gövde ayak değişiminde sıçramaz.

**9. Tema**
- Tuşlar dolu renktir. Cam ve saydam seçenekleri denendi, kaldırıldı.
- Ana tuş, yan tuş ve vurgu rengi ayrı seçilir. Hazır tonlar ve serbest renk bulunur.
- Öneri: Üç köşe biçimi (yuvarlak, yumuşak, düz).
- Yazı ve simge rengi, okunaklılık için zemine göre otomatik siyah veya beyaz olur.
- Öneri: Tema bütün ekranlara uygulanır ve telefonda saklanır. Uygulama zemini siyah kalır.

**10. Kamera**
- Koşu dışındaki bütün ekranlar göz kamerasıdır: karakterin elindeki telefon ve arkasında seçilen yer görünür. El rengi karakterin ten rengidir.
- Koşu başlarken telefon aşağı iner, bakış ufka kalkar. Kamera yana çıkıp döner ve koşan karakterde durur.
- Geçiş gerçek derinlik verir: yol, ağaç, bina ve dalga aynı 3B düzende döner. Kesme veya daire efekti yoktur.
- Koşudayken ayarlara girince aynı yol tersine izlenir. Koşu kaydı sürer, "Koşuya dön" ile geri gelinir.
- Öneri: Geçiş yaklaşık 2 saniye sürer.
- Sınır: Elde telefon çerçevesi, menülerde kullanılabilir alanı daraltır. Koşu ekranı bundan etkilenmez.

**11. Kamerayla düzenleme**
- Vücut, giysi ve aksesuar: ön kamera, selfie. Karakter telefonu tek elle, yüksekten ve açılı tutar. Baştan ayakkabıya bütün vücut görünür.
- Ayar simgeleri görüntünün üstünde, seçenekler küçük resim olarak altında durur. Altta kaydırılan bölümler: Vücut, Giysi, Aksesuar, Sahne, Tema, Hız.
- Çevre (yer, hava ve gün): arka kamera, dış görünüm.
- Alt ortadaki deklanşör seçimi kaydeder. Öneri: "Vazgeç" açılıştaki haline döndürür, yandaki tuş kamerayı çevirir.
- Hız denemesi ve tema, koşu görünümü üzerinde gösterilir.

**12. Yeni koşu**
- Hedef: mesafe, süre veya serbest. Müzik: liste veya "Sonra ekle". Görünüm: hazır tema veya düzenleme.
- "Koşuya başla" geçişi başlatır. Öneri: ardından 3, 2, 1 sayılır.
- Koşu sırasında hedefin yüzdesi görünür. Müzik koşu ekranından eklenir veya değiştirilir.
- Öneri: "Bitir" yaklaşık 1 saniye basılı tutulur. Koşu kaydedilir, özet açılır. Özetin üstünde karakterin selfiesi durur.
- "Müziği duraklat" yalnızca müziği durdurur. Süre ve mesafe devam eder.
- Ayarlara girip çıkarken süre ve mesafe kesilmez.
- Bir saati geçen süre saat:dakika:saniye olarak yazılır. Uzun adlar tek satırda kısalır.

**13. Takvim ve hedef**
- Her koşu mesafe, süre, tempo, saat ve müzik listesiyle telefona kaydedilir.
- Ay görünümü: halka koşu yapılan gün, dolu daire günlük hedefi tamamlanan gün. Güne dokununca o günün koşuları açılır.
- Öneri: Günlük ve haftalık mesafe hedefi ayrı ayarlanır.

**14. Animasyonlar**
- Ayarlardaki anahtar, seçilene kadar telefonun hareket ayarını izler. Elle seçim korunur, telefon ayarına dönülebilir.
- Öneri: Kapalıyken geçişler anında olur, karakter ve sahne sabit durur.

## Sonraki aşamalar (sırası açık)

- **Aralıklı antrenman:** ısınma/hızlı/yavaş süreleri, müzik üstüne sesli uyarı.
- **GPS takibi:** rota ve harita. Mesafe, süre, hız ve koşu geçmişi Aşama 1'e girer, çünkü hedef ve takvim bunlara dayanır.
- **BPM eşleme:** uygun şarkıyı seçme, hız ayarı veya ikisi. Karar ertelendi.

Dizayn aşamasında koşu ekranında bu üçü için yer ayrılır. Her biri kendi planını alır.

## Kapsam dışı

Hesap sistemi, bulut eşitleme, sosyal özellikler, mağaza yayını, reklam, YouTube içinde arama.

## Riskler

- **YouTube şartları:** İzinsiz indirme, kişisel kullanımda da şartlara aykırıdır. Risk kullanıcıya aittir.
- **YouTube değişiklikleri:** İndirme zaman zaman bozulur. Bu parça diğerlerinden ayrı tutulur. Bozulduğunda çalar ve dosya aktarma etkilenmez.
- **Android kurulum kuralı:** Google geliştirici doğrulaması Ocak 2027'den itibaren kademeli olarak dünyaya yayılıyor. Kişisel kullanım yolları açık: ücretsiz sınırlı dağıtım hesabı, bilgisayardan ADB ile kurulum veya tek seferlik gelişmiş akış (24 saat bekleme). Yol, teknoloji aşamasında seçilir.
- **Pil:** Sürekli animasyon ve hız ölçümü pil tüketir. Öneri: ekran kapalıyken animasyon tamamen durur.
- **Tam ekranda duraklatma:** Tuşlar gizliyken iki dokunuş gerekir. Hızlı kontrol için kulaklık kullanılır.
- **Konum izni:** Hava ve hız için istenir. İzin verilmezse hava elle seçilir, müzik etkilenmez.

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
7. İnternet kapalıyken hava elle seçilir, sahne değişir.
8. Saat gün batımına geçince sahne kendiliğinden değişir.
9. Durma, yürüme ve koşma sırasında karakter birkaç saniye içinde uyar.
10. Karakter seçimleri uygulama kapanıp açılınca korunur.
11. Tema seçimi bütün ekranlara uygulanır, uygulama kapanıp açılınca korunur.
12. Tam ekranda ilk dokunuş müziği değiştirmez, yalnızca tuşları gösterir.
13. Animasyon anahtarı ilk açılışta telefonun ayarına uyar, elle seçim yeniden açılışta korunur.
14. Koşu başlangıcında ve ayarlara girişte kamera geçişi gerçek telefonda takılmaz.
15. Biten koşu takvimde doğru günde görünür, uygulama yeniden açılınca korunur.
16. Müziksiz başlayan koşuya sonradan müzik eklenir, kayıt kesilmez.
17. Koşudayken ayarlara girilip dönülür, süre ve mesafe eksilmez.
18. Deklanşör seçimi kaydeder, "Vazgeç" önceki hali geri getirir.
19. Koşarken koşu ekranı tuşlarına bakmadan veya tek bakışta basılır. Kilitliyken cepte dokunma algılanmaz.
20. Koşarken ayarlara girilip dönülür, süre kronometreyle aynı kalır.
21. Açık pencere telefonun geri tuşuyla kapanır.
22. Uzun şarkı adı, bir saati geçen koşu ve en koyu ten rengi ekranda okunur kalır.
23. Yer seçimi koşuya, menü arkasına ve selfieye uygulanır, uygulama yeniden açılınca korunur.
24. Yağmur ve kar altı yerin hepsinde zemini değiştirir.
