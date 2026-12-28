package dev.kipmusic.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Pick
import dev.kipmusic.core.Dst
import dev.kipmusic.core.WaterReminder
import dev.kipmusic.core.Weather
import dev.kipmusic.core.weekOf
import dev.kipmusic.core.worldOf
import dev.kipmusic.data.Breather
import dev.kipmusic.data.Episode
import dev.kipmusic.data.Lists
import dev.kipmusic.data.Media
import dev.kipmusic.data.MediaType
import dev.kipmusic.data.Music
import dev.kipmusic.data.Play
import dev.kipmusic.data.Run
import dev.kipmusic.data.RunState
import dev.kipmusic.data.Settings
import dev.kipmusic.data.Show
import dev.kipmusic.data.Water
import dev.kipmusic.device.EpisodeUi
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.PodcastNow
import dev.kipmusic.device.RunNow
import dev.kipmusic.device.Sky
import dev.kipmusic.shot
import dev.kipmusic.song
import dev.kipmusic.testContext
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val ZONE = "Europe/Istanbul"

/** Bütün ekranlar örnek kayıtlarla açılır, resmi yazılır ve ana işi denenir. */
class PagesTest : ScreenTestBase() {
    private fun utc(day: Int, hour: Int, month: Int = 12) = LocalDate.of(2026, month, day).atTime(hour, 5).atZone(ZoneId.of(ZONE)).toEpochSecond()

    private fun run(id: Long, day: Int, meters: Double, hour: Int = 7, place: String = "beach", month: Int = 12) = Run(
        id, utc(day, hour, month), utc(day, hour, month) + 2434, ZONE, meters, (meters * .338).toLong(), (meters * .36).toLong(), (meters * .072).toInt(), place, "clear", 14.0,
        GoalType.Distance, 6000.0, state = RunState.Finished,
    )

