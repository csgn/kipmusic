package dev.kipmusic

import android.app.ActivityManager
import dev.kipmusic.data.AppStyle
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import dev.kipmusic.device.OPEN_WATER
import dev.kipmusic.device.EXTRA_OPEN
import org.robolectric.Robolectric
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.platform.app.InstrumentationRegistry
import android.view.WindowManager
import android.provider.Settings
import android.content.Intent
import android.app.role.RoleManager
import android.app.KeyguardManager
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.Pick
import dev.kipmusic.data.ScreenSize
import dev.kipmusic.data.TurnPace
import dev.kipmusic.device.PlaybackService
import dev.kipmusic.device.RunService
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Before
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KipActivityTest {
    @get:Rule(order = -1)
    val look = PhoneLook()

    /** Robolectric does not start the service by itself. The connection is tested in PlayerClientTest. */
    @get:Rule(order = 0)
    val noService = object : ExternalResource() {
        override fun before() = shadowOf(testContext as Application)
            .declareComponentUnbindable(ComponentName(testContext, PlaybackService::class.java))
            // Most tests are about the home screen with icons.
            .also { testContext.graph.updates.client = dev.kipmusic.device.ReleaseClient { throw java.io.FileNotFoundException() } }
            .also { runBlocking { testContext.graph.store.change { it.copy(style = AppStyle.Phone, welcomed = true, tips = false) } } }
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<KipActivity>()

    @Before
    fun booted() = rule.waitUntil(20_000) { rule.onAllNodesWithText("kipmusic").fetchSemanticsNodes().isEmpty() && !awayFromHome() }

    private fun awayFromHome() = rule.onAllNodesWithTag("home").fetchSemanticsNodes().isEmpty()
    private fun home() = rule.waitUntil(8_000) { !awayFromHome() }
    private fun see(text: String) = rule.waitUntil(8_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun label(text: String): SemanticsNodeInteraction {
        rule.waitUntil(8_000) { rule.onAllNodesWithContentDescription(text).fetchSemanticsNodes().isNotEmpty() }
        return rule.onNodeWithContentDescription(text)
    }

    private fun click(text: String) {
        see(text)
        rule.onNodeWithText(text).performClick()
    }

    /** Moves both the drawing clock and the main loop. */
    private fun settle(what: String, done: () -> Boolean) = pumpUntil(what) {
        rule.mainClock.advanceTimeBy(50)
        done()
    }

    /** An icon on Home. The same text can be on the page too, the icon is last. */
    private fun app(name: String) {
        home()
        rule.onAllNodesWithText(name).onLast().performClick()
        rule.waitUntil(8_000) { awayFromHome() }
    }

    private fun back() = rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    /** Turns the phone in the hand on. */
    private fun held() {
        runBlocking { testContext.graph.store.change { it.copy(firstPerson = true) } }
        home()
        rule.waitForIdle()
    }

    private fun openMusic() {
        app("Music")
        see("Add music")
    }

    @Test
    fun `home comes first and every icon opens`() {
        val ids = listOf("Run", "Music", "Player", "Calendar", "Gallery", "Awards", "Podcast", "Water", "Settings", "About")
        for (name in ids) {
            app(name)
            assertTrue(awayFromHome())
            label("Home screen").performClick()
            home()
        }
    }

    @Test
    fun `the open screen survives a rotation`() {
        openMusic()
        click("Add music")
        see("Playlist")
        rule.activityRule.scenario.recreate()
        see("Playlist")
        back()
        see("Music")
    }

    @Test
    fun `data is not backed up to the cloud`() {
        assertEquals(0, rule.activity.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun `the status bar is readable in a light theme`() {
        val window = rule.activity.window
        assertFalse(WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars)
    }

    private fun addSongs(count: Int) {
        runBlocking { repeat(count) { testContext.graph.songs.add(song("s$it", "Song %03d".format(it))) } }
        see("Song 000")
    }

    /** The phone agreed that kipmusic is its home screen. */
    private fun asHome(locked: Boolean = false) {
        val roles = shadowOf(testContext.getSystemService(RoleManager::class.java))
        roles.addAvailableRole(RoleManager.ROLE_HOME)
        testContext.graph.home.ask()
        roles.addHeldRole(RoleManager.ROLE_HOME)
        shadowOf(testContext.getSystemService(KeyguardManager::class.java)).setIsDeviceLocked(locked)
        testContext.graph.home.answered()
        rule.waitForIdle()
    }

    @Test
    fun `the home screen of the phone stays lit and asks before it goes`() {
        val lit = { rule.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0 }
        assertTrue(!lit())
        rule.onNodeWithText("Apps").assertDoesNotExist()
        asHome()
        assertTrue(lit())
        see("Apps")
        rule.shot("HomeApps")
        back()
        see("Turn off home screen mode?")
        rule.shot("LeaveHome")
        click("Keep it on")
        rule.waitUntil(8_000) { rule.onAllNodesWithText("Turn off home screen mode?").fetchSemanticsNodes().isEmpty() }
        assertTrue(testContext.graph.home.on.value && !rule.activity.isFinishing)
        back()
        click("Turn it off")
        rule.waitUntil(8_000) { !testContext.graph.home.on.value }
        rule.waitForIdle()
        assertTrue(!lit())
        // The phone offers its other home screens.
        assertEquals(Settings.ACTION_HOME_SETTINGS, shadowOf(testContext as Application).nextStartedActivity.action)
    }

    @Test
    fun `a new version is shown on the first page and leads to its page`() {
        testContext.graph.updates.client = dev.kipmusic.device.ReleaseClient {
            """{"tag_name":"v99.0","assets":[{"name":"k.apk","size":9,"browser_download_url":"https://github.com/csgn/kipmusic/releases/download/v99.0/k.apk"}]}"""
        }
        runBlocking {
            testContext.graph.store.change { it.copy(style = AppStyle.Classic) }
            testContext.graph.updates.check()
        }
        see("Version 99.0 is ready")
        rule.onNodeWithText("Version 99.0 is ready").performClick()
        see("Update now")
        rule.onNodeWithText("Tell about new versions").assertExists()
    }

    @Test
    fun `leaving the update page keeps its step above the menus`() {
        val sum = java.security.MessageDigest.getInstance("SHA-256").digest(ByteArray(9)).joinToString("") { "%02x".format(it) }
        java.io.File(testContext.cacheDir, "update").apply { mkdirs() }.resolve("99.0.apk").writeBytes(ByteArray(9))
        testContext.graph.updates.client = dev.kipmusic.device.ReleaseClient {
            """{"tag_name":"v99.0","assets":[{"name":"k.apk","size":9,"digest":"sha256:$sum","browser_download_url":"https://github.com/csgn/kipmusic/releases/download/v99.0/k.apk"}]}"""
        }
        runBlocking {
            testContext.graph.store.change { it.copy(style = AppStyle.Classic) }
            testContext.graph.updates.check()
        }
        see("Version 99.0 is downloaded")
        rule.onNodeWithText("Version 99.0 is ready").assertDoesNotExist()
        click("Music")
        click("Version 99.0 is downloaded")
        see("Install")
        rule.waitUntil(8_000) { rule.onAllNodesWithText("Version 99.0 is downloaded").fetchSemanticsNodes().size == 1 }
    }

    @Test
    fun `deleting all data leaves nothing behind`() {
        asHome()
        click("Settings")
        see("Delete all data")
        rule.onNodeWithText("Delete all data").performScrollTo().performClick()
        see("Delete all data?")
        shadowOf(testContext as Application).clearNextStartedActivities()
        rule.onAllNodesWithText("Delete all data").onLast().performClick()
        // The home key of the phone must not lead here afterwards.
        rule.waitUntil(8_000) { !testContext.graph.home.on.value }
        rule.waitForIdle()
        // The app opens again by itself and finds nothing of its own.
        val next = generateSequence { shadowOf(testContext as Application).nextStartedActivity }.last()
        assertEquals(RestartActivity::class.java.name, next.component!!.className)
        assertTrue((testContext as KipApp).backup.applyWipe())
    }

    @Test
    fun `the home key leads back to the first page`() {
        asHome()
        openMusic()
        rule.runOnUiThread { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(rule.activity, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)) }
        home()
    }

    @Test
    fun `a notification opens the home screen of the phone and no second app`() {
        asHome()
        val second = Robolectric.buildActivity(KipActivity::class.java, Intent().putExtra(EXTRA_OPEN, OPEN_WATER)).create().get()
        assertTrue(second.isFinishing)
        val door = shadowOf(second).nextStartedActivity
        assertTrue(door.hasCategory(Intent.CATEGORY_HOME))
        rule.runOnUiThread { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(rule.activity, door) }
        see("Glass")
    }

    @Test
    fun `private pages wait for the lock of the phone`() {
        asHome(locked = true)
        openMusic()
        label("Home screen").performClick()
        app("Gallery")
        see("Phone locked")
        rule.waitForIdle()
        rule.shot("PhoneLocked")
        rule.onNodeWithText("Unlock").assertIsDisplayed()
        shadowOf(testContext.getSystemService(KeyguardManager::class.java)).setIsDeviceLocked(false)
        rule.runOnUiThread { testContext.graph.home.refresh() }
        rule.waitUntil(8_000) { rule.onAllNodesWithText("Phone locked").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a delete can be undone from another screen`() {
        openMusic()
        addSongs(4)
        // Undo is offered for six real seconds. A busy machine may need more for the way to the other screen, then the next song is tried.
        val back = (0 until 4).any { i ->
            label("Options: Song 00$i").performClick()
            click("Delete song")
            click("Add music")
            label("Back").performClick()
            see("Add music")
            runCatching { rule.onNodeWithText("Undo").performClick() }.isSuccess && runCatching { see("Song 00$i") }.isSuccess
        }
        assertTrue(back)
    }

    @Test
    fun `going back shows the same place in the list`() {
        openMusic()
        addSongs(60)
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(40)
        click("Add music")
        label("Back").performClick()
        see("Song 040")
    }

    @Test
    fun `a run starts pauses finishes and shows in the calendar`() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS,
        )
        app("Run")
        click("Start run")
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Pause run").fetchSemanticsNodes().isNotEmpty() }
        rule.shot("FlowRun")
        assertEquals(RunService::class.java.name, generateSequence { shadowOf(testContext as Application).nextStartedService }.last().component?.className)
        // The run goes on after a visit to the settings.
        label("Home screen").performClick()
        app("Settings")
        label("Home screen").performClick()
        see("Back to run")
        rule.shot("FlowHome")
        click("Back to run")
        click("Pause run")
        label("Hold to finish").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onRoot().performTouchInput { up() }
        see("Run saved")
        rule.shot("FlowSummary")
        click("Home")
        app("Calendar")
        rule.waitForIdle()
        assertEquals(1, runBlocking { testContext.graph.runs.runs.first() }.size)
    }

    @Test
    fun `a run without a goal finishes with a short tap`() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS,
        )
        app("Run")
        click("Free")
        click("Start run")
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Pause run").fetchSemanticsNodes().isNotEmpty() }
        click("Pause run")
        label("Hold to finish").performTouchInput { click() }
        see("Finish this run?")
        rule.shot("FlowFinish")
        click("Finish run")
        see("Run saved")
        assertEquals(GoalType.Free, runBlocking { testContext.graph.runs.runs.first() }.single().goalType)
    }

    /** The transition only moves the drawing. Rebuilding the screen every frame would stutter on a phone. */
    @OptIn(InternalComposeTracingApi::class)
    @Test
    fun `transitions do not rebuild the screen every frame`() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS,
        )
        held()
        val built = HashMap<String, Int>()
        Composer.setTracer(object : CompositionTracer {
            override fun isTraceInProgress() = true
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) { built.merge(info.substringBefore(" ("), 1, Int::plus) }
            override fun traceEventEnd() = Unit
        })
        try {
            app("Run")
            see("Start run")
            val opened = built["dev.kipmusic.ui.Apps"] ?: 0
            assertTrue(opened in 1..8, "$opened rebuilds while opening")
            built.clear()
            click("Start run")
            rule.waitUntil(15_000) { rule.onAllNodesWithText("Cancel").fetchSemanticsNodes().isNotEmpty() }
            val turned = built["dev.kipmusic.ui.Stage"] ?: 0
            assertTrue(turned in 1..12, "$turned rebuilds while turning")
        } finally {
            Composer.setTracer(null)
        }
    }

    @Test
    fun `the size choice shrinks the screen and is kept`() {
        fun height() = rule.onAllNodesWithText("Goals").onFirst().fetchSemanticsNode().size.height
        app("Settings")
        see("Goals")
        click("Large")
        settle("did not grow") { runBlocking { testContext.graph.store.settings.first().size } == ScreenSize.Large }
        rule.waitForIdle()
        val large = height()
        click("Small")
        settle("did not shrink") { runBlocking { testContext.graph.store.settings.first().size } == ScreenSize.Small }
        rule.waitForIdle()
        assertTrue(height() < large * .85, "${height()} / $large")
    }

    @Test
    fun `the back key stops the countdown and no run starts`() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS,
        )
        app("Run")
        click("Start run")
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Cancel").fetchSemanticsNodes().isNotEmpty() }
        back()
        see("Start run")
        assertNull(testContext.graph.run.now.value)
    }

    @Test
    fun `the run starts even if the screen turns off during the countdown`() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS,
        )
        app("Run")
        click("Start run")
        // A service cannot start from the background, so it starts when the key is pressed.
        rule.waitUntil(8_000) { shadowOf(testContext as Application).peekNextStartedService()?.component?.className == RunService::class.java.name }
        assertNull(testContext.graph.run.now.value)
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        // With the screen off drawing stops while time goes on.
        settle("the run did not start") { testContext.graph.run.now.value != null }
        assertFalse(testContext.graph.run.starting.value)
    }

    @Test
    fun `changing the language changes every text`() {
        app("Settings")
        see("Language")
        rule.onNodeWithText("Language").performScrollTo()
        click("Language")
        click("Deutsch")
        see("Sprache")
    }

    @Test
    fun `a cancelled character goes back and a chosen one is kept`() {
        val before = runBlocking { testContext.graph.store.settings.first().look }
        val other = rule.activity.resources.getStringArray(R.array.o_Hair)[(Pick.Hair.options.indexOf(before[Pick.Hair]) + 1) % 3]
        fun choose() {
            label("Hair").performClick()
            click(other)
        }
        app("Character")
        choose()
        click("Cancel")
        rule.waitUntil(8_000) { rule.onAllNodesWithText("Cancel").fetchSemanticsNodes().isEmpty() }
        app("Character")
        see("Cancel")
        assertEquals(before, runBlocking { testContext.graph.store.settings.first().look })
        choose()
        label("Save").performClick()
        rule.waitForIdle()
        settle("the character was not saved") { runBlocking { testContext.graph.store.settings.first().look } != before }
    }

    @Test
    fun `the measures of the character are kept once saved`() {
        app("Character")
        click("Body")
        label("Increase: Height").performScrollTo().performClick()
        label("Increase: Age").performScrollTo().performClick()
        rule.onNodeWithText("Male").performScrollTo().performClick()
        label("Save").performClick()
        home()
        var kept = dev.kipmusic.core.Body()
        runCatching { settle("wait") { kept = runBlocking { testContext.graph.store.settings.first() }.body; kept.sex == dev.kipmusic.core.Sex.Male } }
        assertEquals(dev.kipmusic.core.Body(173, 70.0, 31, dev.kipmusic.core.Sex.Male), kept)
    }

    @Test
    fun `water is added and deleted`() {
        app("Water")
        rule.waitUntil(8_000) { rule.onAllNodesWithText("Glass", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Glass", substring = true).performClick()
        settle("water was not added") { runBlocking { testContext.graph.water.all.first() }.size == 1 }
        see("Water added")
    }

    private fun allow(vararg more: String) = shadowOf(testContext as Application).grantPermissions(
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS, *more,
    )

    private fun otherApp() {
        click("Music")
        click("Another app")
        click("Done")
        rule.waitUntil(8_000) { rule.onAllNodesWithText("Done").fetchSemanticsNodes().isEmpty() }
    }

    private fun startRun() {
        app("Run")
        click("Start run")
        running()
    }

    /** The turn and the countdown take longer than other steps. */
    private fun running() = rule.waitUntil(15_000) { rule.onAllNodesWithText("Pause run").fetchSemanticsNodes().isNotEmpty() }

    private fun gone(text: String) = rule.onAllNodesWithContentDescription(text).fetchSemanticsNodes().isEmpty()

    @Test
    fun `new run in the calendar returns to the run in progress`() {
        allow()
        startRun()
        label("Home screen").performClick()
        app("Calendar")
        see("New run")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("New run").performClick()
        repeat(12) {
            rule.mainClock.advanceTimeBy(50)
            assertTrue(rule.onAllNodesWithText("Start run").fetchSemanticsNodes().isEmpty(), "the new run screen opened")
            assertTrue(awayFromHome(), "home was visible")
        }
        rule.mainClock.autoAdvance = true
        see("Pause run")
    }

    @Test
    fun `a run can wait for the music of another app and the next one offers it again`() {
        allow()
        app("Run")
        otherApp()
        click("Start run")
        label("Open music app")
        assertTrue(runBlocking { testContext.graph.store.settings.first() }.otherApp)
    }

    @Test
    fun `home opens during a run while another app plays`() {
        allow()
        org.robolectric.Shadows.shadowOf(testContext.getSystemService(android.media.AudioManager::class.java)).setIsMusicActive(true)
        app("Run")
        otherApp()
        click("Start run")
        running()
        label("Pause music")
        label("Home screen").performClick()
        home()
        see("Back to run")
        rule.onRoot().captureToImage()
        click("Back to run")
        label("Pause music")
    }

    @Test
    fun `music added during a run is played and the back key returns to the run`() {
        allow()
        startRun()
        label("Add music").performClick()
        see("Playlist")
        rule.onNodeWithText("Go to songs").assertDoesNotExist()
        runBlocking { testContext.graph.songs.add(song("s", "Song 000")) }
        click("Go to songs")
        see("Song 000")
        rule.waitForIdle()
        back()
        running()
    }

    @Test
    fun `the back key on home returns to the run`() {
        allow()
        startRun()
        label("Home screen").performClick()
        home()
        openMusic()
        back()
        home()
        back()
        running()
    }

    @Test
    fun `the camera returns to the run without showing home`() {
        allow()
        startRun()
        label("Take a photo or video").performClick()
        label("Close")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        label("Close").performClick()
        repeat(8) {
            rule.mainClock.advanceTimeBy(50)
            assertTrue(awayFromHome(), "home was visible")
        }
        // In the middle of a run the transition is short.
        rule.mainClock.advanceTimeBy(900)
        assertTrue(gone("Close"), "the transition took too long")
        rule.mainClock.autoAdvance = true
        see("Pause run")
    }

    @Test
    fun `the turn between phone and run follows the chosen speed`() {
        held()
        allow()
        startRun()
        fun back(pace: TurnPace): Int {
            runBlocking { testContext.graph.store.change { it.copy(turnPace = pace) } }
            label("Take a photo or video").performClick()
            label("Close")
            rule.waitForIdle()
            rule.mainClock.autoAdvance = false
            label("Close").performClick()
            var steps = 0
            while (!gone("Close") && steps < 60) { rule.mainClock.advanceTimeBy(50); steps++ }
            rule.mainClock.autoAdvance = true
            see("Pause run")
            return steps * 50
        }
        val (fast, normal, slow) = listOf(TurnPace.Fast, TurnPace.Normal, TurnPace.Slow).map(::back)
        assertTrue(fast < normal - 200 && normal < slow - 200, "$fast $normal $slow")
    }

    @Test
    fun `the turn speed is chosen in the settings`() {
        app("Settings")
        see("Fast")
        rule.onNodeWithText("Fast").performScrollTo()
        click("Fast")
        settle("speed not kept") { runBlocking { testContext.graph.store.settings.first().turnPace } == TurnPace.Fast }
    }

    @Test
    fun `the first person view can be turned on`() {
        app("Settings")
        label("First person view").performClick()
        settle("not kept") { runBlocking { testContext.graph.store.settings.first().firstPerson } }
        label("Home screen").performClick()
        home()
        rule.waitForIdle()
        val all = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val app = rule.onNodeWithTag("home").fetchSemanticsNode().boundsInRoot
        assertTrue(app.width < all.width * .9f, "$app $all")
    }

    @Test
    fun `the profile opens from the first page`() {
        label("Profile").performClick()
        see("Records")
        back()
        home()
    }

    private fun classic() {
        runBlocking { testContext.graph.store.change { it.copy(style = AppStyle.Classic, firstPerson = true) } }
        rule.waitUntil(8_000) { rule.onAllNodes(isTab).fetchSemanticsNodes().size == 5 }
    }

    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private fun tab(name: String) {
        rule.onNode(isTab and hasText(name)).performClick()
        rule.waitUntil(8_000) { rule.onAllNodes(isTab and hasText(name) and isSelected()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `without a choice the app has the classic style`() {
        runBlocking { testContext.graph.store.change { dev.kipmusic.data.Settings(welcomed = true, tips = false) } }
        rule.waitUntil(8_000) { rule.onAllNodes(isTab).fetchSemanticsNodes().size == 5 }
    }

    @Test
    fun `after a reset the setup leads to the first run`() {
        runBlocking { testContext.graph.store.reset() }
        see("Welcome to kipmusic")
        // The screen of a run asked for meanwhile waits behind it.
        click("Start")
        see("About you")
        back()
        see("Welcome to kipmusic")
        click("Start")
        label("Your name").performTextInput("Ada")
        click("Continue")
        see("Choose your character")
        rule.activityRule.scenario.recreate()
        see("Choose your character")
        repeat(3) { click("Skip") }
        see("You are ready, Ada")
        click("Start the first run")
        see("Start run")
        assertEquals("Ada", runBlocking { testContext.graph.store.settings.first() }.name)
        // The new screen explains itself.
        see("Goal")
        repeat(2) { click("Next") }
        click("Done")
        settle("the guide forgot") { "Setup" in runBlocking { testContext.graph.store.settings.first() }.toured }
        rule.onNodeWithText("Done").assertDoesNotExist()
        back()
        see("Profile")
        click("Turn off all")
        settle("the guide goes on") { !runBlocking { testContext.graph.store.settings.first() }.tips }
    }

    @Test
    fun `the setup can end on the first page`() {
        runBlocking { testContext.graph.store.reset() }
        click("Start")
        repeat(4) { click("Skip") }
        click("Go to the first page")
        home()
        assertTrue(runBlocking { testContext.graph.store.settings.first() }.welcomed)
    }

    @Test
    fun `the classic style has its menus at the bottom`() {
        classic()
        rule.shot("ClassicHome")
        rule.onNodeWithContentDescription("Home screen").assertDoesNotExist()
        for ((name, seen) in listOf("Run" to "New run", "Music" to "Add music", "Calendar" to "New run", "More" to "Gallery")) {
            tab(name)
            see(seen)
            rule.shot("Classic$name")
            // The first page of a menu has nothing to go back to.
            rule.onNodeWithContentDescription("Back").assertDoesNotExist()
        }
        for (name in listOf("Profile", "Player", "Gallery", "Awards", "Podcast", "Water", "Settings", "About")) {
            click(name)
            label("Back")
            rule.onNode(isTab and hasText("More")).assertIsSelected()
            rule.shot("ClassicMore$name")
            label("Back").performClick()
            see("Podcast")
        }
        click("Progress")
        see("No runs in this time. Every run makes a hill here.")
        label("Back").performClick()
        see("Podcast")
        back()
        home()
    }

    @Test
    fun `the home screen of the phone keeps its icons`() {
        // A backup may bring the other style back meanwhile.
        asHome()
        runBlocking { testContext.graph.store.change { it.copy(style = AppStyle.Classic) } }
        settle("not kept") { runBlocking { testContext.graph.store.settings.first().style } == AppStyle.Classic }
        rule.waitForIdle()
        see("Apps")
        assertEquals(0, rule.onAllNodes(isTab).fetchSemanticsNodes().size)
    }

    @Test
    fun `the menus are swiped through`() {
        classic()
        fun drag(x: Float) {
            // The free ground beside the title of a page.
            rule.onRoot().performTouchInput { down(percentOffset(.5f, .7f)); repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(x / 10, 0f), 40) }; advanceEventTime(300); up() }
            rule.waitForIdle()
        }
        fun open(name: String) = rule.waitUntil(8_000) { rule.onAllNodes(isTab and hasText(name) and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        drag(400f)
        open("Home")
        for (name in listOf("Music", "Run", "Calendar", "More")) { drag(-400f); open(name) }
        drag(-400f)
        open("More")
        drag(400f)
        open("Calendar")
        // Only the first page of a menu moves.
        tab("More")
        click("Water")
        drag(400f)
        open("More")
        see("Water")
    }

    @Test
    fun `the page before is seen behind the player that is pulled down`() {
        classic()
        tab("More")
        click("Player")
        see("Add music")
        val root = rule.onRoot()
        root.performTouchInput { down(center); repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, 30f), 40) }; advanceEventTime(300) }
        rule.waitForIdle()
        rule.shot("PlayerPulled")
        root.performTouchInput { repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, 30f), 40) }; advanceEventTime(300); up() }
        rule.waitUntil(8_000) { rule.onAllNodes(isTab and hasText("More") and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        root.performTouchInput { down(center); repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(12f, 0f), 40) }; advanceEventTime(300) }
        rule.waitForIdle()
        rule.shot("MenuSwiped")
        root.performTouchInput { up() }
    }

    @Test
    fun `music is started from home and controlled on every other page`() {
        classic()
        runBlocking { repeat(3) { testContext.graph.songs.add(song("s$it", "Song %03d".format(it))) } }
        val start = "Start music, 3 songs, shuffled"
        rule.waitUntil(8_000) { rule.onAllNodesWithContentDescription(start).fetchSemanticsNodes().size == 1 }
        tab("Calendar")
        rule.waitUntil(8_000) { rule.onAllNodesWithContentDescription(start).fetchSemanticsNodes().size == 1 }
        tab("Music")
        rule.waitUntil(8_000) { rule.onAllNodesWithContentDescription(start).fetchSemanticsNodes().size == 1 }
        tab("More")
        click("Player")
        rule.waitUntil(8_000) { rule.onAllNodesWithContentDescription(start).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a playlist shared into the app opens at once`() {
        rule.activityRule.scenario.onActivity { androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, android.content.Intent().putExtra(android.content.Intent.EXTRA_TEXT, "https://music.youtube.com/playlist?list=PL0123456789abc")) }
        rule.waitUntil(8_000) { testContext.graph.finder.now.value != dev.kipmusic.device.Finding.Nothing }
        rule.waitUntil(8_000) { awayFromHome() }
        back()
        see("Where should the music come from?")
        rule.activityRule.scenario.onActivity { androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, android.content.Intent().putExtra(android.content.Intent.EXTRA_TEXT, "https://youtu.be/dQw4w9WgXcQ")) }
        see("One song")
        see("https://youtu.be/dQw4w9WgXcQ")
    }

    @Test
    fun `without the first person view the app fills the screen`() {
        // It is off until it is asked for.
        val all = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val app = rule.onNodeWithTag("home").fetchSemanticsNode().boundsInRoot
        assertTrue(app.width > all.width * .98f, "$app $all")
        rule.shot("Plain")
        // The run opens without the long turn.
        allow()
        startRun()
        label("Take a photo or video").performClick()
        label("Close")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        label("Close").performClick()
        rule.mainClock.advanceTimeBy(300)
        rule.shot("PlainTurn")
        rule.mainClock.advanceTimeBy(300)
        rule.mainClock.autoAdvance = true
        see("Pause run")
        label("Home screen").performClick()
        see("Back to run")
        rule.waitForIdle()
        rule.shot("PlainHomeRun")
    }

    /** What is drawn, small and grey. */
    private fun picture(): IntArray {
        val image = rule.onRoot().captureToImage().asAndroidBitmap()
        val small = android.graphics.Bitmap.createScaledBitmap(image, 60, 130, true)
        return IntArray(60 * 130).also { small.getPixels(it, 0, 60, 0, 0, 60, 130) }.map { (it shr 16 and 255) + (it shr 8 and 255) + (it and 255) }.toIntArray()
    }

    @Test
    fun `nothing jumps between the start key and the run`() {
        allow()
        app("Run")
        see("Start run")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Start run").performClick()
        var last = picture()
        val jumps = ArrayList<Float>()
        var after = 0
        while (after < 20 && jumps.size < 200) {
            rule.mainClock.advanceTimeBy(32)
            shadowOf(android.os.Looper.getMainLooper()).idle()
            val now = picture()
            jumps += now.indices.sumOf { kotlin.math.abs(now[it] - last[it]) } / 3f / now.size
            last = now
            if (rule.onAllNodesWithText("Pause run").fetchSemanticsNodes().isNotEmpty()) after++
        }
        rule.mainClock.autoAdvance = true
        assertEquals(20, after)
        // A soft change grows and fades over several pictures. A jump stands alone.
        val alone = jumps.indices.map { jumps[it] - maxOf(jumps.getOrElse(it - 1) { 0f }, jumps.getOrElse(it + 1) { 0f }) }
        assertTrue(alone.max() < 3f, "step ${alone.indexOf(alone.max())}: ${alone.max()}")
        assertTrue(jumps.max() < 18f, "step ${jumps.indexOf(jumps.max())}: ${jumps.max()}")
    }

    @Test
    fun `weather picked for the scene is not written to the run`() {
        allow()
        runBlocking { testContext.graph.store.change { it.copy(stage = it.stage.copy(weather = dev.kipmusic.core.Weather.Rain)) } }
        startRun()
        click("Pause run")
        label("Hold to finish").performTouchInput { click() }
        click("Finish run")
        see("Run saved")
        assertEquals("", runBlocking { testContext.graph.runs.runs.first() }.single().weather)
    }

    @Test
    fun `nothing shows through an opening screen`() {
        home()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onAllNodesWithText("Run").onLast().performClick()
        rule.mainClock.advanceTimeBy(240)
        val map = rule.onRoot().captureToImage().toPixelMap()
        val water = Color(0xFF9FD5F5)
        var seen = 0
        for (y in map.height / 3 until map.height * 2 / 3 step 3) for (x in 0 until map.width step 3) if (map[x, y] == water) seen++
        assertEquals(0, seen)
    }

    @Test
    fun `a saved episode is announced on screen`() {
        allow(Manifest.permission.RECORD_AUDIO)
        startRun()
        label("Record podcast").performClick()
        click("Finish and save")
        see("Episode saved")
        rule.shot("EpisodeNotice")
    }

    @Test
    fun `the icon changes when the app is left`() {
        val pink = dev.kipmusic.data.IconLook(dev.kipmusic.data.IconShoe.Pink)
        fun listed() = testContext.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(testContext.packageName), 0).map { it.activityInfo.name }
        testContext.graph.icon.choose(pink)
        rule.waitForIdle()
        assertEquals(listOf("dev.kipmusic.MainActivity"), listed())
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        assertEquals(listOf(pink.door), listed())
    }
}
