package dev.kipmusic.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import dev.kipmusic.core.Dye
import dev.kipmusic.core.Look
import dev.kipmusic.core.Pick
import dev.kipmusic.core.Sex
import dev.kipmusic.data.Backdrop
import dev.kipmusic.data.ScreenSize
import dev.kipmusic.data.Settings
import dev.kipmusic.shot
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.junit.Test

class WelcomeTest : ScreenTestBase() {
    private var own by mutableStateOf(Settings())
    private var step by mutableIntStateOf(0)
    private var now by mutableStateOf(WelcomeNow())
    private val said = mutableListOf<String>()

    private fun open(at: Int = 0, animated: Boolean = false) {
        step = at
        rule.setContent {
            Dressed(own) { CompositionLocalProvider(LocalAnimated provides animated) {
                WelcomeScreen(
                    step, now, { step = it },
                    WelcomeActions(
                        { own = it(own) }, { said += "locate" }, { said += "notify" }, { said += "pick" }, { said += "link"; false }, { said += "restore" }, { said += "finish $it" },
                    ),
                )
            } }
        }
        rule.waitForIdle()
    }

    private fun label(text: String) = rule.onNodeWithContentDescription(text)

    @Test
    fun `the setup leads through four stops to the first run`() {
        open()
        rule.shot("Welcome0")
        rule.onNodeWithText("Skip").assertDoesNotExist()
        rule.onNodeWithContentDescription("Back").assertDoesNotExist()
        click("Start")
        for ((i, title) in listOf("About you", "Choose your character", "Quick settings", "Permissions and music").withIndex()) {
            rule.waitForIdle()
            rule.onNodeWithText(title).assertIsDisplayed()
            label("Stop ${i + 1} of 4").assertExists()
            rule.shot("Welcome${i + 1}")
            click(if (i % 2 == 0) "Continue" else "Skip")
        }
        rule.waitForIdle()
        rule.onNodeWithText("You are ready").assertIsDisplayed()
        rule.shot("Welcome5")
        label("Back").performClick()
        assertEquals(4, step)
        click("Continue")
        click("Start the first run")
        click("Go to the first page")
        assertEquals(listOf("finish true", "finish false"), said)
    }

    private fun seen(text: String) = rule.onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `the app says hello before it asks for anything`() {
        rule.mainClock.autoAdvance = false
        open(animated = true)
        rule.mainClock.advanceTimeBy(300)
        assertEquals(false, seen("Hello!") || seen("Start"))
        rule.mainClock.advanceTimeBy(2_000)
        rule.shot("Hello1")
        assertEquals(true to false, seen("Hello!") to seen("Welcome to kipmusic"))
        rule.mainClock.advanceTimeBy(1_500)
        rule.shot("Hello2")
        assertEquals(true to false, seen("Welcome to kipmusic") to seen("Start"))
        rule.mainClock.advanceTimeBy(4_000)
        rule.shot("Hello3")
        assertTrue(seen("Start") && seen("English"))
    }

    @Test
    fun `whoever does not want to wait touches the screen`() {
        rule.mainClock.autoAdvance = false
        open(animated = true)
        rule.mainClock.advanceTimeBy(300)
        rule.onRoot().performTouchInput { click(center) }
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(seen("Start"))
        assertEquals(0, step)
    }

    @Test
    fun `the language changes at once`() {
        open()
        click("Deutsch")
        assertEquals("de", own.language)
    }

    @Test
    fun `the runner says who they are`() {
        open(1)
        label("Your name").performTextInput("Ada")
        label("Increase: Height").performScrollTo().performClick()
        rule.onNodeWithText("Female").performScrollTo().performClick()
        click("Continue")
        assertEquals("Ada", own.name)
        assertEquals(173, own.heightCm)
        assertEquals(Sex.Female, own.sex)
        assertEquals(0, own.look[Pick.Sex])
        step = 5
        rule.waitForIdle()
        rule.onNodeWithText("You are ready, Ada").assertIsDisplayed()
    }

    @Test
    fun `the character gets a face, clothes and extras`() {
        open(2)
        label("Hair").performClick()
        click("Long")
        rule.shot("WelcomeFace")
        click("Clothes")
        label("Bottom").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Shorts").assertExists()
        label("Shoes").performClick()
        click("Trail")
        rule.waitForIdle()
        rule.shot("WelcomeClothes")
        click("Accessories")
        label("Glasses").performClick()
        rule.waitForIdle()
        rule.shot("WelcomeExtras")
        click("Continue")
        assertEquals(1, own.look[Pick.Shoe])
        assertNotEquals(Pick.Hair.default, own.look[Pick.Hair])
        step = 2
        rule.waitForIdle()
        click("Surprise me")
        click("Skip")
        assertNotEquals(1 to 0, own.look[Pick.Shoe] to own.look[Dye.Top])
    }

    @Test
    fun `a surprise is another whole outfit and the runner stays who they are`() {
        val random = Random(3)
        var look = Look().of(Sex.Female)
        val seen = HashSet<Look>()
        repeat(200) {
            val next = surprise(look, random)
            assertNotEquals(look, next)
            assertEquals(0, next[Pick.Sex])
            assertEquals(0, next[Pick.Beard], "a beard nobody asked for")
            assertTrue(next.allows(Pick.Pattern) || next[Pick.Pattern] == Pick.Pattern.default)
            seen += next
            look = next
        }
        assertTrue(seen.size > 150)
        for (pick in listOf(Pick.Hair, Pick.Top, Pick.Bottom, Pick.Shoe, Pick.Head)) assertTrue(seen.map { it[pick] }.distinct().size > 2, "$pick")
    }

    @Test
    fun `the quick settings hold at once`() {
        open(3)
        click("mi")
        click("Small")
        click("Calm")
        label("Increase: Number of runs").performScrollTo().performClick()
        label("Screen guide").performScrollTo().performClick()
        assertEquals(Settings(mile = true, size = ScreenSize.Small, backdrop = Backdrop.Calm, weekRuns = 5, tips = false), own)
    }

    @Test
    fun `permissions and music show how they stand`() {
        open(4)
        label("Allow: Location").performClick()
        label("Allow: Notifications").performClick()
        label("Choose: Music on the phone").performScrollTo().performClick()
        label("Paste: Music from a link").performScrollTo().performClick()
        assertEquals(listOf("locate", "notify", "pick", "link"), said)
        rule.onNodeWithText("No YouTube link was copied").assertExists()
        now = WelcomeNow(located = true, notified = true, songs = 12, adding = true)
        rule.waitForIdle()
        label("Allow: Location").assertDoesNotExist()
        rule.onNodeWithText("12 songs").assertExists()
        rule.shot("WelcomeGiven")
    }

    @Test
    fun `a backup is offered only while there is nothing to lose`() {
        open()
        click("Restore a backup")
        assertEquals(listOf("restore"), said)
        now = WelcomeNow(backup = BackupState.Broken)
        rule.waitForIdle()
        rule.onNodeWithText("This is not a complete kipmusic backup.", substring = true).assertExists()
        now = WelcomeNow(empty = false)
        rule.waitForIdle()
        rule.onNodeWithText("Restore a backup").assertDoesNotExist()
        step = 5
        rule.waitForIdle()
        rule.onNodeWithText("New run").assertExists()
    }
}
