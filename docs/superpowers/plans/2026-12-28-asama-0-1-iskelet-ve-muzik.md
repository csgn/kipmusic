# Aşama 0 ve 1: İskelet ve Müzik uygulama planı

> **Uygulayan için:** ZORUNLU ALT BECERİ: Bu plan superpowers:subagent-driven-development veya superpowers:executing-plans ile görev görev uygulanır. Adımlar `- [ ]` kutularıyla izlenir.

**Hedef:** Telefondaki şarkıları içeri alan, ekran kapalıyken çalan ve kulaklıktan kumanda edilen, kurulabilir ilk kipmusic sürümü.

**Mimari:** `:core` saf Kotlin modülüdür, Android sınıfı göremez. `:app` üç pakete ayrılır: `data` (kayıt), `device` (ses, dosya, kulaklık), `ui` (Compose). Müzik `PlaybackService` içinde yaşar. Arayüz ona yalnızca `PlayerClient` üzerinden bağlanır.

**Teknoloji:** Kotlin 2.5.0, Jetpack Compose (BOM 2026.12.00), Media3 1.11.2, Room 3.0.3, DataStore 1.3.0, Coil 3.7.0, Robolectric 4.18.1, Gradle 9.9.4, AGP 9.5.3.

**Kaynaklar:** [Yol haritası](2026-12-28-kipmusic-yol-haritasi.md), [ürün belgesi](../specs/2026-12-28-kipmusic-design.md), [dizayn](../../../design/README.md).

## Genel kurallar

- Paket ve uygulama kimliği `dev.kipmusic`. En düşük Android 10 (`minSdk 29`), `targetSdk 36`, `compileSdk 37.2`, JDK 21.
- `:core` içinde `android.*` ve `androidx.*` kullanılamaz.
- Zemin `#000000`, yazı tipi Geist (400, 500, 600, 700). Renkler `design/degerler.json` ile aynıdır, bunu test denetler.
- Ekran metinleri yalnızca `app/src/main/res/values/strings.xml` içindedir ve dizayndaki yazımla aynıdır.
- Dokunma hedefi en az 44 dp. Yazı karşıtlığı en az 4,5:1.
- Kullanıcı müziği yalnızca kullanıcı isteğiyle silinir. İmza anahtarı depoya girmez.
- Önce başarısız test, sonra kod. Her görev kendi kaydıyla (commit) biter ve gönderilir.
- Ses, konum ve bildirim gerçek telefonda ayrıca denenir. Robolectric sonucu "telefonda çalıştı" sayılmaz.

## İnceleme odağı

Belgelerde yazmayan, en olası beş sorun. Her biri sahibi olan görevde testle sabitlenir.

1. Uygulama kapalıyken kulaklık tuşuna basılır → kalınan şarkı başlar, kütüphane boşsa hiçbir şey olmaz ve çökmez (Görev 7).
2. Sırada bozuk veya silinmiş dosya vardır → atlanır, hepsi bozuksa durur, sonsuz döngü olmaz (Görev 6).
3. İçe alma yarıda kalır veya yer biter → yarım dosya ve hayalet şarkı kalmaz, neden yazılır (Görev 5).
4. Kayıtlı sıradaki bir şarkı artık yoktur → sıra onsuz kurulur, kalınan şarkı korunur (Görev 3).
5. Şarkı adı çok uzun, sanatçı bilgisi boş → tek satırda kısalır, tuşlar kaymaz, boş satır görünmez (Görev 9, 10).

## Dizayndan geçici farklar

Bu parçaların asıl yeri sonraki aşamalardadır. Şimdi yarım gösterilmezler.

| Ekran | Şimdi | Asıl hâli |
|---|---|---|
| Bütün ekranlar | Tam ekran siyah panel | Elde telefon ve sahne, Aşama 4-5 |
| Kütüphane | Yalnızca şarkılar | Albüm, kip ve etiketler, Aşama 9 |
| Müzik ekle | Yalnızca telefondan dosya | YouTube alanı, Aşama 2 |
| Çalar | "Koşuya başla" yerinde "Kulaklık tuşları" | Koşu tuşu Aşama 3, kulaklık ayarı menüde Aşama 5 |
| Liste kavramı | "Tüm şarkılar" ve "Favoriler" | Albüm ve kipler eklenir, Aşama 9 |

Dizaynda olmayan iki ek: şarkının `···` menüsünde "Favorile" ve "Şarkıyı sil". Silme 6 saniye geri alınabilir (`sureMs.geriAl`).

## Dosya yapısı

```text
settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/libs.versions.toml, gradlew
.github/workflows/apk.yml            test + APK
core/src/main/kotlin/dev/kipmusic/core/
  Text.kt                            süre yazısı, yazı rengi
  Headset.kt                         basış sayacı, görev eşlemesi
  Playback.kt                        liste, tekrar, saklanan sıra
app/src/main/kotlin/dev/kipmusic/
  KipApp.kt                          nesneleri kuran tek yer (Graph)
  MainActivity.kt
  data/Song.kt, KipDatabase.kt       tablo, sorgular
  data/SongRepository.kt             sıralama, favori, geri alınabilir silme
  data/KipStore.kt                   DataStore: sıra ve kulaklık ayarı
  device/TagReader.kt                ad, sanatçı, süre, kapak
  device/Importer.kt                 kopyalama ve ekleme
  device/PlayerSetup.kt              ExoPlayer kurulumu, bozuk dosya atlama
  device/PlaybackService.kt          arka plan servisi, sıra saklama
  device/HeadsetKeys.kt              tuş olayı → görev
  device/KipButtonReceiver.kt        kapalıyken kulaklık
  device/PlayerClient.kt             arayüzün gördüğü durum ve komutlar
  ui/Theme.kt, Parts.kt, Icons.kt, Cover.kt, Nav.kt
  ui/LibraryScreen.kt, AddScreen.kt, PlayerScreen.kt, HeadsetScreen.kt
app/src/test/kotlin/dev/kipmusic/    aynı paket düzeni, ortak yardımcılar TestFiles.kt ve Shot.kt
```

---

## Aşama 0

### Görev 1: Kurulabilir boş uygulama

