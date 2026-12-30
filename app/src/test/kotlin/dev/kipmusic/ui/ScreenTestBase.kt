package dev.kipmusic.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import java.time.Instant
import java.time.ZoneId
import dev.kipmusic.core.Dst
import dev.kipmusic.core.weekOf
import dev.kipmusic.core.worldOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.kipmusic.PHONE
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Repeat
import dev.kipmusic.core.Sun
import dev.kipmusic.data.Settings
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.song
import dev.kipmusic.testContext
import dev.kipmusic.ui.scene.SceneKit
import dev.kipmusic.ui.scene.SceneState
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime

/** The drawings are read once for all tests. */
internal val Kit by lazy { SceneKit.load(testContext, kotlinx.coroutines.Dispatchers.Unconfined) }

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenTestBase {
    @get:Rule
    val rule = createComposeRule()

    protected val a = song("a", "Morning Frost", id = 1)

    protected val today: LocalDateTime = LocalDateTime.of(2026, 12, 28, 18, 40)
    /** A week without a run. */
    protected val quiet = weekOf(emptyList(), today.toLocalDate())

    protected val scene = SceneState().apply {
        kit = Kit
        sun = Sun(8.4, 17.7)
        hour = 13.2
        animated = false
    }

    /** Shows the screen between the menus. With [bare] it has the whole phone. */
    protected fun phone(settings: Settings = Settings(), bare: Boolean = false, content: @Composable () -> Unit) = design(settings) {
        AppFrame(if (bare) null else Tab.Home, {}, null, content = content)
    }

    /** Shows the first page. */
    protected fun home(settings: Settings = Settings(), content: @Composable () -> Unit) = design(settings) { AppFrame(Tab.Home, {}, null, front = true, content = content) }

    protected fun design(settings: Settings = Settings(), content: @Composable () -> Unit) = rule.setContent {
        CompositionLocalProvider(
            LocalScene provides scene, LocalAnimated provides false, LocalFmt provides Fmt(LocalResources.current, settings, today),
        ) { DesignSize(content) }
    }

    /** Shows the whole screen with settings that change. */
    @Composable
    protected fun Dressed(settings: Settings, content: @Composable () -> Unit) = CompositionLocalProvider(
        LocalScene provides scene, LocalAnimated provides false, LocalFmt provides Fmt(LocalResources.current, settings, today),
    ) { DesignSize(content) }

    /** Touches a key of the page. The menus at the bottom can have the same name. */
    protected fun click(text: String) {
        val alone = rule.onAllNodesWithText(text).fetchSemanticsNodes().size == 1
        (if (alone) rule.onNodeWithText(text) else rule.onNode(hasText(text) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab).not())).performClick()
    }
}

/** Time and place without a known location. */
val HERE = worldOf(null, Dst.Auto, ZoneId.of("Europe/Istanbul"), null, Instant.EPOCH)

/** Writes down the commands in order. */
class SaidCommands : PlayerCommands {
    val said = mutableListOf<String>()
    override fun play(list: ListRef, songId: Long) { said += "play $list $songId" }
    override fun toggle() { said += "toggle" }
    override fun next() { said += "next" }
    override fun previous() { said += "previous" }
    override fun previousSong() { said += "previous song" }
    override fun seekTo(ms: Long) { said += "seek $ms" }
    override fun setShuffle(on: Boolean) { said += "shuffle $on" }
    override fun setRepeat(repeat: Repeat) { said += "repeat $repeat" }
    override fun toggleFavorite() { said += "favorite" }
}
