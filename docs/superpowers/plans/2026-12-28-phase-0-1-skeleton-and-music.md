# Phases 0 and 1: Skeleton and Music, implementation plan

> **For the implementer:** REQUIRED SUB-SKILL: This plan is carried out task by task with superpowers:subagent-driven-development or superpowers:executing-plans. Steps are tracked with `- [ ]` boxes.

**Goal:** The first installable kipmusic version: it takes in songs from the phone, plays with the screen off and is controlled from the headset.

**Architecture:** `:core` is a pure Kotlin module and cannot see Android classes. `:app` has three packages: `data` (storage), `device` (sound, files, headset), `ui` (Compose). Music lives in `PlaybackService`. The interface reaches it only through `PlayerClient`.

**Technology:** Kotlin 2.5.0, Jetpack Compose (BOM 2026.12.00), Media3 1.11.2, Room 3.0.3, DataStore 1.3.0, Coil 3.7.0, Robolectric 4.18.1, Gradle 9.9.4, AGP 9.5.3.

**Sources:** [Roadmap](2026-12-28-kipmusic-roadmap.md), [product document](../specs/2026-12-28-kipmusic-design.md), [design](../../../design/README.md).

## General rules

- Package and application id `dev.kipmusic`. Lowest Android 10 (`minSdk 29`), `targetSdk 36`, `compileSdk 37.2`, JDK 21.
- `android.*` and `androidx.*` may not be used in `:core`.
- Background `#000000`, typeface Geist (400, 500, 600, 700). Colours match `design/values.json`, a test checks this.
- Screen texts are only in `app/src/main/res/values/strings.xml` and match the wording of the design.
- Touch targets are at least 44 dp. Text contrast is at least 4.5:1.
- The user's music is deleted only when the user asks. The signing key does not enter the repository.
- First a failing test, then code. Every task ends with its own commit and is pushed.
- Sound, location and notifications are also tried on a real phone. A Robolectric result does not count as "works on the phone".

## Review focus

The five most likely problems that the documents do not mention. Each is pinned by a test in the task that owns it.

1. A headset button is pressed while the app is closed → the last song starts; with an empty library nothing happens and nothing crashes (Task 7).
2. The queue holds a broken or deleted file → it is skipped; if all are broken playback stops, no endless loop (Task 6).
3. An import is cut off or storage fills up → no half file or ghost song stays, the reason is shown (Task 5).
4. A song in the saved queue is gone → the queue is built without it, the current song is kept (Task 3).
5. The song name is very long, the artist is empty → it is shortened on one line, buttons do not move, no empty line shows (Tasks 9, 10).

## Temporary differences from the design

These parts really belong to later phases. They are not shown half finished now.

| Screen | Now | Final form |
|---|---|---|
| All screens | Full screen black panel | Phone in the hand and scene, phases 4-5 |
| Library | Songs only | Albums, moods and tags, phase 9 |
| Add music | Only files from the phone | YouTube field, phase 2 |
| Player | "Headphone buttons" in place of "Start run" | Run button in phase 3, headphone settings in the menu in phase 5 |
| Lists | "All songs" and "Favorites" | Albums and moods are added, phase 9 |

Two additions that are not in the design: "Favorite" and "Delete song" in the `···` menu of a song. Deleting can be undone for 6 seconds (`durationMs.undo`).

## File structure

```text
settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/libs.versions.toml, gradlew
.github/workflows/apk.yml            test + APK
core/src/main/kotlin/dev/kipmusic/core/
  Text.kt                            time text, text colour
  Headset.kt                         press counter, action map
  Playback.kt                        list, repeat, saved queue
app/src/main/kotlin/dev/kipmusic/
  KipApp.kt                          the only place that builds objects (Graph)
  MainActivity.kt
  data/Song.kt, KipDatabase.kt       tables, queries
  data/SongRepository.kt             sorting, favourites, delete with undo
  data/KipStore.kt                   DataStore: queue and headset settings
  device/TagReader.kt                title, artist, length, cover
  device/Importer.kt                 copying and adding
  device/PlayerSetup.kt              ExoPlayer setup, skipping broken files
  device/PlaybackService.kt          background service, saving the queue
  device/HeadsetKeys.kt              key event → action
  device/KipButtonReceiver.kt        headset while closed
  device/PlayerClient.kt             state and commands seen by the interface
  ui/Theme.kt, Parts.kt, Icons.kt, Cover.kt, Nav.kt
  ui/LibraryScreen.kt, AddScreen.kt, PlayerScreen.kt, HeadsetScreen.kt
app/src/test/kotlin/dev/kipmusic/    same packages, shared helpers TestFiles.kt and Shot.kt
```

---

## Phase 0

### Task 1: An empty app that installs