**Dosyalar:** Gradle dosyaları, `.gitignore`, `.github/workflows/apk.yml`, `core/build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `MainActivity.kt`, `res/font/geist.ttf`, `res/values/strings.xml`, `docs/kurulum.md`. Test: `MainActivityTest.kt`, `core/.../CoreIsPureTest.kt`

**Arayüzler:** Üretir: `:core` ve `:app` modülleri, `R.font.geist`, `./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug` komutu.

- [ ] **Adım 1: Gradle iskeletini kur.** Sürümler (28 Aralık 2026'da deneme projesinde birlikte derlendi):

```toml
[versions]
agp = "9.5.3"
kotlin = "2.5.0"
ksp = "2.3.16"
composeBom = "2026.12.00"
activity = "1.13.1"
lifecycle = "2.11.1"
media3 = "1.11.2"
room3 = "3.0.3"
datastore = "1.3.0"
coroutines = "1.11.0"
coil = "3.7.0"
junit = "4.13.2"
robolectric = "4.18.1"
testCore = "1.7.0"
testJunit = "1.3.0"
```

  - `:app` eklentileri: `com.android.application`, `org.jetbrains.kotlin.plugin.compose`, `com.google.devtools.ksp`, `androidx.room3`. AGP 9 Kotlin'i kendi içerir, `org.jetbrains.kotlin.android` eklenmez.
  - `:core` eklentisi: `org.jetbrains.kotlin.jvm`, `explicitApi()`.
  - `compileSdk { version = release(37) { minorApiLevel = 2 } }` (Compose 1.13 en az 37.1 ister).
  - Depolar sırayla `google()`, `https://maven-central.storage-download.googleapis.com/maven2/` (Google'ın Maven Central kopyası, asıl adres 429 verebiliyor), `mavenCentral()`.
  - Birim testleri: `isIncludeAndroidResources = true`, `robolectric.pixelCopyRenderMode=hardware`, `robolectric.dependency.repo.url` aynı kopya adres.
  - Yazı tipi: npm `geist@1.10.0` içindeki `Geist-Variable.ttf`, lisansı `docs/lisanslar/geist-OFL.txt`.

- [ ] **Adım 2: Başarısız testleri yaz.**

```kotlin
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36])
class MainActivityTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()   // junit4.v2 paketinden
    @Test fun `acilista kipmusic yazar`() { rule.onNodeWithText("kipmusic").assertIsDisplayed() }
    @Test fun `veri buluta yedeklenmez`() { assertEquals(0, rule.activity.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) }
}
class CoreIsPureTest {
    @Test fun `cekirdek android gormez`() {
        assertFailsWith<ClassNotFoundException> { Class.forName("android.content.Context") }
        val sources = File("src/main").walk().filter { it.extension == "kt" }
        assertTrue(sources.none { f -> f.readLines().any { it.startsWith("import android") } })
    }
}
```

- [ ] **Adım 3: Çalıştır.** `./gradlew :core:test :app:testDebugUnitTest` → `MainActivityTest` FAIL (metin yok).
- [ ] **Adım 4: `MainActivity : ComponentActivity` yaz.** `enableEdgeToEdge()`, eylem çubuğu yok (`Theme.Kip`, üst tema `android:Theme.Material.NoActionBar`), siyah zemin, ortada Geist 700 ile "kipmusic". Manifestte `allowBackup="false"`: Android'in otomatik bulut yedeği kapalı, bütün veri telefonda kalır.
- [ ] **Adım 5: Çalıştır.** Aynı komut + `:app:assembleDebug` → PASS, `app/build/outputs/apk/debug/app-debug.apk` oluşur.
- [ ] **Adım 6: `apk.yml` yaz.** Her gönderimde: `actions/checkout@v7`, `actions/setup-java@v6` (temurin 21), `gradle/actions/setup-gradle@v6`, testler, APK, `actions/upload-artifact@v7` (ad `kipmusic-apk`). `KIP_KEYSTORE_BASE64`, `KIP_KEYSTORE_PASSWORD`, `KIP_KEY_ALIAS` sırları varsa `assembleRelease` imzalı çalışır, yoksa `assembleDebug`. `versionCode` = `GITHUB_RUN_NUMBER`, yerelde 1.
- [ ] **Adım 7: `docs/kurulum.md` yaz.** APK'yı indirme ve kurma, `keytool` ile anahtar üretme, sırları GitHub'a ekleme. Uyarı metni: "Anahtar değişirse uygulama güncellenemez, silinip kurulur ve müzikler gider. Gerçek müzik eklemeden önce anahtar kurulur."
- [ ] **Adım 8: Kaydet ve gönder.** `git commit -m "Uygulama iskeleti ve APK derlemesi"`. GitHub'daki derleme yeşil olmalı, APK çıktısı görünmeli.

### Görev 2: Tema ve ortak parçalar

**Dosyalar:** `ui/Theme.kt`, `ui/Parts.kt`, `ui/Icons.kt`, `ui/Cover.kt`, `core/Text.kt`. Test: `ui/ThemeTest.kt`, `ui/PartsTest.kt`, `core/TextTest.kt`, `Shot.kt`

**Arayüzler:** Üretir:

```kotlin
// core
fun timeText(seconds: Long): String
fun contrast(a: Int, b: Int): Double            // 0xRRGGBB
fun textOn(background: Int): Int                // 0x000000 veya 0xFFFFFF
// ui
object Kip { val Bg; val Card; val Card2; val Card3; val Dim; val Edge; val Accent; val Warm; val Yellow }  // Color
val Geist: FontFamily
@Composable fun KipText(text: String, size: TextUnit, weight: Int = 400, color: Color = Color.White, maxLines: Int = 1, modifier: Modifier = Modifier)
@Composable fun Pill(text: String, onClick: () -> Unit, modifier: Modifier, background: Color, icon: ImageVector? = null, selected: Boolean? = null)
@Composable fun IconKey(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier, tint: Color = Color.White)
@Composable fun ScreenTitle(title: String, subtitle: String, onBack: (() -> Unit)?)
@Composable fun SongCover(songId: Long, coverFile: String?, modifier: Modifier)
object KipIcons { val Play; val Pause; val Next; val Previous; val Shuffle; val Repeat; val Heart; val Plus; val File; val Back; val More; val List }
// test
fun ComposeContentTestRule.shot(name: String)   // app/build/shots/<name>.png
```

- [ ] **Adım 1: Başarısız testleri yaz.**

