package dev.kipmusic

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.res.Configuration
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import dev.kipmusic.device.PlaybackService
import java.io.File
import java.util.Locale
import java.util.Random
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Presses keys of the real app at random. It may never crash, stand still without a way out or leave by itself. The same seed walks the same way. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WalkTest {
    @get:Rule(order = 0)
    val noService = object : ExternalResource() {
        override fun before() {
            shadowOf(testContext as Application).declareComponentUnbindable(ComponentName(testContext, PlaybackService::class.java))
            testContext.graph.updates.client = dev.kipmusic.device.ReleaseClient { throw java.io.FileNotFoundException() }
            runBlocking { testContext.graph.store.change { it.copy(welcomed = true, tips = false) } }
        }
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun booted() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.RECORD_AUDIO,
        )
        rule.waitUntil(20_000) { rule.onAllNodesWithText("kipmusic").fetchSemanticsNodes().isEmpty() && rule.onAllNodesWithTag("home").fetchSemanticsNodes().isNotEmpty() }
        runBlocking { repeat(5) { testContext.graph.songs.add(song("s$it", "Song $it")) } }
    }

    private fun all(node: SemanticsNode, into: MutableList<SemanticsNode>) { into += node; node.children.forEach { all(it, into) } }

    private fun nodes(): List<SemanticsNode> = rule.onAllNodes(isRoot()).fetchSemanticsNodes().last().let { root -> mutableListOf<SemanticsNode>().also { all(root, it) } }

    private fun name(node: SemanticsNode): String = mutableListOf<SemanticsNode>().also { all(node, it) }
        .mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: it.config.getOrNull(SemanticsProperties.Text)?.joinToString() }.joinToString(" ").take(40)

    /** The map is drawn by a library of the phone, it is missing here. */
    private val maps by lazy { 
        // A walk may change the language on its way.
        listOf("en", "tr", "de", "es").flatMap { language ->
            val there = testContext.createConfigurationContext(Configuration(testContext.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) })
            listOf(R.string.trail, R.string.change_trail).map(there::getString)
        }.toSet()
    }

    private fun walk(seed: Long, steps: Int = 170) {
        val random = Random(seed)
        // Half of the walks have the phone in the hand, and a third the menus at the bottom.
        runBlocking { testContext.graph.store.change { it.copy(tips = seed % 2 == 0L) } }
        // One walk in three begins with the setup.
        if (seed % 3 == 0L) runBlocking { testContext.graph.store.reset() }
        val log = mutableListOf<String>()
        val pressed = HashMap<String, Int>()
        try {
            repeat(steps) { step ->
                val seen = nodes()
                val keys = seen.filter { it.config.getOrNull(SemanticsActions.OnClick) != null && it.boundsInRoot.width > 2 && it.boundsInRoot.height > 2 && name(it) !in maps }
                if (keys.isEmpty()) {
                    log += "$step no keys"
                    // Only the count down and the splash have none for a moment.
                    rule.waitUntil(12_000) { rule.mainClock.advanceTimeBy(100); nodes().any { it.config.getOrNull(SemanticsActions.OnClick) != null } }
                    return@repeat
                }
                val root = rule.onAllNodes(isRoot()).let { it[it.fetchSemanticsNodes().lastIndex] }
                val dice = random.nextInt(20)
                when {
                    dice == 0 && listOf("home", "welcome").all { rule.onAllNodesWithTag(it).fetchSemanticsNodes().isEmpty() } -> { log += "$step back"; rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() } }
                    dice == 1 -> { log += "$step recreate"; rule.activityRule.scenario.recreate() }
                    dice in 2..4 -> {
                        val up = random.nextBoolean()
                        log += "$step swipe $up"
                        root.performTouchInput { swipe(Offset(centerX, height * if (up) .75f else .35f), Offset(centerX, height * if (up) .35f else .75f), 150) }
                    }
                    else -> {
                        // What was pressed least is preferred, so the walk gets everywhere.
                        val least = keys.minOf { pressed[name(it)] ?: 0 }
                        val key = keys.filter { (pressed[name(it)] ?: 0) <= least + 1 }.let { it[random.nextInt(it.size)] }
                        val name = name(key)
                        pressed.merge(name, 1, Int::plus)
                        log += "$step press $name"
                        val at = key.boundsInRoot.center
                        root.performTouchInput { if (dice == 5 || name.startsWith("Hold")) longClick(at, 1_000) else click(at) }
                    }
                }
                rule.mainClock.advanceTimeBy(300)
                rule.waitForIdle()
                assertTrue(!rule.activity.isFinishing, "the app left by itself")
            }
        } catch (problem: Throwable) {
            throw AssertionError("seed $seed after:\n" + log.takeLast(14).joinToString("\n"), problem)
        } finally {
            File("build/audit").mkdirs()
            File("build/audit/walk-$seed.txt").writeText("${log.size} steps, ${pressed.size} keys\n" + log.joinToString("\n"))
        }
    }

    @Test fun `a first walk`() = walk(1)
    @Test fun `a second walk`() = walk(2)
    @Test fun `a third walk`() = walk(3)
    @Test @Config(qualifiers = "tr-rTR-w360dp-h640dp-xhdpi") fun `a walk in turkish on a short phone`() = walk(4)
    @Test fun `a fifth walk`() = walk(5)
    @Test fun `a sixth walk`() = walk(6)
}