**Files:** Gradle files, `.gitignore`, `.github/workflows/apk.yml`, `core/build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `MainActivity.kt`, `res/font/geist.ttf`, `res/values/strings.xml`, `docs/install.md`. Test: `MainActivityTest.kt`, `core/.../CoreIsPureTest.kt`

**Interfaces:** Produces: the `:core` and `:app` modules, `R.font.geist`, the command `./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug`.

- [ ] **Step 1: Set up the Gradle skeleton.** Versions (built together in a trial project on 28 December 2026):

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

  - Plugins of `:app`: `com.android.application`, `org.jetbrains.kotlin.plugin.compose`, `com.google.devtools.ksp`, `androidx.room3`. AGP 9 contains Kotlin itself, `org.jetbrains.kotlin.android` is not added.
  - Plugin of `:core`: `org.jetbrains.kotlin.jvm`, `explicitApi()`.
  - `compileSdk { version = release(37) { minorApiLevel = 2 } }` (Compose 1.13 needs at least 37.1).
  - Repositories in this order: `google()`, `https://maven-central.storage-download.googleapis.com/maven2/` (Google's copy of Maven Central, the main address can answer 429), `mavenCentral()`.
  - Unit tests: `isIncludeAndroidResources = true`, `robolectric.pixelCopyRenderMode=hardware`, `robolectric.dependency.repo.url` set to the same copy.
  - Typeface: `Geist-Variable.ttf` from npm `geist@1.10.0`, its license in `docs/licenses/geist-OFL.txt`.

- [ ] **Step 2: Write the failing tests.**

```kotlin
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36])
class MainActivityTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()   // from the junit4.v2 package
    @Test fun `kipmusic shows on start`() { rule.onNodeWithText("kipmusic").assertIsDisplayed() }
    @Test fun `data is not backed up to the cloud`() { assertEquals(0, rule.activity.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) }
}
class CoreIsPureTest {
    @Test fun `core does not see android`() {
        assertFailsWith<ClassNotFoundException> { Class.forName("android.content.Context") }
        val sources = File("src/main").walk().filter { it.extension == "kt" }
        assertTrue(sources.none { f -> f.readLines().any { it.startsWith("import android") } })
    }
}
```

- [ ] **Step 3: Run.** `./gradlew :core:test :app:testDebugUnitTest` → `MainActivityTest` FAIL (no text).
- [ ] **Step 4: Write `MainActivity : ComponentActivity`.** `enableEdgeToEdge()`, no action bar (`Theme.Kip`, parent `android:Theme.Material.NoActionBar`), black background, "kipmusic" in Geist 700 in the middle. `allowBackup="false"` in the manifest: Android's automatic cloud backup is off, all data stays on the phone.
- [ ] **Step 5: Run.** The same command + `:app:assembleDebug` → PASS, `app/build/outputs/apk/debug/app-debug.apk` is created.
- [ ] **Step 6: Write `apk.yml`.** On every push: `actions/checkout@v7`, `actions/setup-java@v6` (temurin 21), `gradle/actions/setup-gradle@v6`, tests, APK, `actions/upload-artifact@v7` (name `kipmusic-apk`). With the secrets `KIP_KEYSTORE_BASE64`, `KIP_KEYSTORE_PASSWORD`, `KIP_KEY_ALIAS` a signed `assembleRelease` runs, otherwise `assembleDebug`. `versionCode` = `GITHUB_RUN_NUMBER`, 1 locally.
- [ ] **Step 7: Write `docs/install.md`.** Downloading and installing the APK, creating a key with `keytool`, adding the secrets to GitHub. Warning text: "If the key changes, the app cannot be updated; it has to be deleted and reinstalled and the music is lost. Set up the key before adding real music."
- [ ] **Step 8: Commit and push.** `git commit -m "App skeleton and APK build"`. The build on GitHub must be green and the APK must show as output.

### Task 2: Theme and shared parts

**Files:** `ui/Theme.kt`, `ui/Parts.kt`, `ui/Icons.kt`, `ui/Cover.kt`, `core/Text.kt`. Test: `ui/ThemeTest.kt`, `ui/PartsTest.kt`, `core/TextTest.kt`, `Shot.kt`

**Interfaces:** Produces:

```kotlin
// core
fun timeText(seconds: Long): String
fun contrast(a: Int, b: Int): Double            // 0xRRGGBB
fun textOn(background: Int): Int                // 0x000000 or 0xFFFFFF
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

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun `time text`() {
    assertEquals("0:59", timeText(59)); assertEquals("29:18", timeText(1758)); assertEquals("1:01:01", timeText(3661)); assertEquals("0:00", timeText(-4))
}
@Test fun `text colour is readable`() {
    assertEquals(0x000000, textOn(0x6E97FF)); assertEquals(0xFFFFFF, textOn(0x1D3B73)); assertEquals(21.0, contrast(0, 0xFFFFFF), 0.01)
}
@Test fun `colours match the design file`() {   // design/values.json, read with org.json
    val ui = JSONObject(File("../design/values.json").readText()).getJSONObject("interface")
    mapOf("background" to Kip.Bg, "card" to Kip.Card, "card2" to Kip.Card2, "card3" to Kip.Card3, "dim" to Kip.Dim, "edge" to Kip.Edge, "accent" to Kip.Accent, "warm" to Kip.Warm, "yellow" to Kip.Yellow)
        .forEach { (key, color) -> assertEquals(ui.getString(key), "#%06X".format(color.toArgb() and 0xFFFFFF), key) }
}
@Test fun `shared texts match the design`() {     // design/texts.json → en
    mapOf("music" to R.string.music, "kl" to R.string.headset_buttons, "play" to R.string.play_music, "pause" to R.string.pause_music, "back" to R.string.back)
        .forEach { (key, id) -> assertEquals(en.getString(key), context.getString(id), key) }
}
@Test fun `a small icon has a 44 dp touch target`() { rule.onNodeWithContentDescription("Back").assertTouchHeightIsEqualTo(44.dp) }
```