```kotlin
@Test fun `sure yazisi`() {
    assertEquals("0:59", timeText(59)); assertEquals("29:18", timeText(1758)); assertEquals("1:01:01", timeText(3661)); assertEquals("0:00", timeText(-4))
}
@Test fun `yazi rengi okunur`() {
    assertEquals(0x000000, textOn(0x6E97FF)); assertEquals(0xFFFFFF, textOn(0x1D3B73)); assertEquals(21.0, contrast(0, 0xFFFFFF), 0.01)
}
@Test fun `renkler dizayn dosyasiyla ayni`() {   // design/degerler.json, org.json ile okunur
    val ui = JSONObject(File("../design/degerler.json").readText()).getJSONObject("arayuz")
    mapOf("zemin" to Kip.Bg, "kart" to Kip.Card, "kart2" to Kip.Card2, "kart3" to Kip.Card3, "soluk" to Kip.Dim, "kenar" to Kip.Edge, "vurgu" to Kip.Accent, "sicak" to Kip.Warm, "sari" to Kip.Yellow)
        .forEach { (key, color) -> assertEquals(ui.getString(key), "#%06X".format(color.toArgb() and 0xFFFFFF), key) }
}
@Test fun `ortak metinler dizaynla ayni`() {     // design/metinler.json → tr
    mapOf("muzik" to R.string.muzik, "kl" to R.string.kulaklik_tuslari, "play" to R.string.muzigi_cal, "pause" to R.string.muzigi_duraklat, "back" to R.string.geri)
        .forEach { (key, id) -> assertEquals(tr.getString(key), context.getString(id), key) }
}
@Test fun `kucuk simge de 44 dp dokunulur`() { rule.onNodeWithContentDescription("Geri").assertTouchHeightIsEqualTo(44.dp) }
```

- [ ] **Adım 2: Çalıştır.** → FAIL (derlenmez, adlar yok).
- [ ] **Adım 3: Uygula.** Simge yolları `design/prototip/A-Calar.dc.html`, `A-Kutuphane.dc.html`, `A-Ekle.dc.html` içindeki SVG'lerden alınır. Pill yazı rengi `textOn(background)` ile seçilir. Kapak dosyası yoksa `songId % 5` ile çizilir: renkler `#1D3B73/#FFD9C2`, `#8C3F2B/#FFD98A`, `#472A75/#FFB3A7`, `#175C55/#F4E7A1`, `#6B2146/#FFC46B`, daire merkezi `x = 22 + (i*37)%56`, `y = 26 + (i*23)%44` yüzde, yarıçap %24, açı `i*40` derece, `#10131A` %62'den sonra.
- [ ] **Adım 4: Çalıştır.** `./gradlew :core:test :app:testDebugUnitTest` → PASS. `shots/parts.png` bakılarak dizaynla karşılaştırılır.
- [ ] **Adım 5: Kaydet ve gönder.** `git commit -m "Tema, yazı tipi ve ortak parçalar"`

**Aşama 0 tamam:** APK telefona kurulur, siyah zeminde Geist yazı görünür.

---

## Aşama 1

### Görev 3: Çekirdek müzik kuralları

**Dosyalar:** `core/Headset.kt`, `core/Playback.kt`. Test: `core/HeadsetTest.kt`, `core/PlaybackTest.kt`

**Arayüzler:** Üretir:

```kotlin
enum class Press { Single, Double, Triple }
enum class HeadsetAction { PlayPause, Next, Previous, Forward15, Back15, NextList, PreviousList, Favorite }
data class HeadsetMap(val double: HeadsetAction = Next, val triple: HeadsetAction = Previous) {
    fun actionFor(press: Press): HeadsetAction          // Single her zaman PlayPause
    companion object { val DoubleOptions = listOf(Next, Forward15, NextList, Favorite); val TripleOptions = listOf(Previous, Back15, PreviousList, Favorite) }
}
class TapCounter(val windowMs: Long = 400) {
    fun press(atMs: Long): Press?      // üçüncü basışta hemen Triple, öncesinde null
    fun timeout(atMs: Long): Press?    // son basıştan windowMs geçtiyse Single/Double, yoksa null
}
enum class ListRef { All, Favorites }
enum class Repeat { Off, All, One; fun next(): Repeat }  // Off → All → One → Off
fun neighborList(current: ListRef, nonEmpty: List<ListRef>, step: Int): ListRef?   // başka dolu liste yoksa null
data class PlaybackSnapshot(val list: ListRef, val queue: List<Long>, val index: Int, val positionMs: Long, val shuffleOrder: List<Int>?, val repeat: Repeat) {
    fun keepOnly(existing: Set<Long>): PlaybackSnapshot?   // sıra boş kalırsa null
    fun encode(): String
    companion object { fun decode(text: String): PlaybackSnapshot? }   // bozuk metin null
}
```

- [ ] **Adım 1: Başarısız testleri yaz.**

```kotlin
@Test fun `tek cift uclu basis`() {
    val t = TapCounter()
    assertNull(t.press(0)); assertNull(t.timeout(399)); assertEquals(Single, t.timeout(400)); assertNull(t.timeout(900))
    t.press(1000); t.press(1300); assertEquals(Double, t.timeout(1700))
    t.press(2000); t.press(2300); assertEquals(Triple, t.press(2600)); assertNull(t.timeout(3000))
}
@Test fun `tek basis degistirilemez`() { assertEquals(PlayPause, HeadsetMap(Favorite, Favorite).actionFor(Press.Single)) }
@Test fun `liste gecisi basa sarar`() {
    assertEquals(Favorites, neighborList(All, listOf(All, Favorites), 1)); assertEquals(All, neighborList(Favorites, listOf(All, Favorites), 1))
    assertNull(neighborList(All, listOf(All), 1))
}
private val s = PlaybackSnapshot(All, listOf(3, 5, 9, 4), index = 2, positionMs = 84_000, shuffleOrder = listOf(2, 0, 3, 1), repeat = Repeat.All)
@Test fun `silinen sarki siradan cikar kalinan korunur`() =
    assertEquals(PlaybackSnapshot(All, listOf(5, 9, 4), 1, 84_000, listOf(1, 2, 0), Repeat.All), s.keepOnly(setOf(5, 9, 4)))
@Test fun `kalinan sarki silindiyse yerine gecen bastan baslar`() {
    val k = s.keepOnly(setOf(3, 5, 4))!!; assertEquals(4L, k.queue[k.index]); assertEquals(0, k.positionMs)
}
@Test fun `hepsi silindiyse sira yok`() = assertNull(s.keepOnly(emptySet()))
@Test fun `saklanan metin geri okunur`() { assertEquals(s, PlaybackSnapshot.decode(s.encode())); assertNull(PlaybackSnapshot.decode("bozuk;;x")); assertNull(PlaybackSnapshot.decode("")) }
```

