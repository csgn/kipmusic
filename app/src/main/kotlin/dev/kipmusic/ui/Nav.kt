package dev.kipmusic.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver

enum class Screen {
    Home, Setup, Run, Summary, Library, Album, Mood, Player, Add, Headset, Calendar, Medals, WeekStory, Water, Settings, Units, Time, Language,
    Goals, Backup, Gallery, Photo, Memory, Camera, Podcast, Episode, Wardrobe, About, Collage, Trail, Day, Apps, More, Profile, Update,
    /** What a link holds. The id is the album that is looked at again, 0 for a new list and [AS_PODCAST] for one to listen to. */
    Found,
    Feed,
    /** Asks for a link. The id is the [LinkKind], or [SHARED] for a song from another app. */
    Link,
    OtherApp,
    Sound,
    Progress,
    Icon,
}

const val SHARED = -1L
const val AS_PODCAST = -1L

/** What is seen over the lock screen of the phone. Everything else shows pictures, places or settings and waits until the phone is unlocked. */
val OverLock = setOf(Screen.Home, Screen.Run, Screen.Setup, Screen.Summary, Screen.Library, Screen.Album, Screen.Mood, Screen.Player, Screen.Water, Screen.Feed)

/** The menus of the classic style and the screen each starts with. */
enum class Tab(val screen: Screen) { Home(Screen.Home), Music(Screen.Library), Run(Screen.Setup), Calendar(Screen.Calendar), More(Screen.More) }

/** The home line leads out of these. Without it they need a back key above them. */
val NoBack = setOf(Screen.Gallery, Screen.Medals, Screen.Podcast, Screen.Water, Screen.Settings, Screen.About, Screen.Profile, Screen.Update)

/** The open screen and the record it shows. [id] is 0 for a screen that needs no record. */
data class Route(val screen: Screen, val id: Long = 0)

/** Open screens. Home is always at the bottom. */
class BackStack(open: List<Route> = emptyList()) {
    private val above = mutableStateListOf<Route>().apply { addAll(open) }

    val current: Route get() = above.lastOrNull() ?: Home

    /** The screen seen on the phone in the hand. The run screen is outside the phone. */
    val framed: Route get() = above.lastOrNull { it.screen != Screen.Run } ?: Home

    /** The page the back key leads to, or `null` if it is not on the phone. */
    val below: Route? get() = if (above.isEmpty()) null else (above.getOrNull(above.lastIndex - 1) ?: Home).takeIf { it.screen != Screen.Run }

    /** The menu that led to the open screen. */
    val tab: Tab
        get() = when (above.firstOrNull()?.screen) {
            null, Screen.Home, Screen.Progress -> Tab.Home
            Screen.Library, Screen.Album, Screen.Mood, Screen.Player, Screen.Add, Screen.Found, Screen.Link, Screen.OtherApp -> Tab.Music
            Screen.Setup, Screen.Run, Screen.Summary, Screen.Trail -> Tab.Run
            Screen.Calendar, Screen.Day, Screen.Memory, Screen.WeekStory -> Tab.Calendar
            else -> Tab.More
        }

    /** The back key does not come by this screen any more. */
    fun drop(screen: Screen) { above.removeAll { it.screen == screen } }

    fun open(screen: Screen, id: Long = 0) {
        if (screen == Screen.Home) return above.clear()
        val route = Route(screen, id)
        val at = above.indexOf(route)
        if (at < 0) above.add(route) else above.removeRange(at + 1, above.size)
    }

    /** Takes the place of the open screen, the back key does not return to it. */
    fun replace(screen: Screen, id: Long = 0) {
        back()
        open(screen, id)
    }

    /** Closes everything but Home, then opens. */
    fun openOnly(screen: Screen, id: Long = 0) {
        above.clear()
        open(screen, id)
    }

    /** `false` on Home, the back key leaves the app. */
    fun back(): Boolean = above.isNotEmpty().also { if (it) above.removeAt(above.lastIndex) }

    companion object {
        private val Home = Route(Screen.Home)
        val Saver: Saver<BackStack, Any> = listSaver(
            save = { stack -> stack.above.map { "${it.screen.name} ${it.id}" } },
            restore = { all -> BackStack(all.map { Route(Screen.valueOf(it.substringBefore(' ')), it.substringAfter(' ').toLong()) }) },
        )
    }
}