- [ ] **Step 2: Run.** → FAIL (does not compile, the names are missing).
- [ ] **Step 3: Implement.** Icon paths come from the SVGs in `design/prototype/A-Player.dc.html`, `A-Library.dc.html`, `A-Add.dc.html`. The text colour of Pill is picked with `textOn(background)`. Without a cover file one is drawn with `songId % 5`: colours `#1D3B73/#FFD9C2`, `#8C3F2B/#FFD98A`, `#472A75/#FFB3A7`, `#175C55/#F4E7A1`, `#6B2146/#FFC46B`, circle centre `x = 22 + (i*37)%56`, `y = 26 + (i*23)%44` percent, radius 24%, angle `i*40` degrees, `#10131A` after 62%.
- [ ] **Step 4: Run.** `./gradlew :core:test :app:testDebugUnitTest` → PASS. `shots/parts.png` is compared with the design by eye.
- [ ] **Step 5: Commit and push.** `git commit -m "Theme, typeface and shared parts"`

**Phase 0 done:** The APK installs on the phone, Geist text shows on black.

---

## Phase 1

### Task 3: Core music rules

**Files:** `core/Headset.kt`, `core/Playback.kt`. Test: `core/HeadsetTest.kt`, `core/PlaybackTest.kt`

**Interfaces:** Produces:

```kotlin
enum class Press { Single, Double, Triple }
enum class HeadsetAction { PlayPause, Next, Previous, Forward15, Back15, NextList, PreviousList, Favorite }
data class HeadsetMap(val double: HeadsetAction = Next, val triple: HeadsetAction = Previous) {
    fun actionFor(press: Press): HeadsetAction          // Single is always PlayPause
    companion object { val DoubleOptions = listOf(Next, Forward15, NextList, Favorite); val TripleOptions = listOf(Previous, Back15, PreviousList, Favorite) }
}
class TapCounter(val windowMs: Long = 400) {
    fun press(atMs: Long): Press?      // Triple at once on the third press, null before
    fun timeout(atMs: Long): Press?    // Single/Double once windowMs passed since the last press, otherwise null
}
enum class ListRef { All, Favorites }
enum class Repeat { Off, All, One; fun next(): Repeat }  // Off → All → One → Off
fun neighborList(current: ListRef, nonEmpty: List<ListRef>, step: Int): ListRef?   // null without another non-empty list
data class PlaybackSnapshot(val list: ListRef, val queue: List<Long>, val index: Int, val positionMs: Long, val shuffleOrder: List<Int>?, val repeat: Repeat) {
    fun keepOnly(existing: Set<Long>): PlaybackSnapshot?   // null when the queue ends up empty
    fun encode(): String
    companion object { fun decode(text: String): PlaybackSnapshot? }   // broken text gives null
}
```

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun `single double and triple press`() {
    val t = TapCounter()
    assertNull(t.press(0)); assertNull(t.timeout(399)); assertEquals(Single, t.timeout(400)); assertNull(t.timeout(900))
    t.press(1000); t.press(1300); assertEquals(Double, t.timeout(1700))
    t.press(2000); t.press(2300); assertEquals(Triple, t.press(2600)); assertNull(t.timeout(3000))
}
@Test fun `single press cannot be changed`() { assertEquals(PlayPause, HeadsetMap(Favorite, Favorite).actionFor(Press.Single)) }
@Test fun `changing lists wraps around`() {
    assertEquals(Favorites, neighborList(All, listOf(All, Favorites), 1)); assertEquals(All, neighborList(Favorites, listOf(All, Favorites), 1))
    assertNull(neighborList(All, listOf(All), 1))
}
private val s = PlaybackSnapshot(All, listOf(3, 5, 9, 4), index = 2, positionMs = 84_000, shuffleOrder = listOf(2, 0, 3, 1), repeat = Repeat.All)
@Test fun `a deleted song leaves the queue the current one stays`() =
    assertEquals(PlaybackSnapshot(All, listOf(5, 9, 4), 1, 84_000, listOf(1, 2, 0), Repeat.All), s.keepOnly(setOf(5, 9, 4)))
