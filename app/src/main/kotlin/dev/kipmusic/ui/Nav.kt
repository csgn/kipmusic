package dev.kipmusic.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver

enum class Screen {
    Home, Setup, Run, Summary, Library, Album, Kip, Player, Add, Headset, Calendar, Medals, WeekStory, Water, Settings, Units, Time, Language,
    Goals, Backup, Gallery, Photo, Memory, Camera, Podcast, Episode, Wardrobe,
}

/** Açık ekran ve gösterdiği kayıt. [id] kayıt istemeyen ekranda 0'dır. */
data class Route(val screen: Screen, val id: Long = 0)

/** Açık ekranlar. En altta hep Ana ekran durur. */
class BackStack(open: List<Route> = emptyList()) {
    private val above = mutableStateListOf<Route>().apply { addAll(open) }

    val current: Route get() = above.lastOrNull() ?: Home

    /** Elde tutulan telefonda görünen ekran. Koşu ekranı telefonun dışındadır. */
    val framed: Route get() = above.lastOrNull { it.screen != Screen.Run } ?: Home

    fun open(screen: Screen, id: Long = 0) {
        if (screen == Screen.Home) return above.clear()
        val route = Route(screen, id)
        val at = above.indexOf(route)
        if (at < 0) above.add(route) else above.removeRange(at + 1, above.size)
    }

    /** Açık ekranın yerine geçer, geri tuşu ona dönmez. */
    fun replace(screen: Screen, id: Long = 0) {
        back()
        open(screen, id)
    }

    /** Ana ekrandan başka her şeyi kapatıp açar. */
    fun openOnly(screen: Screen, id: Long = 0) {
        above.clear()
        open(screen, id)
    }

    /** Ana ekrandaysa `false`, geri tuşu uygulamadan çıkar. */
    fun back(): Boolean = above.isNotEmpty().also { if (it) above.removeAt(above.lastIndex) }

    companion object {
        private val Home = Route(Screen.Home)
        val Saver: Saver<BackStack, Any> = listSaver(
            save = { stack -> stack.above.map { "${it.screen.name} ${it.id}" } },
            restore = { all -> BackStack(all.map { Route(Screen.valueOf(it.substringBefore(' ')), it.substringAfter(' ').toLong()) }) },
        )
    }
}