- [ ] **Adım 2: Çalıştır.** `./gradlew :core:test` → FAIL (derlenmez).
- [ ] **Adım 3: Uygula.** Silinen kalınan şarkının yerine aynı sıradaki sonraki şarkı geçer, sondaysa ilk şarkı. `shuffleOrder` yeni sıra numaralarına çevrilir.
- [ ] **Adım 4: Çalıştır.** → PASS.
- [ ] **Adım 5: Kaydet ve gönder.** `git commit -m "Kulaklık ve çalma sırası kuralları"`

### Görev 4: Şarkı kaydı ve ayarlar

**Dosyalar:** `data/Song.kt`, `data/KipDatabase.kt`, `data/SongRepository.kt`, `data/KipStore.kt`, `KipApp.kt`, `app/schemas/` (Room şeması depoya girer). Test: `data/SongRepositoryTest.kt`, `data/KipStoreTest.kt`

**Arayüzler:** Tüketir: `PlaybackSnapshot`, `HeadsetMap`. Üretir:

```kotlin
@Entity(tableName = "song", indices = [Index("file", unique = true)])
data class Song(@PrimaryKey(autoGenerate = true) val id: Long = 0, val file: String, val title: String, val artist: String, val durationSec: Long,
    val coverFile: String? = null, val source: String = "file", val sourceUrl: String? = null, val favorite: Boolean = false, val addedAt: Long)
class SongRepository(dao: SongDao, filesDir: File, scope: CoroutineScope, undoMs: Long = 6000) {
    val songs: Flow<List<Song>>                       // ada göre, Türkçe sıra, silinmeyi bekleyenler hariç
    suspend fun list(ref: ListRef): List<Song>
    suspend fun byIds(ids: List<Long>): Map<Long, Song>
    suspend fun byFile(file: String): Song?
    suspend fun add(song: Song): Long
    suspend fun setFavorite(id: Long, on: Boolean)
    fun delete(id: Long)                              // undoMs sonra kayıt, ses ve kapak dosyası silinir
    fun undoDelete(id: Long)
    fun fileOf(song: Song): File                      // filesDir/music/<file>
}
class KipStore(context: Context) {
    val headset: Flow<HeadsetMap>;            suspend fun setHeadset(map: HeadsetMap)
    val snapshot: Flow<PlaybackSnapshot?>;    suspend fun setSnapshot(value: PlaybackSnapshot?)
}
class Graph(context: Context) { val store: KipStore; val songs: SongRepository }   // KipApp.graph
```

- [ ] **Adım 1: Başarısız testleri yaz.** Veritabanı `Room.inMemoryDatabaseBuilder` + `AndroidSQLiteDriver`.

```kotlin
@Test fun `turkce siralanir`() = runTest { add("Deniz", "Çınar", "Can", "Işık", "İz"); assertEquals(listOf("Can", "Çınar", "Deniz", "Işık", "İz"), repo.songs.first().map { it.title }) }
@Test fun `ayni dosya iki kez eklenemez`() = runTest { repo.add(song("a.mp3")); assertFails { repo.add(song("a.mp3")) }; assertEquals(1, repo.songs.first().size) }
@Test fun `silme geri alinir`() = runTest { val id = repo.add(song("a.mp3")); repo.delete(id); assertEquals(0, repo.songs.first().size); advanceTimeBy(5_900); repo.undoDelete(id); advanceTimeBy(9_000); assertEquals(1, repo.songs.first().size); assertTrue(file("a.mp3").exists()) }
@Test fun `sure dolunca dosya da silinir`() = runTest { val id = repo.add(song("a.mp3")); repo.delete(id); advanceTimeBy(6_100); assertFalse(file("a.mp3").exists()); assertNull(repo.byFile("a.mp3")) }
@Test fun `ayar yeniden acilinca durur`() = runTest { KipStore(context).setHeadset(HeadsetMap(double = Forward15)); assertEquals(Forward15, KipStore(context).headset.first().double) }
@Test fun `bozuk ayar varsayilana doner`() = runTest { writeRaw("headsetDouble", "yok_boyle"); assertEquals(HeadsetMap(), store.headset.first()) }
```

- [ ] **Adım 2: Çalıştır.** `./gradlew :app:testDebugUnitTest --tests '*data*'` → FAIL.
- [ ] **Adım 3: Uygula.** Sıralama `Collator.getInstance(Locale("tr"))`. DataStore dosya başına tek nesnedir, `KipStore` aynı süreçte ortak örneği kullanır. Uygulama 6 saniye dolmadan kapanırsa şarkı silinmez.
- [ ] **Adım 4: Çalıştır.** → PASS, `app/schemas/dev.kipmusic.data.KipDatabase/1.json` oluşur.
- [ ] **Adım 5: Kaydet ve gönder.** `git commit -m "Şarkı kaydı ve ayarlar"`

### Görev 5: Telefondan dosya alma

**Dosyalar:** `device/TagReader.kt`, `device/Importer.kt`. Test: `TestFiles.kt`, `device/TagReaderTest.kt`, `device/ImporterTest.kt`

**Arayüzler:** Tüketir: `SongRepository`. Üretir:

```kotlin
data class Tags(val title: String?, val artist: String?, val durationSec: Long, val cover: ByteArray?)
class TagReader(context: Context) { suspend fun read(file: File): Tags? }   // ses değilse null
sealed interface ImportItem { val name: String
    data class Working(override val name: String) : ImportItem
    data class Added(override val name: String, val songId: Long) : ImportItem
    data class Exists(override val name: String) : ImportItem
    data class Failed(override val name: String, val reason: Reason) : ImportItem }
enum class Reason { NotAudio, Unreadable, NoSpace }
class Importer(context: Context, songs: SongRepository, tags: TagReader, scope: CoroutineScope) {
    val items: StateFlow<List<ImportItem>>; fun import(uris: List<Uri>); suspend fun cleanLeftovers() }
// test
fun wav(dir: File, name: String, sec: Int): File
fun mp3(dir: File, name: String, title: String?, artist: String?, cover: ByteArray?): File   // ID3v2.3 + boş kareler
fun junk(dir: File, name: String): File
```

