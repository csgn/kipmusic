package dev.kipmusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import dev.kipmusic.data.OwnMix
import dev.kipmusic.data.Preset
import dev.kipmusic.data.Sound
import dev.kipmusic.data.Tag
import dev.kipmusic.shot
import org.junit.Test
import kotlin.test.assertEquals

class SoundScreenTest : ScreenTestBase() {
    private var sound by mutableStateOf(Sound())
    private val hills = Tag(3, "hills")

    private fun show(first: Sound = Sound(), tags: List<Tag> = listOf(hills, Tag(4, "slow")), heard: Tag? = null) {
        sound = first
        design { SoundScreen(sound, tags, heard, { sound = it(sound) }, {}) }
    }

    @Test
    fun `a preset is chosen, changed and saved under a name`() {
        show()
        rule.shot("Sound")
        click("Energy")
        assertEquals(Preset.Energy.name, sound.chosen)
        rule.onNodeWithContentDescription("Mid").assert(hasStateDescription("−2 dB")).performSemanticsAction(SemanticsActions.SetProgress) { it(4f) }
        rule.onNodeWithText("No name yet").assertIsSelected()
        rule.shot("SoundDraft")
        click("Save this mix")
        rule.onNodeWithContentDescription("Name").performTextInput("Race day")
        click("Save")
        assertEquals(listOf(OwnMix(1, "Race day", listOf(6, 1, 4, 3, 5))), sound.own)
        rule.onNodeWithText("Race day").assertIsSelected()
        click("Delete Race day")
        assertEquals(emptyList(), sound.own)
        assertEquals(listOf(6, 1, 4, 3, 5), sound.forSong(emptySet()))
    }

    @Test
    fun `a band follows the finger`() {
        show()
        rule.onNodeWithContentDescription("Low").performTouchInput { down(center); repeat(8) { moveBy(Offset(0f, -height / 8f)) }; up() }
        assertEquals(listOf(0, 10, 0, 0, 0), sound.forSong(emptySet()))
        rule.onNodeWithContentDescription("Low").performTouchInput { down(bottomCenter); up() }
        rule.waitForIdle()
        assertEquals(listOf(0, -10, 0, 0, 0), sound.forSong(emptySet()))
    }

    @Test
    fun `a tag gets its own mix`() {
        show(Sound(own = listOf(OwnMix(1, "Race day", listOf(1, 2, 3, 4, 5)))), heard = null)
        click("hills")
        rule.shot("SoundTag")
        rule.onNodeWithText("Sound of “hills”").assertIsDisplayed()
        rule.onAllNodes(androidx.compose.ui.test.hasText("Race day"))[1].performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(mapOf(3L to "own:1"), sound.byTag)
    }

    @Test
    fun `it says when the song that plays has the mix of a tag`() {
        show(Sound().forTag(3, Preset.Bass.name), heard = hills)
        rule.onNodeWithText("The song that plays has the tag “hills” and sounds like this: Bass").assertIsDisplayed()
        rule.shot("SoundHeard")
    }

    @Test
    fun `without a tag it says where they come from`() {
        show(tags = emptyList())
        rule.onNodeWithText("Give a song a tag in the music list", substring = true).assertExists()
    }
}