    private val runs = listOf(
        run(1, 28, 7200.0), run(2, 26, 6400.0, 18, "road"), run(3, 24, 10_200.0, 7, "forest"), run(4, 22, 5100.0), run(5, 20, 8000.0, 21, "city"),
        run(6, 17, 6000.0), run(7, 15, 5000.0), run(8, 28, 9000.0, month = 11), run(9, 3, 4000.0, month = 6),
    )
    private val media: List<Media> by lazy {
        val dir = File(testContext.filesDir, "media").apply { mkdirs() }
        listOf(0xFF6E97FF, 0xFFFF7A59, 0xFF2FA39A).forEachIndexed { i, color ->
            val bitmap = Bitmap.createBitmap(60, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(color.toInt()) }
            File(dir, "$i.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        listOf(
            Media(1, 1, MediaType.Photo, "0.jpg", utc(28, 7) + 600, ZONE, inMemory = true), Media(2, 1, MediaType.Video, "1.jpg", utc(28, 7) + 900, ZONE, 14),
            Media(3, 3, MediaType.Photo, "2.jpg", utc(24, 7) + 600, ZONE, inMemory = true), Media(4, null, MediaType.Photo, "0.jpg", utc(23, 12), ZONE),
        )
    }
    private val songs = listOf(a, song("b", "Uzun Yol", "Deniz Kolektif", 254, id = 2), song("c", "Son Kilometre", "Ara Sokak", 198, id = 3))
    private val music = Music(songs, Lists())
    private val player = PlayerUi(a, ListRef.All, true, 84_000, 217_000)
    private val sky = Sky(Weather.Clear, 14.0)
    private val shows = listOf(Show(1, "Koşarken düşündüklerim", 0xFF7A59), Show(2, "Pazar uzunu", 0x6E97FF))
    private val episodes = listOf(
        Episode(1, 1, 1, "Yağmur bitince", "a.aac", 754, 25, utc(28, 7) + 300, ZONE, true), Episode(2, 2, 3, "On kilometre", "b.aac", 420, 25, utc(24, 7) + 300, ZONE, true),
    )
    private val plays = listOf(Play(1, 1, 1, "Sabah Ayazı", "Kuzey Hattı", utc(28, 7)), Play(2, 1, 2, "Uzun Yol", "Deniz Kolektif", utc(28, 7) + 217))
    private val said = mutableListOf<String>()
    private fun label(text: String) = rule.onNodeWithContentDescription(text)

    @Test
    fun `ana ekran`() {
        phone(bare = true) { HomeScreen(5, sky, null, true, player, { screen, _ -> said += screen.name }, { said += "toggle" }) }
        rule.shot("Main")
        rule.onNodeWithText("18:40").assertIsDisplayed()
        click("Haftanın özeti hazır")
        click("Galeri")
        assertEquals(listOf("WeekStory", "Gallery"), said)
    }

    @Test
    fun `kosu surerken ana ekrandan donulur`() {
        phone(bare = true) { HomeScreen(5, null, now, false, PlayerUi(), { screen, _ -> said += screen.name }, {}) }
        rule.shot("MainKosu")
        rule.onNodeWithText("Koşuya dön", substring = true).performClick()
        assertEquals(listOf("Run"), said)
    }

    @Test
    fun `yeni kosu`() {
        var goal by mutableStateOf(Goal(GoalType.Distance, 6000.0))
        phone { SetupScreen(goal, "14°C Açık", music, ListRef.All, KeyTheme.Ready.first(), { goal = it }, {}, {}, {}, { said += "start ${it?.name}" }) }
        rule.shot("YeniKosu")
        label("Artır").performClick()
        assertTrue(goal.value!! > 6000)
        click("Serbest")
        assertEquals(GoalType.Free, goal.type)
        rule.onNodeWithText("Koşuya başla").performClick()
        assertEquals(listOf("start ${ListRef.All.name}"), said)
    }

    private val now = RunNow(1, Goal(GoalType.Distance, 6000.0), 3420.0, 1180, 1200, kmh = 10.4)

    private fun running(
        run: RunNow = now, mode: RunMode = RunMode.Normal, fix: String? = null, voice: PodcastNow? = null, playing: PlayerUi = player,
    ) {
        scene.speed = 10.6
        scene.motion.snap(10.6)
        design {
            RunScreen(
                run, mode, playing, "Tüm şarkılar", commands, "14°C Açık", fix, voice, 20,
                RunActions(
                    { said += "menu" }, { said += "music" }, { said += "scene" }, { said += "camera" }, { said += "pause" }, { said += "resume" }, { said += "finish" },
                    { said += "$it" }, { said += "record" }, {}, {}, { said += "voice" },
                ),
            )
        }
    }

    private val commands = SaidCommands()

    @Test
    fun `kosu ekrani`() {
        running(fix = "Konum bekleniyor")
        rule.shot("Kosu")
        listOf("Ekranı kilitle", "Ana ekran", "Podcast kaydet").forEach { label(it).performClick() }
        click("Durdur")
        assertEquals(listOf("Locked", "menu", "record", "pause"), said)
    }

    @Test
    fun `kosu tuslari muzige komut yollar`() {
        running()
        label("Sonraki şarkı").performClick()
        label("Önceki şarkı").performClick()
        rule.onNodeWithText("Müziği duraklat").performClick()
        assertEquals(listOf("next", "previous", "toggle"), commands.said)
    }

    @Test
    fun `muziksiz kosu`() {
        running(playing = PlayerUi())
        rule.shot("KosuMuziksiz")
        click("Müzik ekle")
        assertEquals(listOf("music"), said)
    }

    @Test
    fun `molada devam bir dokunus bitirme basili tutma ister`() {
        running(now.copy(paused = true, breakSec = 42))
        rule.shot("Mola")
        rule.onNodeWithText("Koşuya devam", substring = true).performClick()
        assertEquals(listOf("resume"), said)
        label("Bitirmek için basılı tut").performTouchInput { click() }
        assertEquals(listOf("resume"), said)
    }

    @Test
    fun `podcast paneli`() {
        running(voice = PodcastNow(1, 65, false, List(40) { (it % 7) / 7f }))
        rule.shot("PodKayit")
        rule.onNodeWithText("Bitir ve kaydet").performClick()
        assertEquals(listOf("voice"), said)
    }

    @Test
    fun `tam ekran ve kilit`() {
        running(mode = RunMode.Full)
        rule.shot("TamTus")
        rule.mainClock.advanceTimeBy(HIDE_MS + 500)
        rule.shot("Tam")
        // İlk dokunuş müziği değiştirmez, yalnız tuşları gösterir.
        label("Tuşları göster").performClick()
        assertTrue(commands.said.isEmpty())
        label("Sonraki şarkı").assertIsDisplayed()
    }

    @Test
    fun `tam ekranda da kosu durdurulur`() {
        running(mode = RunMode.Full)
        click("Durdur")
        assertEquals(listOf("pause", "Normal"), said)
    }

    @Test
    fun `podcast kaydederken molada bitirme tusu gorunur`() {
        running(now.copy(paused = true, breakSec = 5), voice = PodcastNow(1, 65, false, emptyList()))
        label("Bitirmek için basılı tut").assertIsDisplayed()
    }

    @Test
    fun `kilitliyken dokunma komut yollamaz`() {
        running(mode = RunMode.Locked)
        rule.shot("Kilit")
        label("Açmak için basılı tut").performTouchInput { click() }
        rule.onNodeWithContentDescription("Sonraki şarkı").assertDoesNotExist()
        assertTrue(said.isEmpty() && commands.said.isEmpty())
    }

    @Test
    fun `geri sayim`() {
        design { Countdown(3) { said += "cancel" } }
        rule.shot("GeriSayim")
        click("Vazgeç")
        assertEquals(listOf("cancel"), said)
    }

    @Test
    fun `kosu ozeti`() {
        phone { SummaryScreen(runs[0], runs, listOf(Breather(1, 600, 70)), {}, { said += "memory" }, {}) }
        rule.shot("Ozet")
        click("Anıyı aç")
        assertEquals(listOf("memory"), said)
    }

    @Test
    fun `takvim uc gorunum`() {
        phone { CalendarScreen(runs, media, {}, { said += "run $it" }, {}) }
        rule.shot("Takvim")
        click("Hafta")
        rule.shot("TakvimHafta")
        click("Yıl")
        rule.shot("TakvimYil")
    }

    @Test
    fun `basarimlar`() {
        phone { MedalsScreen(runs, {}, {}) }
        rule.shot("Basarim")
    }

    @Test
    fun `hafta ozeti sayfalari`() {
        val week = weekOf(runs.map { it.facts }, LocalDate.of(2026, 12, 21))
        phone(bare = true) { WeekStoryScreen(week, media[2], runs[2], listOf(plays[0] to 3, plays[1] to 1), 20_000.0, {}, {}, { said += "close" }) }
        repeat(5) {
            if (it == 2) rule.waitUntil(5_000) { Thread.sleep(300); rule.waitForIdle(); true }
            rule.shot("Hafta-$it")
            if (it < 4) click("Devam")
        }
        label("Kapat").performClick()
        assertEquals(listOf("close"), said)
    }

    @Test
    fun `su`() {
        val water = listOf(Water(1, utc(28, 9), ZONE, 250), Water(2, utc(28, 12), ZONE, 500), Water(3, utc(27, 12), ZONE, 1500), Water(4, utc(26, 12), ZONE, 2500))
        phone(Settings(reminder = WaterReminder(on = true)), bleed = true) { WaterScreen(water, true, { said += "add $it"; 9 }, {}, {}, {}, {}) }
        rule.shot("Su")
        rule.onNodeWithText("Bardak", substring = true).performClick()
        rule.waitForIdle()
        assertTrue(said.single().startsWith("add "))
        rule.onNodeWithText("Her 2 saatte bir", substring = true).performClick()
        rule.shot("SuHatirlat")
    }

    @Test
    fun `ayar sayfalari`() {
        val world = worldOf(null, Dst.Auto, ZoneId.of(ZONE), null, Instant.EPOCH)
        val at = Instant.ofEpochSecond(utc(28, 18))
        var page by mutableStateOf(0)
        phone {
            when (page) {
                0 -> SettingsScreen(true, world, {}, {})
                1 -> UnitsScreen({}, {})
                2 -> TimeScreen(world, at, false, {}, {}, {})
                3 -> LanguageScreen({}, {})
                4 -> GoalsScreen({}, {})
                else -> BackupScreen(BackupState.Idle, false, {}, { said += "restore" }, {})
            }
        }
        listOf("Ayarlar", "Birim", "Saat", "Dil", "Hedefler", "Yedek").forEachIndexed { i, name ->
            page = i
            rule.waitForIdle()
            rule.shot(name)
        }
        // Geri yükleme önce sorar.
        click("Yedekten geri yükle")
        assertTrue(said.isEmpty())
        click("Sil ve geri yükle")
        assertEquals(listOf("restore"), said)
    }

    @Test
    fun `galeri suzulur`() {
        phone { GalleryScreen(media, runs, {}, { said += "photo $it" }, { said += "run $it" }) }
        rule.waitForIdle()
        rule.shot("Galeri")
        rule.onAllNodesWithText("Bugün").onFirst().performClick()
        assertEquals(listOf("run 1"), said)
        click("Video")
        rule.onNodeWithText("0:14", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Koşu dışında").assertDoesNotExist()
    }

    @Test
    fun `fotograf`() {
        val order = galleryOrder(media, runs)
        assertEquals(listOf(2L, 1L, 3L, 4L), order.map { it.id })
        phone(bare = true) { PhotoScreen(media[0], order, runs[0], plays[0], { said += "move $it" }, { said += "memory $it" }, { said += "delete" }, {}, {}) }
        rule.shot("Foto")
        label("Sonraki anı").performClick()
        label("Önceki anı").performClick()
        label("Fotoğrafı sil").performClick()
        label("Koşunun anısında göster").performClick()
        assertEquals(listOf("move 3", "move 2", "delete", "memory false"), said)
        rule.onNodeWithText("Çalan: Sabah Ayazı, Kuzey Hattı").assertIsDisplayed()
    }

    @Test
    fun `ani ve notu`() {
        phone {
            MemoryScreen(
                runs[0], listOf(Breather(1, 600, 70)), media.filter { it.runId == 1L }, episodes.take(1), shows, plays,
                { said += "photo $it" }, { said += "episode $it" }, { said += "note $it" }, { said += "delete" }, {},
            )
        }
        rule.shot("Ani")
        rule.onNodeWithText("Yağmur bitince").performScrollTo().performClick()
        label("Not").performScrollTo().performTextInput("İyi geçti")
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        rule.shot("AniAlt")
        assertEquals(listOf("episode 1", "note İyi geçti"), said)
    }

    @Test
    fun `podcast ve bolum`() {
        var open by mutableStateOf(false)
        phone {
            if (!open) PodcastScreen(shows, episodes, runs, { name, _ -> said += "new $name" }) { said += "open $it" }
            else EpisodeScreen(
                episodes[0], shows[0], runs[0], media[0], EpisodeUi(1, true, 60_000, 754_000, 25, "Sabah Ayazı", "Yağmur bitince"),
                EpisodeActions({ said += "toggle" }, { said += "seek $it" }, { said += "volume $it" }, { said += "rename $it" }),
            )
        }
        rule.shot("Podcast")
        rule.onNodeWithText("Yağmur bitince").assertIsDisplayed()
        click("Pazar uzunu")
        rule.onNodeWithText("Yağmur bitince").assertDoesNotExist()
        click("On kilometre")
        assertEquals(listOf("open 2"), said)
        said.clear()
        open = true
        rule.waitForIdle()
        rule.shot("Bolum")
        click("-15 sn")
        click("+30 sn")
        label("Duraklat").performClick()
        assertEquals(listOf("seek 45000", "seek 90000", "toggle"), said)
    }

    private class FakeCamera : Shooter {
        override var recordingSec by mutableStateOf<Long?>(null)
        override var shot by mutableStateOf<Shot?>(null)
        override val failed: Int? = null
        val said = mutableListOf<String>()
        @androidx.compose.runtime.Composable override fun Preview(modifier: androidx.compose.ui.Modifier) = Unit
        override fun photo() { shot = Shot(MediaType.Photo, File("0.jpg")) }
        override fun startVideo() { recordingSec = 4 }
        override fun stopVideo() { recordingSec = null; shot = Shot(MediaType.Video, File("1.jpg"), 4) }
        override fun flip() { said += "flip" }
        override fun done(keep: Boolean) { said += "done $keep"; shot = null }
    }

    @Test
    fun `cekilen fotograf sormadan aniya girmez`() {
        val camera = FakeCamera()
        phone(bare = true) { CameraScreen(camera, true, true, true, media[0], 2, {}, { shot, memory -> said += "keep ${shot.type} $memory" }, {}, {}) }
        rule.shot("Kamera")
        label("Fotoğraf çek").performClick()
        rule.shot("Cekim")
        assertTrue(said.isEmpty())
        click("Galeride kalsın")
        click("Video")
        label("Videoyu başlat").performClick()
        label("Videoyu bitir").performClick()
        click("Anıya ekle")
        label("Videoyu başlat").performClick()
        label("Videoyu bitir").performClick()
        click("Sil")
        assertEquals(listOf("keep Photo false", "keep Video true"), said)
        assertEquals(listOf("done true", "done true", "done false"), camera.said)
    }

    @Test
    fun `kamera izni yoksa yol gosterir`() {
        phone(bare = true) { CameraScreen(FakeCamera(), false, false, false, null, 0, { said += "allow" }, { _, _ -> }, {}, {}) }
        rule.shot("KameraIzin")
        click("İzin ver")
        assertEquals(listOf("allow"), said)
    }

    @Test
    fun `karakter duzenlemesi butun turlerde`() {
        phone(bare = true) { WardrobeScreen(WardrobeMode.Body, true, { said += "save" }, { said += "cancel" }) }
        WardrobeMode.entries.forEach { mode ->
            val name = testContext.resources.getStringArray(dev.kipmusic.R.array.modlar)[mode.ordinal]
            if (mode != WardrobeMode.Body) click(name)
            rule.waitForIdle()
            rule.shot("Karakter-$mode")
        }
        label("Kaydet").performClick()
        click("Vazgeç")
        assertEquals(listOf("save", "cancel"), said)
    }

    @Test
    fun `secim sahneye hemen gecer`() {
        phone(bare = true) { WardrobeScreen(WardrobeMode.Clothes, false, {}, {}) }
        val before = scene.look[Pick.Top]
        rule.onAllNodesWithText(testContext.resources.getStringArray(dev.kipmusic.R.array.o_Top)[if (before == 0) 1 else 0]).onFirst().performClick()
        rule.waitForIdle()
        assertNotEquals(before, scene.look[Pick.Top])
    }

    /** En uzun yazılar Almancada. Resimler gözle bakılır, ekranlar hatasız açılmalı. */
    @Test
    @org.robolectric.annotation.Config(qualifiers = "de-rDE-w390dp-h844dp-xhdpi")
    fun `almanca ekranlar`() {
        var page by mutableStateOf(0)
        val none = RunActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        design {
            when (page) {
                0 -> RunScreen(now, RunMode.Normal, player, "Alle Titel", commands, "14°C", null, PodcastNow(1, 65, true, emptyList()), 20, none)
                1 -> RunScreen(now.copy(paused = true, breakSec = 42), RunMode.Normal, player, "Alle Titel", commands, "14°C", null, null, 20, none)
                else -> PhoneFrame(null, false) {
                    when (page) {
                        2 -> HomeScreen(5, sky, null, true, player, { _, _ -> }, {})
                        3 -> SetupScreen(Goal(GoalType.Distance, 6000.0), "14°C", music, ListRef.All, KeyTheme.Ready.first(), {}, {}, {}, {}, {})
                        4 -> SummaryScreen(runs[0], runs, listOf(Breather(1, 600, 70)), {}, {}, {})
                        5 -> MedalsScreen(runs, {}, {})
                        6 -> UnitsScreen({}, {})
                        7 -> GoalsScreen({}, {})
                        8 -> WaterScreen(emptyList(), false, { 1 }, {}, {}, {}, {})
                        else -> CalendarScreen(runs, media, {}, {}, {})
                    }
                }
            }
        }
        repeat(10) {
            page = it
            rule.waitForIdle()
            rule.shot("De-$it")
        }
    }
}