- [ ] **Adım 1: Başarısız testleri yaz.**

```kotlin
@Test fun `mp3 etiketi ve kapagi okunur`() = runTest { val t = reader.read(mp3(dir, "a.mp3", "Uzun Yol", "Deniz Kolektif", byteArrayOf(1, 2, 3, 4)))!!; assertEquals("Uzun Yol", t.title); assertEquals("Deniz Kolektif", t.artist); assertEquals(4, t.cover!!.size); assertEquals(10, t.durationSec) }
@Test fun `ses olmayan dosya null`() = runTest { assertNull(reader.read(junk(dir, "b.mp3"))) }
@Test fun `etiketsiz dosya adiyla gorunur`() = runTest { import(wav(dir, "Kıyı Boyu.wav", 3)); val s = repo.songs.first().single(); assertEquals("Kıyı Boyu", s.title); assertEquals("", s.artist) }
@Test fun `asil dosya silinse de kopya durur`() = runTest { val f = wav(dir, "a.wav", 3); import(f); f.delete(); assertTrue(repo.fileOf(repo.songs.first().single()).exists()) }
@Test fun `ayni icerik baska adla eklenmez`() = runTest { val f = wav(dir, "a.wav", 3); import(f); import(f.copyTo(File(dir, "b.wav"))); assertIs<ImportItem.Exists>(importer.items.value.first()); assertEquals(1, repo.songs.first().size) }
@Test fun `bozuk dosya digerlerini durdurmaz`() = runTest { import(junk(dir, "b.mp3"), wav(dir, "a.wav", 3)); assertEquals(1, repo.songs.first().size); assertEquals(Reason.NotAudio, failed("b.mp3").reason); assertEquals(1, musicDir.listFiles()!!.size) }
@Test fun `yer bitince yarim dosya kalmaz`() = runTest { importWithStreamFailing(IOException(ErrnoException("write", OsConstants.ENOSPC))); assertEquals(Reason.NoSpace, failed("a.wav").reason); assertEquals(0, musicDir.listFiles()!!.size); assertEquals(0, repo.songs.first().size) }
@Test fun `onceki acilistan kalan gecici dosya temizlenir`() = runTest { File(musicDir, "x.tmp").writeText("y"); importer.cleanLeftovers(); assertEquals(0, musicDir.listFiles()!!.size) }
```

- [ ] **Adım 2: Çalıştır.** `--tests '*device.TagReader*' --tests '*device.Importer*'` → FAIL.
- [ ] **Adım 3: Uygula.** `androidx.media3.inspector.MetadataRetriever` parça bilgisini verir, etiketler `MediaMetadata.Builder().populateFromMetadata(...)` ile toplanır. Çalar neyi açabiliyorsa o kabul edilir. Kopya `<uuid>.tmp` olarak yazılırken SHA-256 hesaplanır, sonra `<sha256>.<uzantı>` adını alır, `Song.file` bu addır. Kapak `covers/<sha256>` dosyasıdır. Dosyalar sırayla işlenir. İş uygulama kapsamında çalışır, ekrandan çıkınca sürer.
- [ ] **Adım 4: Çalıştır.** → PASS.
- [ ] **Adım 5: Kaydet ve gönder.** `git commit -m "Telefondan müzik alma"`

### Görev 6: Arka planda çalma