@Test fun `when the current song was deleted its replacement starts from the beginning`() {
    val k = s.keepOnly(setOf(3, 5, 4))!!; assertEquals(4L, k.queue[k.index]); assertEquals(0, k.positionMs)
}
@Test fun `no queue when all are deleted`() = assertNull(s.keepOnly(emptySet()))
@Test fun `saved text is read back`() { assertEquals(s, PlaybackSnapshot.decode(s.encode())); assertNull(PlaybackSnapshot.decode("broken;;x")); assertNull(PlaybackSnapshot.decode("")) }
```

- [ ] **Step 2: Run.** `./gradlew :core:test` → FAIL (does not compile).
- [ ] **Step 3: Implement.** When the current song is deleted, the next song in the queue takes its place, or the first one if it was last. `shuffleOrder` is translated to the new positions.
- [ ] **Step 4: Run.** → PASS.
- [ ] **Step 5: Commit and push.** `git commit -m "Headset and queue rules"`

### Task 4: Song records and settings

**Files:** `data/Song.kt`, `data/KipDatabase.kt`, `data/SongRepository.kt`, `data/KipStore.kt`, `KipApp.kt`, `app/schemas/` (the Room schema goes into the repository). Test: `data/SongRepositoryTest.kt`, `data/KipStoreTest.kt`

**Interfaces:** Consumes: `PlaybackSnapshot`, `HeadsetMap`. Produces:

```kotlin
@Entity(tableName = "song", indices = [Index("file", unique = true)])
data class Song(@PrimaryKey(autoGenerate = true) val id: Long = 0, val file: String, val title: String, val artist: String, val durationSec: Long,
    val coverFile: String? = null, val source: String = "file", val sourceUrl: String? = null, val favorite: Boolean = false, val addedAt: Long)
class SongRepository(dao: SongDao, filesDir: File, scope: CoroutineScope, undoMs: Long = 6000) {
    val songs: Flow<List<Song>>                       // by title, Turkish order, without those waiting to be deleted
    suspend fun list(ref: ListRef): List<Song>
    suspend fun byIds(ids: List<Long>): Map<Long, Song>
    suspend fun byFile(file: String): Song?
    suspend fun add(song: Song): Long
    suspend fun setFavorite(id: Long, on: Boolean)
    fun delete(id: Long)                              // after undoMs the record, audio and cover file are deleted
    fun undoDelete(id: Long)
    fun fileOf(song: Song): File                      // filesDir/music/<file>
}
class KipStore(context: Context) {
    val headset: Flow<HeadsetMap>;            suspend fun setHeadset(map: HeadsetMap)
    val snapshot: Flow<PlaybackSnapshot?>;    suspend fun setSnapshot(value: PlaybackSnapshot?)
}
class Graph(context: Context) { val store: KipStore; val songs: SongRepository }   // KipApp.graph
```

- [ ] **Step 1: Write the failing tests.** Database: `Room.inMemoryDatabaseBuilder` + `AndroidSQLiteDriver`.

```kotlin
@Test fun `sorted by turkish rules`() = runTest { add("Deniz", "Çınar", "Can", "Işık", "İz"); assertEquals(listOf("Can", "Çınar", "Deniz", "Işık", "İz"), repo.songs.first().map { it.title }) }
@Test fun `the same file cannot be added twice`() = runTest { repo.add(song("a.mp3")); assertFails { repo.add(song("a.mp3")) }; assertEquals(1, repo.songs.first().size) }
@Test fun `delete can be undone`() = runTest { val id = repo.add(song("a.mp3")); repo.delete(id); assertEquals(0, repo.songs.first().size); advanceTimeBy(5_900); repo.undoDelete(id); advanceTimeBy(9_000); assertEquals(1, repo.songs.first().size); assertTrue(file("a.mp3").exists()) }
@Test fun `the file is deleted when time is up`() = runTest { val id = repo.add(song("a.mp3")); repo.delete(id); advanceTimeBy(6_100); assertFalse(file("a.mp3").exists()); assertNull(repo.byFile("a.mp3")) }
@Test fun `settings survive reopening`() = runTest { KipStore(context).setHeadset(HeadsetMap(double = Forward15)); assertEquals(Forward15, KipStore(context).headset.first().double) }
@Test fun `broken settings fall back to default`() = runTest { writeRaw("headsetDouble", "no_such_action"); assertEquals(HeadsetMap(), store.headset.first()) }
```

- [ ] **Step 2: Run.** `./gradlew :app:testDebugUnitTest --tests '*data*'` → FAIL.
- [ ] **Step 3: Implement.** Sorting uses `Collator.getInstance(Locale("tr"))`. DataStore allows one object per file, so `KipStore` shares one instance in the process. If the app closes before the 6 seconds are over, the song is not deleted.
- [ ] **Step 4: Run.** → PASS, `app/schemas/dev.kipmusic.data.KipDatabase/1.json` is created.
- [ ] **Step 5: Commit and push.** `git commit -m "Song records and settings"`

### Task 5: Taking files from the phone

**Files:** `device/TagReader.kt`, `device/Importer.kt`. Test: `TestFiles.kt`, `device/TagReaderTest.kt`, `device/ImporterTest.kt`

**Interfaces:** Consumes: `SongRepository`. Produces:

```kotlin
data class Tags(val title: String?, val artist: String?, val durationSec: Long, val cover: ByteArray?)
class TagReader(context: Context) { suspend fun read(file: File): Tags? }   // null when it is not audio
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
fun mp3(dir: File, name: String, title: String?, artist: String?, cover: ByteArray?): File   // ID3v2.3 + empty frames
fun junk(dir: File, name: String): File
```

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun `mp3 tag and cover are read`() = runTest { val t = reader.read(mp3(dir, "a.mp3", "Long Road", "Sea Collective", byteArrayOf(1, 2, 3, 4)))!!; assertEquals("Long Road", t.title); assertEquals("Sea Collective", t.artist); assertEquals(4, t.cover!!.size); assertEquals(10, t.durationSec) }
@Test fun `a file without audio gives null`() = runTest { assertNull(reader.read(junk(dir, "b.mp3"))) }
@Test fun `an untagged file shows its name`() = runTest { import(wav(dir, "Along the Shore.wav", 3)); val s = repo.songs.first().single(); assertEquals("Along the Shore", s.title); assertEquals("", s.artist) }
@Test fun `the copy stays when the original is deleted`() = runTest { val f = wav(dir, "a.wav", 3); import(f); f.delete(); assertTrue(repo.fileOf(repo.songs.first().single()).exists()) }
@Test fun `the same content is not added under another name`() = runTest { val f = wav(dir, "a.wav", 3); import(f); import(f.copyTo(File(dir, "b.wav"))); assertIs<ImportItem.Exists>(importer.items.value.first()); assertEquals(1, repo.songs.first().size) }
@Test fun `a broken file does not stop the others`() = runTest { import(junk(dir, "b.mp3"), wav(dir, "a.wav", 3)); assertEquals(1, repo.songs.first().size); assertEquals(Reason.NotAudio, failed("b.mp3").reason); assertEquals(1, musicDir.listFiles()!!.size) }
@Test fun `no half file stays when storage is full`() = runTest { importWithStreamFailing(IOException(ErrnoException("write", OsConstants.ENOSPC))); assertEquals(Reason.NoSpace, failed("a.wav").reason); assertEquals(0, musicDir.listFiles()!!.size); assertEquals(0, repo.songs.first().size) }
@Test fun `temporary files from the last start are cleaned`() = runTest { File(musicDir, "x.tmp").writeText("y"); importer.cleanLeftovers(); assertEquals(0, musicDir.listFiles()!!.size) }
```

