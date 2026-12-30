package dev.kipmusic.ui

import dev.kipmusic.ui.scene.SceneState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.Album
import dev.kipmusic.data.AlbumSong
import dev.kipmusic.data.Mood
import dev.kipmusic.data.MoodTag
import dev.kipmusic.data.Lists
import dev.kipmusic.data.Music
import dev.kipmusic.data.Song
import dev.kipmusic.data.SongTag
import dev.kipmusic.data.Tag
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.shot
import dev.kipmusic.song
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibraryScreenTest : ScreenTestBase() {
    private val commands = SaidCommands()
    private var lists = Lists()
    private var back: OnBackPressedDispatcher? = null
    private var undoCount by mutableStateOf(1)
    private var undoable by mutableStateOf<Long?>(null)
    private val events = mutableListOf<String>()
    private val songs = listOf(
        a, song("b", "Long Road", "Sea Collective", 254, id = 2), song("c", "Last Mile", "Side Street", 198, id = 3),
        song("d", "After the Bridge", "Blue Curtain", 231, id = 4), song("e", "Uphill", "North Line", 205, id = 5),
        song("f", "Night Shift", "Side Street", 243, id = 6), song("g", "Tailwind", "Blue Curtain", 226, id = 7),
    ) + List(5) { song("x$it", "Shoreline $it", "Sea Collective", 200, id = 8L + it) }

    private fun show(songs: List<Song>?, playing: Song? = null) = rule.setContent {
        CompositionLocalProvider(LocalScene provides SceneState()) {
            back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            LibraryScreen(
                songs?.let { Music(it, lists) }, undoable, PlayerUi(song = playing, playing = playing != null), commands,
                LibraryActions(
                    add = { events += "add" }, openPlayer = { events += "player" }, openList = { events += "open ${it.name}" },
                    delete = { events += "delete ${it.joinToString()}"; undoCount = it.size; undoable = it.last() }, undo = { events += "undo $it"; undoable = null },
                    favorite = { ids, on -> events += "favorite ${ids.joinToString()} $on" }, setTag = { ids, tag, on -> events += "tag ${ids.joinToString()} $tag $on" },
                    newTag = { ids, name -> events += "newtag ${ids.joinToString()} $name" }, setAlbum = { ids, album, on -> events += "album ${ids.joinToString()} $album $on" },
                    moveTo = { ids, album -> events += "move ${ids.joinToString()} to $album" },
                    newAlbum = { name, _, ids, move -> events += "newalbum $name $ids $move" }, download = { all -> events += "download ${all.map { it.id }}" }, newMood = { name, _, tags -> events += "newmood $name $tags" },
                ),
                undoCount,
            )
        }
    }

    private fun openMenu(song: Song) = rule.onNodeWithContentDescription("Options: ${song.title}").performClick()

    @Test
    fun `the song row and mini player are visible`() {
        show(songs, playing = a)
        rule.onNodeWithText("12 songs, all on this phone").assertIsDisplayed()
        rule.shot("Library")
        rule.onNodeWithContentDescription("Open player: Morning Frost").performClick()
        rule.onNodeWithContentDescription("Pause music").performClick()
        click("Long Road")
        click("Add music")
        assertEquals(listOf("player", "add"), events)
        assertEquals(listOf("toggle", "play All 2"), commands.said)
    }

    @Test
    fun `an empty library shows the way`() {
        show(emptyList())
        rule.onNodeWithText("No music yet.", substring = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("Play music").assertDoesNotExist()
    }

    @Test
    fun `the empty text does not flash while loading`() {
        show(null)
        rule.onNodeWithText("No music yet.", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a long title stays on one line and the time in place`() {
        show(listOf(song("u", "W".repeat(120), "", id = 1)))
        rule.onNodeWithText("3:37").assertIsDisplayed()
        rule.shot("LibraryLong")
    }

    @Test
    fun `a deleted song is brought back`() {
        show(songs)
        openMenu(a)
        rule.shot("LibraryOptions")
        click("Delete song")
        assertEquals(listOf("delete 1"), events)
        rule.onNodeWithText("Song deleted").assertIsDisplayed()
        click("Undo")
        assertEquals("undo 1", events.last())
        rule.onNodeWithText("Song deleted").assertDoesNotExist()
    }

    @Test
    fun `a song becomes a favourite from its options`() {
        show(listOf(a, a.copy(id = 2, title = "Long Road", favorite = true)))
        openMenu(a)
        click("Add to favourites")
        rule.onNodeWithContentDescription("Close").performTouchInput { click(topCenter) }
        rule.onNodeWithContentDescription("Options: Long Road").performClick()
        click("Remove from favourites")
        assertEquals(listOf("favorite 1 true", "favorite 2 false"), events)
        assertTrue(commands.said.isEmpty())
    }

    private val full = Lists(
        listOf(Tag(1, "Tempo"), Tag(2, "Long run")), listOf(SongTag(1, 1), SongTag(3, 1), SongTag(2, 2)),
        listOf(Album(1, "Coast road", 0xFF7A59), Album(2, "Sunday long run", 0x6E97FF)), listOf(AlbumSong(1, 1, 0), AlbumSong(2, 1, 0), AlbumSong(1, 2, 1)),
        listOf(Mood(1, "Interval", 0xFFD23F)), listOf(MoodTag(1, 1)),
    )

    @Test
    fun `choosing a tag leaves only its songs`() {
        lists = full
        show(songs)
        click("Tempo")
        rule.onNodeWithText("Last Mile").assertIsDisplayed()
        rule.onNodeWithText("Long Road").assertDoesNotExist()
        rule.onNodeWithText("North Line. Tempo").assertIsDisplayed()
    }

    @Test
    fun `a song shows in two albums and is removed from one`() {
        lists = full
        show(songs)
        openMenu(a)
        rule.shot("Song")
        rule.onNodeWithText("Sunday long run").assertIsSelected().performClick()
        assertEquals("album 1 2 false", events.last())
        rule.onAllNodesWithText("Long run").onLast().assertIsNotSelected().performClick()
        assertEquals("tag 1 2 true", events.last())
    }

    @Test
    fun `a new tag is added with done too`() {
        show(songs)
        openMenu(a)
        rule.onNodeWithContentDescription("New tag").performTextInput("Hill")
        click("Done")
        assertEquals(listOf("newtag 1 Hill"), events)
    }

    @Test
    fun `albums and a new album`() {
        lists = full
        show(songs)
        click("Albums")
        rule.shot("Album")
        click("Coast road")
        assertEquals("open ${ListRef.Album(1).name}", events.last())
        click("New album")
        click("Create")
        rule.onNodeWithContentDescription("Name").performTextInput("Night")
        click("Create")
        assertEquals("newalbum Night [] false", events.last())
        assertEquals(2, events.size)
    }

    private fun hold(title: String) {
        rule.onNodeWithText(title).performTouchInput { longClick() }
        rule.waitForIdle()
    }

    @Test
    fun `songs are chosen by holding one and touching others`() {
        lists = full
        show(songs)
        hold("Long Road")
        rule.onNodeWithText("1 selected").assertIsDisplayed()
        click("Last Mile")
        click("Morning Frost")
        rule.onNodeWithText("3 selected").assertIsDisplayed()
        rule.shot("LibrarySelect")
        // Nothing plays and no options stand in the way.
        assertEquals(emptyList(), commands.said)
        rule.onNodeWithContentDescription("Options: Long Road").assertDoesNotExist()
        listOf("Last Mile", "Morning Frost", "Long Road").forEach(::click)
        rule.onNodeWithText("Music").assertIsDisplayed()
        click("Long Road")
        assertEquals(listOf("play All 2"), commands.said)
    }

    @Test
    fun `all songs of a tag are chosen at once`() {
        lists = full
        show(songs)
        click("Tempo")
        hold("Last Mile")
        click("Select all")
        rule.onNodeWithText("2 selected").assertIsDisplayed()
        click("Select none")
        rule.onNodeWithText("Music").assertIsDisplayed()
        hold("Last Mile")
        rule.onNodeWithContentDescription("Cancel").performClick()
        rule.onNodeWithText("Music").assertIsDisplayed()
        hold("Last Mile")
        rule.runOnUiThread { back!!.onBackPressed() }
        rule.waitForIdle()
        rule.onNodeWithText("Music").assertIsDisplayed()
    }

    @Test
    fun `chosen songs are deleted and brought back together`() {
        show(songs)
        hold("Long Road")
        click("Last Mile")
        rule.onNodeWithContentDescription("Delete").performClick()
        // In the order of the page.
        assertEquals(listOf("delete 2, 3"), events)
        rule.onNodeWithText("Music").assertIsDisplayed()
        rule.onNodeWithText("2 songs deleted").assertIsDisplayed()
        click("Undo")
        assertEquals("undo 3", events.last())
    }

    @Test
    fun `chosen songs join an album or move to it`() {
        lists = full
        show(songs)
        hold("Morning Frost")
        click("Last Mile")
        rule.onNodeWithContentDescription("Albums").performClick()
        rule.shot("LibraryManyAlbums")
        // One of the two is there already.
        rule.onNodeWithText("Coast road 1/2").assertIsNotSelected().performClick()
        assertEquals("album 1, 3 1 true", events.last())
        click("Move")
        click("Sunday long run 1/2")
        assertEquals("move 1, 3 to 2", events.last())
        rule.onAllNodesWithText("New album").onLast().performClick()
        rule.onNodeWithContentDescription("Name").performTextInput("Night")
        click("Create")
        assertEquals("newalbum Night [1, 3] true", events.last())
    }

    @Test
    fun `chosen songs get tags and become favourites`() {
        lists = full
        show(songs)
        hold("Morning Frost")
        click("Last Mile")
        rule.onNodeWithContentDescription("Tags").performClick()
        rule.shot("LibraryManyTags")
        rule.onAllNodesWithText("Tempo").onLast().assertIsSelected().performClick()
        assertEquals("tag 1, 3 1 false", events.last())
        rule.onNodeWithContentDescription("New tag").performTextInput("Hill")
        click("Done")
        assertEquals("newtag 1, 3 Hill", events.last())
        rule.onNodeWithContentDescription("Favourites").performClick()
        assertEquals("favorite 1, 3 true", events.last())
        rule.onNodeWithContentDescription("Download").assertDoesNotExist()
    }

    @Test
    fun `only the chosen songs without a file are downloaded`() {
        show(listOf(a) + songs.drop(1).map { if (it.id in 2..3) it.copy(file = "online:${it.id}", sourceUrl = "https://youtu.be/${it.id}") else it })
        hold("Morning Frost")
        click("Long Road")
        rule.onNodeWithContentDescription("Download").performClick()
        assertEquals("download [2]", events.last())
    }

    @Test
    fun `a new mood counts matching songs`() {
        lists = full
        show(songs)
        click("Moods")
        rule.shot("Mood")
        click("New mood")
        rule.onNodeWithContentDescription("Name").performTextInput("Fast")
        rule.onAllNodesWithText("Tempo").onLast().performClick()
        rule.onNodeWithText("2 songs match, 7 min").assertIsDisplayed()
        rule.shot("NewMood")
        rule.onNodeWithText("Create").performScrollTo().performClick()
        assertEquals("newmood Fast [1]", events.last())
    }
}