**Dosyalar:** `device/PlayerSetup.kt`, `device/PlaybackService.kt`, `AndroidManifest.xml` (servis, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`). Test: `device/PlayerSetupTest.kt`, `device/PlaybackServiceTest.kt`

**Arayüzler:** Tüketir: `SongRepository`, `KipStore`, `PlaybackSnapshot`. Üretir:

```kotlin
fun buildPlayer(builder: ExoPlayer.Builder): ExoPlayer        // ses odağı, kulaklık çıkınca durma, WAKE_MODE_LOCAL
class SkipBroken(player: Player) : Player.Listener            // hatada sonraki şarkı, art arda mediaItemCount hatada durur
fun Player.takeSnapshot(list: ListRef): PlaybackSnapshot?
suspend fun Player.restore(snapshot: PlaybackSnapshot, songs: SongRepository)      // duraklatılmış hazırlar
class PlaybackService : MediaSessionService() { val restored: Deferred<Unit> }
const val EXTRA_LIST = "kip.list"                             // MediaMetadata.extras içinde ListRef adı
```

- [ ] **Adım 1: Başarısız testleri yaz.** Çalma testleri `TestExoPlayerBuilder`, odak testleri `buildPlayer(ExoPlayer.Builder(context).setClock(FakeClock(true)))` ile.

```kotlin
@Test fun `bozuk dosya atlanir`() { play(wav1, junk, wav2); runUntilEnded(); assertEquals(2, player.currentMediaItemIndex) }
@Test fun `sondaki bozuk dosya tekrarda basa doner`() { player.repeatMode = REPEAT_MODE_ALL; play(wav1, junk); runUntil { player.currentMediaItemIndex == 0 && errors == 1 }; assertTrue(player.playWhenReady) }
@Test fun `hepsi bozuksa durur`() { player.repeatMode = REPEAT_MODE_ALL; play(junk, junk, junk); idle(5_000); assertEquals(3, errors); assertFalse(player.playWhenReady) }
@Test fun `arama gelince susar bitince surer`() { focus(AUDIOFOCUS_LOSS_TRANSIENT); assertEquals(PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS, player.playbackSuppressionReason); focus(AUDIOFOCUS_GAIN); assertEquals(PLAYBACK_SUPPRESSION_REASON_NONE, player.playbackSuppressionReason); assertTrue(player.playWhenReady) }
@Test fun `navigasyon sesinde kisilir durmaz`() { focus(AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK); assertTrue(player.playWhenReady); assertEquals(PLAYBACK_SUPPRESSION_REASON_NONE, player.playbackSuppressionReason) }
@Test fun `kulaklik cikinca durur kendiliginden baslamaz`() { context.sendBroadcast(Intent(ACTION_AUDIO_BECOMING_NOISY)); idle(); assertFalse(player.playWhenReady); focus(AUDIOFOCUS_GAIN); assertFalse(player.playWhenReady) }
@Test fun `kapanip acilinca sira ayni`() = runTest { val before = service.playQueue(listOf(a, b, c), index = 1, positionMs = 84_000, shuffle = true, Repeat.All); service.destroy(); assertEquals(before, startService().snapshot()); assertFalse(player.playWhenReady) }
@Test fun `controller yalniz kimlik gonderir servis dosyayi bulur`() { controller.setMediaItems(listOf(MediaItem.Builder().setMediaId("$idA").build())); idle(); assertEquals(repo.fileOf(a).toUri(), service.player.currentMediaItem!!.localConfiguration!!.uri) }
```

- [ ] **Adım 2: Çalıştır.** `--tests '*PlayerSetup*' --tests '*PlaybackService*'` → FAIL.
- [ ] **Adım 3: Uygula.** `mediaId` = şarkı kimliği. Dosya `MediaSession.Callback.onAddMediaItems` içinde bulunur, listede olmayan kimlik atlanır. Karışık sıra `Timeline.getNextWindowIndex(..., true)` ile okunur, `DefaultShuffleOrder(int[], seed)` ile geri kurulur. Sıra her şarkı değişiminde, duraklamada, karıştırma ve tekrar değişiminde, çalarken 5 saniyede bir ve `onDestroy` öncesinde saklanır. Silinen şarkı sıradan çıkarılır. `setSessionActivity` uygulamayı açar.
- [ ] **Adım 4: Çalıştır.** → PASS.
- [ ] **Adım 5: Kaydet ve gönder.** `git commit -m "Arka planda çalma ve kaldığı yer"`

### Görev 7: Kulaklık tuşları

**Dosyalar:** `device/HeadsetKeys.kt`, `device/KipButtonReceiver.kt`, `PlaybackService.kt` (`onMediaButtonEvent`, `onPlaybackResumption`), `AndroidManifest.xml`. Test: `device/HeadsetKeysTest.kt`, `device/ColdStartTest.kt`

**Arayüzler:** Tüketir: `TapCounter`, `HeadsetMap`, `neighborList`, `KipStore.headset`, `PlaybackService.restored`. Üretir:

```kotlin
class HeadsetKeys(handler: Handler, map: () -> HeadsetMap, perform: (HeadsetAction) -> Unit) { fun onKey(event: KeyEvent): Boolean }   // true: olay tüketildi
class HeadsetActions(player: Player, songs: SongRepository, playList: suspend (ListRef) -> Unit) { suspend fun perform(action: HeadsetAction) }
class KipButtonReceiver : MediaButtonReceiver()    // saklanan sıra yoksa shouldStartForegroundService = false
```

| Gelen tuş | Yapılan |
|---|---|
| `HEADSETHOOK`, `MEDIA_PLAY_PAUSE` | Basış sayılır: tek, çift, üçlü |
| `MEDIA_NEXT` | Çift basış görevi, beklemeden |
| `MEDIA_PREVIOUS` | Üçlü basış görevi, beklemeden |
| `MEDIA_PLAY`, `MEDIA_PAUSE`, `MEDIA_STOP` | Media3'e bırakılır |
| Basılı tutma (`repeatCount > 0`) | Media3'e bırakılır |

- [ ] **Adım 1: Başarısız testleri yaz.**

```kotlin
@Test fun `kablolu uclu basis onceki sarki`() { repeat(3) { tap(KEYCODE_HEADSETHOOK); idle(200) }; assertEquals(listOf(Previous), done) }
@Test fun `tek basis beklemeden sonra calar`() { tap(KEYCODE_HEADSETHOOK); assertEquals(emptyList(), done); idle(400); assertEquals(listOf(PlayPause), done) }
@Test fun `bluetooth sonraki atanan gorevi yapar`() { map = HeadsetMap(double = Forward15); tap(KEYCODE_MEDIA_NEXT); assertEquals(listOf(Forward15), done) }
@Test fun `basili tutma tuketilmez`() { assertFalse(keys.onKey(KeyEvent(0, 0, ACTION_DOWN, KEYCODE_HEADSETHOOK, 1))) }
@Test fun `bildirimdeki sonraki tusu hep sonraki sarki`() { map = HeadsetMap(double = Favorite); controller.seekToNext(); idle(); assertEquals(1, player.currentMediaItemIndex) }
@Test fun `15 sn ileri sarki sonunu asmaz`() = runTest { seekTo(durationMs - 5_000); actions.perform(Forward15); assertEquals(durationMs, player.currentPosition) }
@Test fun `15 sn geri sifirin altina inmez`() = runTest { seekTo(4_000); actions.perform(Back15); assertEquals(0, player.currentPosition) }
@Test fun `favorile acik kapali degisir`() = runTest { actions.perform(Favorite); assertTrue(current().favorite); actions.perform(Favorite); assertFalse(current().favorite) }
@Test fun `tek liste varsa liste degistirme bir sey yapmaz`() = runTest { val before = snapshot(); actions.perform(NextList); assertEquals(before, snapshot()) }
@Test fun `kapaliyken tek basis kalinan sarkiyi calar`() { store(snapshot(index = 1, positionMs = 84_000)); coldPress(KEYCODE_HEADSETHOOK, times = 1); assertEquals(1, player.currentMediaItemIndex); assertTrue(player.playWhenReady) }
@Test fun `kapaliyken cift basis sonrakini calar`() { store(snapshot(index = 0)); coldPress(KEYCODE_HEADSETHOOK, times = 2); assertEquals(1, player.currentMediaItemIndex); assertTrue(player.playWhenReady) }
@Test fun `kutuphane bosken basis servisi baslatmaz`() { store(null); assertFalse(receiver.shouldStart(context)) }
```

- [ ] **Adım 2: Çalıştır.** `--tests '*Headset*' --tests '*ColdStart*'` → FAIL.
- [ ] **Adım 3: Uygula.** Görevler `restored` tamamlanınca çalışır. Servis tuşla başlatıldıysa görevden sonra her durumda `play()` çağrılır: ön plan servisi kısa sürede bildirim göstermezse Android uygulamayı kapatır. `onPlaybackResumption` saklanan sırayı döndürür.
- [ ] **Adım 4: Çalıştır.** → PASS.
- [ ] **Adım 5: Kaydet ve gönder.** `git commit -m "Kulaklık tuşları ve görevleri"`

### Görev 8: Arayüzün çalara bağlanması

**Dosyalar:** `device/PlayerClient.kt`, `KipApp.kt`. Test: `device/PlayerClientTest.kt`

**Arayüzler:** Tüketir: `PlaybackService`, `SongRepository`. Üretir:

```kotlin
data class PlayerUi(val song: Song?, val list: ListRef, val playing: Boolean, val positionMs: Long, val durationMs: Long, val shuffle: Boolean, val repeat: Repeat)
interface PlayerCommands { fun play(list: ListRef, songId: Long); fun toggle(); fun next(); fun previous(); fun seekTo(ms: Long); fun setShuffle(on: Boolean); fun setRepeat(repeat: Repeat); fun toggleFavorite() }
class PlayerClient(context: Context, songs: SongRepository, scope: CoroutineScope) : PlayerCommands { val ui: StateFlow<PlayerUi>; fun connect(); fun release() }
```

- [ ] **Adım 1: Başarısız testleri yaz.**

```kotlin
@Test fun `listeden sarki secilince butun liste siraya girer`() = runTest { client.play(ListRef.All, b.id); idle(); assertEquals(b, client.ui.value.song); assertEquals(3, service.player.mediaItemCount) }
@Test fun `calan sarki yeniden secilince bastan baslamaz`() = runTest { client.play(All, b.id); client.seekTo(9_000); client.play(All, b.id); idle(); assertTrue(client.ui.value.positionMs >= 9_000) }
@Test fun `favori degisince ekran degisir`() = runTest { client.play(All, a.id); client.toggleFavorite(); idle(); assertTrue(client.ui.value.song!!.favorite) }
@Test fun `ekran kapaliyken konum sorulmaz`() { client.release(); idle(3_000); assertEquals(0, positionReads) }
```

- [ ] **Adım 2: Çalıştır.** `--tests '*PlayerClient*'` → FAIL.
- [ ] **Adım 3: Uygula.** `MediaController.Builder(...).buildAsync()`. Durum `Player.Listener.onEvents` ile, konum yalnızca çalarken 500 ms'de bir okunur. Bağlantı `onStart` ile kurulur, `onStop` ile bırakılır. Çalan şarkıya yeniden basmak yalnızca duraklamışsa sürdürür.
- [ ] **Adım 4: Çalıştır.** → PASS.
- [ ] **Adım 5: Kaydet ve gönder.** `git commit -m "Arayüz ve çalar bağlantısı"`

### Görev 9: Müzik ve Müzik ekle ekranları

**Dosyalar:** `ui/Nav.kt`, `ui/LibraryScreen.kt`, `ui/AddScreen.kt`, `MainActivity.kt`. Test: `ui/LibraryScreenTest.kt`, `ui/AddScreenTest.kt`, `ui/NavTest.kt`

**Arayüzler:** Tüketir: `PlayerUi`, `PlayerCommands`, `ImportItem`, `Song`, Görev 2 parçaları. Üretir:

```kotlin
enum class Screen { Library, Add, Player, Headset }
class BackStack { val current: Screen; fun open(screen: Screen); fun back(): Boolean }   // döndürmede korunur, Library'de false
@Composable fun LibraryScreen(songs: List<Song>?, player: PlayerUi, commands: PlayerCommands, onAdd: () -> Unit, onOpenPlayer: () -> Unit, onDelete: (Long) -> Unit, onUndo: (Long) -> Unit, onFavorite: (Long, Boolean) -> Unit)
@Composable fun AddScreen(items: List<ImportItem>, onPick: () -> Unit, onBack: () -> Unit)
```

Metinler: `Müzik`, `%d şarkı, hepsi telefonda`, `Müzik ekle`, boş kütüphane `Henüz müzik yok. Müzik ekle ile telefondaki dosyalar seçilir.`, `Favorile`, `Favoriden çıkar`, `Şarkıyı sil`, `Şarkı silindi`, `Geri al`, `Telefondaki dosyalar`, `Telefondan dosya seç`, `Eklenenler`, `Ekleniyor`, `Hazır`, `Zaten kütüphanede`, `Eklenemedi. Bu bir ses dosyası değil.`, `Eklenemedi. Dosya okunamadı.`, `Eklenemedi. Telefonda yer kalmadı.`

- [ ] **Adım 1: Başarısız testleri yaz.**

```kotlin
@Test fun `sarki satiri ve alt calar gorunur`() { show(songs, playing = a); rule.onNodeWithText("12 şarkı, hepsi telefonda").assertIsDisplayed(); rule.onNodeWithContentDescription("Çaları aç: Sabah Ayazı").performClick(); assertTrue(openedPlayer); rule.shot("Kutuphane") }
@Test fun `kutuphane bosken yol gosterir`() { show(emptyList()); rule.onNodeWithText("Henüz müzik yok.", substring = true).assertIsDisplayed(); rule.onNodeWithContentDescription("Müziği çal").assertDoesNotExist() }
@Test fun `yuklenirken bos yazisi yanip sonmez`() { show(null); rule.onNodeWithText("Henüz müzik yok.", substring = true).assertDoesNotExist() }
@Test fun `uzun ad tek satir sure yerinde`() { show(listOf(song(title = "Ç".repeat(120), artist = ""))); rule.onNodeWithText("3:37").assertIsDisplayed(); rule.shot("KutuphaneUzun") }
@Test fun `silinen sarki geri alinir`() { openMenu(a); click("Şarkıyı sil"); assertEquals(a.id, deleted); click("Geri al"); assertEquals(a.id, undone) }
@Test fun `ekleme sonucu nedeni yazar`() { showAdd(Failed("b.mp3", NotAudio), Added("a.wav", 1)); rule.onNodeWithText("Eklenemedi. Bu bir ses dosyası değil.").assertIsDisplayed(); rule.shot("Ekle") }
@Test fun `geri tusu calardan muzige doner`() { val s = BackStack(); s.open(Screen.Player); assertTrue(s.back()); assertEquals(Screen.Library, s.current); assertFalse(s.back()) }
```

- [ ] **Adım 2: Çalıştır.** `--tests '*ui*'` → FAIL.
- [ ] **Adım 3: Uygula.** Ölçüler `design/prototip/A-Kutuphane.dc.html` ve `A-Ekle.dc.html` değerleridir. Dosya seçici `OpenMultipleDocuments`, türler `audio/*` ve `application/ogg`. Liste `LazyColumn`, kapak Coil ile gösterilen boyutta okunur. Sanatçı boşsa ikinci satır çizilmez.
- [ ] **Adım 4: Çalıştır.** → PASS. `shots/Kutuphane.png` ve `Ekle.png`, `design/ekranlar/` ile yan yana bakılır.
- [ ] **Adım 5: Kaydet ve gönder.** `git commit -m "Müzik ve Müzik ekle ekranları"`

### Görev 10: Çalar ve Kulaklık ekranları

**Dosyalar:** `ui/PlayerScreen.kt`, `ui/HeadsetScreen.kt`, `MainActivity.kt`. Test: `ui/PlayerScreenTest.kt`, `ui/HeadsetScreenTest.kt`

**Arayüzler:** Tüketir: `PlayerUi`, `PlayerCommands`, `HeadsetMap`. Üretir:

```kotlin
@Composable fun PlayerScreen(ui: PlayerUi, commands: PlayerCommands, onLibrary: () -> Unit, onHeadset: () -> Unit)
@Composable fun HeadsetScreen(map: HeadsetMap, onChange: (HeadsetMap) -> Unit, onBack: () -> Unit)
```

Metinler dizayndaki gibidir: `Tek basış`, `Değiştirilemez`, `Oynat veya duraklat`, `Çift basış`, `Kulaklık “sonraki” komutunu gönderir`, `Üçlü basış`, `Kulaklık “önceki” komutunu gönderir`, `Sonraki şarkı`, `15 sn ileri`, `Sonraki liste`, `Favorile`, `Önceki şarkı`, `15 sn geri`, `Önceki liste`, `Bazı kulaklıklar üçlü basışı göndermez.`, `Varsayılana dön`, `Telefon cepteyken ne olacağını seç`. Çalar etiketleri: `Karıştır`, `Tekrarla`, `Şarkı konumu`, `Kütüphaneyi aç, çalan liste: %s`.

- [ ] **Adım 1: Başarısız testleri yaz.**

```kotlin
@Test fun `calar dizayndaki gibi`() { show(a, positionMs = 84_000); rule.onNodeWithText("1:24").assertIsDisplayed(); rule.onNodeWithText("3:37").assertIsDisplayed(); rule.shot("Calar") }
@Test fun `cok uzun ad tuslari kaydirmaz`() { show(a); val y = top("Müziği çal"); show(a.copy(title = "Köprüden Sonra ".repeat(20), artist = "")); assertEquals(y, top("Müziği çal")); rule.shot("CalarUzun") }
@Test fun `bir saati gecen kayit okunur`() { show(a.copy(durationSec = 3661)); rule.onNodeWithText("1:01:01").assertIsDisplayed() }
@Test fun `surukleme birakinca bir kez gider`() { drag("Şarkı konumu"); assertEquals(1, seeks.size) }
@Test fun `tekrar uc durumu soyler`() { click("Tekrarla"); assertEquals(Repeat.All, repeat); rule.onNodeWithContentDescription("Tekrarla").assert(hasStateDescription("Liste")) }
@Test fun `gorev secilir ve varsayilana doner`() { showHeadset(); click("15 sn ileri"); assertEquals(HeadsetMap(double = Forward15), map); click("Varsayılana dön"); assertEquals(HeadsetMap(), map); rule.shot("Kulaklik") }
@Test fun `yazi buyutulunce tasma yok`() { fontScale(2f); showHeadset(); rule.onNodeWithText("Varsayılana dön").performScrollTo().assertIsDisplayed() }
```

- [ ] **Adım 2: Çalıştır.** `--tests '*PlayerScreen*' --tests '*HeadsetScreen*'` → FAIL.
- [ ] **Adım 3: Uygula.** Ölçüler `A-Calar.dc.html` ve `A-Kulaklik.dc.html` değerleridir. Tekrar durumları: Kapalı (soluk), Liste (vurgu), Şarkı (vurgu ve küçük `1`). İki ekran da dar ve büyük yazıda dikey kayar. Çalar yatay çevrilince kaydırılabilir kalır.
- [ ] **Adım 4: Çalıştır.** Bütün testler: `./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug` → PASS. Üç görüntü dizaynla karşılaştırılır.
- [ ] **Adım 5: Kaydet ve gönder.** `git commit -m "Çalar ve Kulaklık ekranları"`

### Görev 11: Gerçek telefonda deneme

**Dosyalar:** `docs/denemeler/asama-1.md`, yol haritası (Aşama 0 ve 1 işareti)

- [ ] **Adım 1:** Son gönderimin APK'sı GitHub'dan indirilir ve kurulur (`docs/kurulum.md`).
- [ ] **Adım 2:** Kullanıcı aşağıdaki satırları dener. Sonuç, telefon modeli ve kulaklık adıyla yazılır.

| Ürün belgesi | Deneme | Beklenen |
|---|---|---|
| 1 | Dosya eklenir, asıl dosya silinir | Şarkı çalar |
| 4 | Ekran kapalı 60 dakika | Kesinti yok |
| 5 | Cepteyken kulaklıkla duraklat, sonraki, önceki | Üçü de çalışır |
| 6 | Çift basışa "15 sn ileri" atanır, uygulama kapatılıp açılır | Görev korunur |
| 22 | Uzun adlı şarkı | Çalarda ve listede okunur |
| Ek | Arama, alarm, navigasyon sesi | Müzik durur veya kısılır, sonra sürer |
| Ek | Kulaklık çıkarılır | Müzik durur, kendiliğinden başlamaz |
| Ek | Uygulama kapalıyken kulaklık tuşu | Kalınan şarkı başlar |

- [ ] **Adım 3:** Bulunan her hata önce başarısız testle yazılır, sonra düzeltilir.
- [ ] **Adım 4:** `git commit -m "Aşama 1 telefon denemesi"`. Aşama 2 planı bundan sonra yazılır.