- [ ] **Step 2: Run.** `--tests '*device.TagReader*' --tests '*device.Importer*'` → FAIL.
- [ ] **Step 3: Implement.** `androidx.media3.inspector.MetadataRetriever` gives the track information, tags are collected with `MediaMetadata.Builder().populateFromMetadata(...)`. Whatever the player can open is accepted. While the copy is written as `<uuid>.tmp` its SHA-256 is computed, then it is renamed to `<sha256>.<extension>`; `Song.file` is this name. The cover is the file `covers/<sha256>`. Files are handled one by one. The work runs in the scope of the app and goes on after leaving the screen.
- [ ] **Step 4: Run.** → PASS.
- [ ] **Step 5: Commit and push.** `git commit -m "Import music from the phone"`

### Task 6: Playing in the background

**Files:** `device/PlayerSetup.kt`, `device/PlaybackService.kt`, `AndroidManifest.xml` (service, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`). Test: `device/PlayerSetupTest.kt`, `device/PlaybackServiceTest.kt`

**Interfaces:** Consumes: `SongRepository`, `KipStore`, `PlaybackSnapshot`. Produces:

```kotlin
fun buildPlayer(builder: ExoPlayer.Builder): ExoPlayer        // audio focus, stop on unplug, WAKE_MODE_LOCAL
class SkipBroken(player: Player) : Player.Listener            // next song on an error, stops after mediaItemCount errors in a row
fun Player.takeSnapshot(list: ListRef): PlaybackSnapshot?
suspend fun Player.restore(snapshot: PlaybackSnapshot, songs: SongRepository)      // prepares it paused
class PlaybackService : MediaSessionService() { val restored: Deferred<Unit> }
const val EXTRA_LIST = "kip.list"                             // ListRef name in MediaMetadata.extras
```

- [ ] **Step 1: Write the failing tests.** Playing tests use `TestExoPlayerBuilder`, focus tests use `buildPlayer(ExoPlayer.Builder(context).setClock(FakeClock(true)))`.

```kotlin
@Test fun `a broken file is skipped`() { play(wav1, junk, wav2); runUntilEnded(); assertEquals(2, player.currentMediaItemIndex) }
@Test fun `a broken last file goes back to the start on repeat`() { player.repeatMode = REPEAT_MODE_ALL; play(wav1, junk); runUntil { player.currentMediaItemIndex == 0 && errors == 1 }; assertTrue(player.playWhenReady) }
@Test fun `stops when all are broken`() { player.repeatMode = REPEAT_MODE_ALL; play(junk, junk, junk); idle(5_000); assertEquals(3, errors); assertFalse(player.playWhenReady) }
@Test fun `silent during a call and goes on after it`() { focus(AUDIOFOCUS_LOSS_TRANSIENT); assertEquals(PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS, player.playbackSuppressionReason); focus(AUDIOFOCUS_GAIN); assertEquals(PLAYBACK_SUPPRESSION_REASON_NONE, player.playbackSuppressionReason); assertTrue(player.playWhenReady) }
@Test fun `gets quieter for navigation but does not stop`() { focus(AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK); assertTrue(player.playWhenReady); assertEquals(PLAYBACK_SUPPRESSION_REASON_NONE, player.playbackSuppressionReason) }
@Test fun `stops on unplug and does not start by itself`() { context.sendBroadcast(Intent(ACTION_AUDIO_BECOMING_NOISY)); idle(); assertFalse(player.playWhenReady); focus(AUDIOFOCUS_GAIN); assertFalse(player.playWhenReady) }
@Test fun `the queue is the same after a restart`() = runTest { val before = service.playQueue(listOf(a, b, c), index = 1, positionMs = 84_000, shuffle = true, Repeat.All); service.destroy(); assertEquals(before, startService().snapshot()); assertFalse(player.playWhenReady) }
@Test fun `the controller sends only the id and the service finds the file`() { controller.setMediaItems(listOf(MediaItem.Builder().setMediaId("$idA").build())); idle(); assertEquals(repo.fileOf(a).toUri(), service.player.currentMediaItem!!.localConfiguration!!.uri) }
```

- [ ] **Step 2: Run.** `--tests '*PlayerSetup*' --tests '*PlaybackService*'` → FAIL.
- [ ] **Step 3: Implement.** `mediaId` = song id. The file is found in `MediaSession.Callback.onAddMediaItems`, an id that is not in the list is skipped. The shuffled order is read with `Timeline.getNextWindowIndex(..., true)` and rebuilt with `DefaultShuffleOrder(int[], seed)`. The queue is saved at every song change, on pause, when shuffle or repeat changes, every 5 seconds while playing and before `onDestroy`. A deleted song leaves the queue. `setSessionActivity` opens the app.
- [ ] **Step 4: Run.** → PASS.
- [ ] **Step 5: Commit and push.** `git commit -m "Background playback and last position"`

### Task 7: Headset buttons

**Files:** `device/HeadsetKeys.kt`, `device/KipButtonReceiver.kt`, `PlaybackService.kt` (`onMediaButtonEvent`, `onPlaybackResumption`), `AndroidManifest.xml`. Test: `device/HeadsetKeysTest.kt`, `device/ColdStartTest.kt`

**Interfaces:** Consumes: `TapCounter`, `HeadsetMap`, `neighborList`, `KipStore.headset`, `PlaybackService.restored`. Produces:

```kotlin
class HeadsetKeys(handler: Handler, map: () -> HeadsetMap, perform: (HeadsetAction) -> Unit) { fun onKey(event: KeyEvent): Boolean }   // true: the event was used
class HeadsetActions(player: Player, songs: SongRepository, playList: suspend (ListRef) -> Unit) { suspend fun perform(action: HeadsetAction) }
class KipButtonReceiver : MediaButtonReceiver()    // without a saved queue shouldStartForegroundService = false
```

| Key received | What happens |
|---|---|
| `HEADSETHOOK`, `MEDIA_PLAY_PAUSE` | Presses are counted: single, double, triple |
| `MEDIA_NEXT` | Double press action, without waiting |
| `MEDIA_PREVIOUS` | Triple press action, without waiting |
| `MEDIA_PLAY`, `MEDIA_PAUSE`, `MEDIA_STOP` | Left to Media3 |
| Long press (`repeatCount > 0`) | Left to Media3 |

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun `wired triple press goes to the previous song`() { repeat(3) { tap(KEYCODE_HEADSETHOOK); idle(200) }; assertEquals(listOf(Previous), done) }
@Test fun `single press plays after the wait`() { tap(KEYCODE_HEADSETHOOK); assertEquals(emptyList(), done); idle(400); assertEquals(listOf(PlayPause), done) }
@Test fun `bluetooth next does the assigned action`() { map = HeadsetMap(double = Forward15); tap(KEYCODE_MEDIA_NEXT); assertEquals(listOf(Forward15), done) }
@Test fun `a long press is not used`() { assertFalse(keys.onKey(KeyEvent(0, 0, ACTION_DOWN, KEYCODE_HEADSETHOOK, 1))) }
@Test fun `next in the notification is always the next song`() { map = HeadsetMap(double = Favorite); controller.seekToNext(); idle(); assertEquals(1, player.currentMediaItemIndex) }
@Test fun `15 s forward does not pass the end`() = runTest { seekTo(durationMs - 5_000); actions.perform(Forward15); assertEquals(durationMs, player.currentPosition) }
@Test fun `15 s back does not go below zero`() = runTest { seekTo(4_000); actions.perform(Back15); assertEquals(0, player.currentPosition) }
@Test fun `favourite switches on and off`() = runTest { actions.perform(Favorite); assertTrue(current().favorite); actions.perform(Favorite); assertFalse(current().favorite) }
@Test fun `changing lists does nothing with one list`() = runTest { val before = snapshot(); actions.perform(NextList); assertEquals(before, snapshot()) }
@Test fun `single press while closed plays the last song`() { store(snapshot(index = 1, positionMs = 84_000)); coldPress(KEYCODE_HEADSETHOOK, times = 1); assertEquals(1, player.currentMediaItemIndex); assertTrue(player.playWhenReady) }
@Test fun `double press while closed plays the next one`() { store(snapshot(index = 0)); coldPress(KEYCODE_HEADSETHOOK, times = 2); assertEquals(1, player.currentMediaItemIndex); assertTrue(player.playWhenReady) }
@Test fun `a press with an empty library does not start the service`() { store(null); assertFalse(receiver.shouldStart(context)) }
```

- [ ] **Step 2: Run.** `--tests '*Headset*' --tests '*ColdStart*'` → FAIL.
- [ ] **Step 3: Implement.** Actions run once `restored` is complete. If the service was started by a button, `play()` is called after the action in every case: Android closes the app when a foreground service does not show a notification soon. `onPlaybackResumption` returns the saved queue.
- [ ] **Step 4: Run.** → PASS.
- [ ] **Step 5: Commit and push.** `git commit -m "Headset buttons and actions"`

### Task 8: Connecting the interface to the player

**Files:** `device/PlayerClient.kt`, `KipApp.kt`. Test: `device/PlayerClientTest.kt`

**Interfaces:** Consumes: `PlaybackService`, `SongRepository`. Produces:

```kotlin
data class PlayerUi(val song: Song?, val list: ListRef, val playing: Boolean, val positionMs: Long, val durationMs: Long, val shuffle: Boolean, val repeat: Repeat)
interface PlayerCommands { fun play(list: ListRef, songId: Long); fun toggle(); fun next(); fun previous(); fun seekTo(ms: Long); fun setShuffle(on: Boolean); fun setRepeat(repeat: Repeat); fun toggleFavorite() }
class PlayerClient(context: Context, songs: SongRepository, scope: CoroutineScope) : PlayerCommands { val ui: StateFlow<PlayerUi>; fun connect(); fun release() }
```

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun `picking a song queues the whole list`() = runTest { client.play(ListRef.All, b.id); idle(); assertEquals(b, client.ui.value.song); assertEquals(3, service.player.mediaItemCount) }
@Test fun `picking the current song again does not restart it`() = runTest { client.play(All, b.id); client.seekTo(9_000); client.play(All, b.id); idle(); assertTrue(client.ui.value.positionMs >= 9_000) }
@Test fun `the screen follows the favourite`() = runTest { client.play(All, a.id); client.toggleFavorite(); idle(); assertTrue(client.ui.value.song!!.favorite) }
@Test fun `the position is not read while the screen is off`() { client.release(); idle(3_000); assertEquals(0, positionReads) }
```

- [ ] **Step 2: Run.** `--tests '*PlayerClient*'` → FAIL.
- [ ] **Step 3: Implement.** `MediaController.Builder(...).buildAsync()`. The state is read with `Player.Listener.onEvents`, the position only while playing and every 500 ms. The connection is made in `onStart` and released in `onStop`. Tapping the current song again only resumes it if it was paused.
- [ ] **Step 4: Run.** → PASS.
- [ ] **Step 5: Commit and push.** `git commit -m "Connect interface and player"`

### Task 9: Music and Add music screens

**Files:** `ui/Nav.kt`, `ui/LibraryScreen.kt`, `ui/AddScreen.kt`, `MainActivity.kt`. Test: `ui/LibraryScreenTest.kt`, `ui/AddScreenTest.kt`, `ui/NavTest.kt`

**Interfaces:** Consumes: `PlayerUi`, `PlayerCommands`, `ImportItem`, `Song`, parts of Task 2. Produces:

```kotlin
enum class Screen { Library, Add, Player, Headset }
class BackStack { val current: Screen; fun open(screen: Screen); fun back(): Boolean }   // survives rotation, false on Library
@Composable fun LibraryScreen(songs: List<Song>?, player: PlayerUi, commands: PlayerCommands, onAdd: () -> Unit, onOpenPlayer: () -> Unit, onDelete: (Long) -> Unit, onUndo: (Long) -> Unit, onFavorite: (Long, Boolean) -> Unit)
@Composable fun AddScreen(items: List<ImportItem>, onPick: () -> Unit, onBack: () -> Unit)
```

Texts: `Music`, `%d songs, all on the phone`, `Add music`, empty library `No music yet. Use Add music to pick files on the phone.`, `Favorite`, `Remove favorite`, `Delete song`, `Song deleted`, `Undo`, `Files on the phone`, `Pick files from the phone`, `Added`, `Adding`, `Ready`, `Already in the library`, `Could not add. This is not an audio file.`, `Could not add. The file could not be read.`, `Could not add. The phone is full.`

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun `song row and mini player show`() { show(songs, playing = a); rule.onNodeWithText("12 songs, all on the phone").assertIsDisplayed(); rule.onNodeWithContentDescription("Open player: Morning Frost").performClick(); assertTrue(openedPlayer); rule.shot("Library") }
@Test fun `an empty library shows the way`() { show(emptyList()); rule.onNodeWithText("No music yet.", substring = true).assertIsDisplayed(); rule.onNodeWithContentDescription("Play music").assertDoesNotExist() }
@Test fun `the empty text does not flash while loading`() { show(null); rule.onNodeWithText("No music yet.", substring = true).assertDoesNotExist() }
@Test fun `a long name stays on one line and the length in place`() { show(listOf(song(title = "W".repeat(120), artist = ""))); rule.onNodeWithText("3:37").assertIsDisplayed(); rule.shot("LibraryLong") }
@Test fun `a deleted song can be restored`() { openMenu(a); click("Delete song"); assertEquals(a.id, deleted); click("Undo"); assertEquals(a.id, undone) }
@Test fun `the result of adding gives the reason`() { showAdd(Failed("b.mp3", NotAudio), Added("a.wav", 1)); rule.onNodeWithText("Could not add. This is not an audio file.").assertIsDisplayed(); rule.shot("Add") }
@Test fun `back goes from the player to music`() { val s = BackStack(); s.open(Screen.Player); assertTrue(s.back()); assertEquals(Screen.Library, s.current); assertFalse(s.back()) }
```

- [ ] **Step 2: Run.** `--tests '*ui*'` → FAIL.
- [ ] **Step 3: Implement.** Sizes are the values in `design/prototype/A-Library.dc.html` and `A-Add.dc.html`. File picker `OpenMultipleDocuments`, types `audio/*` and `application/ogg`. The list is a `LazyColumn`, covers are read by Coil at the size shown. Without an artist the second line is not drawn.
- [ ] **Step 4: Run.** → PASS. `shots/Library.png` and `Add.png` are viewed side by side with `design/screens/`.
- [ ] **Step 5: Commit and push.** `git commit -m "Music and Add music screens"`

### Task 10: Player and Headphones screens

**Files:** `ui/PlayerScreen.kt`, `ui/HeadsetScreen.kt`, `MainActivity.kt`. Test: `ui/PlayerScreenTest.kt`, `ui/HeadsetScreenTest.kt`

**Interfaces:** Consumes: `PlayerUi`, `PlayerCommands`, `HeadsetMap`. Produces:

```kotlin
@Composable fun PlayerScreen(ui: PlayerUi, commands: PlayerCommands, onLibrary: () -> Unit, onHeadset: () -> Unit)
@Composable fun HeadsetScreen(map: HeadsetMap, onChange: (HeadsetMap) -> Unit, onBack: () -> Unit)
```

Texts follow the design: `Single press`, `Cannot be changed`, `Play or pause`, `Double press`, `The headset sends the “next” command`, `Triple press`, `The headset sends the “previous” command`, `Next song`, `15 s forward`, `Next list`, `Favorite`, `Previous song`, `15 s back`, `Previous list`, `Some headsets do not send the triple press.`, `Back to default`, `Choose what happens while the phone is in the pocket`. Player labels: `Shuffle`, `Repeat`, `Song position`, `Open library, current list: %s`.

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun `player looks like the design`() { show(a, positionMs = 84_000); rule.onNodeWithText("1:24").assertIsDisplayed(); rule.onNodeWithText("3:37").assertIsDisplayed(); rule.shot("Player") }
@Test fun `a very long name does not move the buttons`() { show(a); val y = top("Play music"); show(a.copy(title = "After the Bridge ".repeat(20), artist = "")); assertEquals(y, top("Play music")); rule.shot("PlayerLong") }
@Test fun `a recording above one hour is readable`() { show(a.copy(durationSec = 3661)); rule.onNodeWithText("1:01:01").assertIsDisplayed() }
@Test fun `dragging seeks once on release`() { drag("Song position"); assertEquals(1, seeks.size) }
@Test fun `repeat tells its three states`() { click("Repeat"); assertEquals(Repeat.All, repeat); rule.onNodeWithContentDescription("Repeat").assert(hasStateDescription("List")) }
@Test fun `an action is picked and set back to default`() { showHeadset(); click("15 s forward"); assertEquals(HeadsetMap(double = Forward15), map); click("Back to default"); assertEquals(HeadsetMap(), map); rule.shot("Headphones") }
@Test fun `no overflow with larger text`() { fontScale(2f); showHeadset(); rule.onNodeWithText("Back to default").performScrollTo().assertIsDisplayed() }
```

- [ ] **Step 2: Run.** `--tests '*PlayerScreen*' --tests '*HeadsetScreen*'` → FAIL.
- [ ] **Step 3: Implement.** Sizes are the values in `A-Player.dc.html` and `A-Headphones.dc.html`. Repeat states: Off (dim), List (accent), Song (accent and a small `1`). Both screens scroll vertically when narrow or with large text. The player stays scrollable when the phone is turned sideways.
- [ ] **Step 4: Run.** All tests: `./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug` → PASS. The three pictures are compared with the design.
- [ ] **Step 5: Commit and push.** `git commit -m "Player and Headphones screens"`

### Task 11: Trial on a real phone

**Files:** `docs/trials/phase-1.md`, roadmap (mark phases 0 and 1)

- [ ] **Step 1:** The APK of the last push is downloaded from GitHub and installed (`docs/install.md`).
- [ ] **Step 2:** The user tries the rows below. The result is written down with the phone model and the headphones.

| Product document | Trial | Expected |
|---|---|---|
| 1 | Add a file, delete the original | The song plays |
| 4 | Screen off for 60 minutes | No interruption |
| 5 | Pause, next and previous from the headset, phone in the pocket | All three work |
| 6 | Assign "15 s forward" to double press, close and reopen the app | The action is kept |
| 22 | A song with a long name | Readable in the player and in the list |
| Extra | Call, alarm, navigation voice | Music stops or gets quieter, then goes on |
| Extra | Unplug the headphones | Music stops and does not start by itself |
| Extra | Headset button while the app is closed | The last song starts |

- [ ] **Step 3:** Every bug found is first written as a failing test, then fixed.
- [ ] **Step 4:** `git commit -m "Phase 1 phone trial"`. The plan for phase 2 is written after this.
