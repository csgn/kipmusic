package dev.kipmusic.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.kipmusic.PHONE
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Repeat
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.song
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenTestBase {
    @get:Rule
    val rule = createComposeRule()

    protected val a = song("a", "Sabah Ayazı", id = 1)

    protected fun click(text: String) = rule.onNodeWithText(text).performClick()
}

/** Gelen komutları sırayla yazar. */
class SaidCommands : PlayerCommands {
    val said = mutableListOf<String>()
    override fun play(list: ListRef, songId: Long) { said += "play $list $songId" }
    override fun toggle() { said += "toggle" }
    override fun next() { said += "next" }
    override fun previous() { said += "previous" }
    override fun seekTo(ms: Long) { said += "seek $ms" }
    override fun setShuffle(on: Boolean) { said += "shuffle $on" }
    override fun setRepeat(repeat: Repeat) { said += "repeat $repeat" }
    override fun toggleFavorite() { said += "favorite" }
}
