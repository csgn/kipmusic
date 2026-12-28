package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.data.Run
import dev.kipmusic.data.RunState
import dev.kipmusic.data.Water
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.RunNow
import dev.kipmusic.shot
import org.junit.After
import org.junit.Test
import org.robolectric.annotation.Config
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Telefondan gelen ekran kaydında görülen hatalar. */
class RecordingTest : ScreenTestBase() {
    private val said = mutableListOf<String>()
    private val now = RunNow(1, Goal(GoalType.Distance, 7000.0), 3420.0, 1180, 1200, kmh = 10.4)
    private val zone = "Europe/Istanbul"
    private val utc = today.atZone(ZoneId.of(zone)).toEpochSecond()

    private fun running(run: RunNow, mode: RunMode, player: PlayerUi = PlayerUi(), fix: String? = null) = design {
        RunScreen(
            run, mode, player, "", SaidCommands(), "Yağmur", fix, null, 20,
            RunActions(resume = { said += "resume" }, finish = { said += "finish" }, mode = { said += "$it" }, music = { said += "music" }),
        )
    }

    /** Kesilmeden, bütünüyle görünür. */
    private fun SemanticsNodeInteraction.assertWhole() {
        assertIsDisplayed()
        val node: SemanticsNode = fetchSemanticsNode()
        val full = Rect(node.positionInRoot, androidx.compose.ui.geometry.Size(node.size.width.toFloat(), node.size.height.toFloat()))
        assertEquals(full.height, node.boundsInRoot.height, 1f, "kesik: $full ${node.boundsInRoot}")
    }

    @After
    fun plain() = Kip.apply(KeyTheme())

    @Test
    fun `telefon gecisin yarisinda ekrandan cikmis olur`() {
        var turn by mutableFloatStateOf(0f)
        design { Box(Modifier.fillMaxSize().dropped { turn }.background(Color.Red)) }
        fun red(): Double {
            val map = rule.onRoot().captureToImage().toPixelMap()
            var n = 0; var all = 0
            for (y in 0 until map.height step 8) for (x in 0 until map.width step 8) { all++; if (map[x, y] == Color.Red) n++ }
            return n.toDouble() / all
        }
        val seen = listOf(0f, .1f, .2f, .3f, .42f, 1f).map { turn = it; rule.waitForIdle(); red() }
        assertEquals(1.0, seen.first(), .01, "$seen")
        assertEquals(seen.sortedDescending(), seen)
        assertEquals(0.0, seen[4], "$seen")
        assertEquals(0.0, seen[5], "$seen")
    }

    @Test
    fun `tam ekranda mola belli olur ve kosuya devam edilir`() {
        running(now.copy(paused = true, breakSec = 5), RunMode.Full)
        rule.mainClock.advanceTimeBy(HIDE_MS + 1_000)
        rule.shot("TamMola")
        rule.onNodeWithText("Süre durdu").assertIsDisplayed()
        rule.onNodeWithText("Koşuya devam et").performClick()
        assertEquals(listOf("resume"), said)
    }

    @Test
    fun `uzun su gecmisinde grafik ve tamam gorunur`() {
        val all = List(60) { Water(it.toLong(), utc - it, zone, 500) }
        phone(bleed = true) { WaterScreen(all, false, { 1 }, {}, {}, {}, {}) }
        rule.onNodeWithText("Bugün ve son 7 gün").performClick()
        rule.shot("SuUzun")
        rule.onNodeWithText("Tamam").assertWhole()
        rule.onNodeWithText("Ortalama", substring = true).assertWhole()
        val line = rule.onNodeWithContentDescription("Ana ekran").fetchSemanticsNode().boundsInRoot
        assertTrue(rule.onNodeWithText("Tamam").fetchSemanticsNode().boundsInRoot.bottom <= line.top + 28, "çizgi tuşun üstünde")
    }

    @Test
    @Config(qualifiers = "tr-rTR-w1280dp-h800dp-land-xhdpi")
    fun `kosu surerken butun simgelerin adi gorunur`() {
        phone(bare = true) { HomeScreen(0, null, now, false, PlayerUi(), { _, _ -> }, {}) }
        rule.shot("TabletKosuAna")
        rule.onNodeWithText("Ayarlar").assertWhole()
    }

    @Test
    @Config(qualifiers = "tr-rTR-w1280dp-h800dp-land-xhdpi")
    fun `ozette yeni madalya kesilmez`() {
        val run = Run(1, utc, utc + 2400, zone, 6200.0, 2400, 2500, 400, "beach", "", null, GoalType.Distance, 7000.0, state = RunState.Finished)
        phone { SummaryScreen(run, listOf(run), emptyList(), {}, {}, {}) }
        rule.shot("TabletOzet")
        rule.onNodeWithText("Yeni madalya", substring = true).assertWhole()
    }

    @Test
    fun `kare kosede kosu tuslarinin hepsi karedir`() {
        Kip.apply(KeyTheme().copy(corner = 2))
        running(now, RunMode.Full, PlayerUi(a))
        rule.shot("KareTam")
        val box = rule.onNodeWithText("Durdur").fetchSemanticsNode().boundsInRoot
        val map = rule.onRoot().captureToImage().toPixelMap()
        assertEquals(Kip.Side, map[box.left.toInt() + 6, box.top.toInt() + 6])
    }

    @Test
    fun `muzik yokken kosuda bos tus durmaz`() {
        running(now, RunMode.Normal)
        rule.shot("KosuMuziksiz")
        rule.onNodeWithContentDescription("Sonraki şarkı").assertDoesNotExist()
        rule.onNodeWithText("Müzik ekle").performClick()
        assertEquals(listOf("music"), said)
    }

    @Test
    fun `yagmur yazilarin arkasinda soner`() {
        scene.stage = scene.stage.copy(weather = dev.kipmusic.core.Weather.Rain)
        running(now, RunMode.Normal, PlayerUi(a), "Mesafe ölçülmüyor")
        rule.shot("KosuYagmur")
    }

    @Test
    fun `gecis goruntusu`() {
        val music = dev.kipmusic.data.Music(listOf(a), dev.kipmusic.data.Lists())
        var turn by mutableFloatStateOf(0f)
        design {
            dev.kipmusic.ui.scene.EyeView(scene, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().dropped { turn }) {
                PhoneFrame({}, false) {
                    SetupScreen(Goal(GoalType.Distance, 6000.0), "14°C", music, null, KeyTheme(), {}, {}, {}, {}, { said += "locate" }) {}
                }
            }
        }
        listOf(0f, .1f, .2f, .3f, .4f).forEachIndexed { i, t -> turn = t; rule.waitForIdle(); rule.shot("Gecis-$i") }
    }
}
