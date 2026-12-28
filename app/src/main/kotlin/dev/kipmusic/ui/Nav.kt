package dev.kipmusic.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver

enum class Screen { Library, Add, Player, Headset }

/** Açık ekranlar. En altta hep Müzik ekranı durur. */
class BackStack(open: List<Screen> = emptyList()) {
    private val above = mutableStateListOf<Screen>().apply { addAll(open) }

    val current: Screen get() = above.lastOrNull() ?: Screen.Library

    fun open(screen: Screen) {
        if (screen == Screen.Library) return above.clear()
        val at = above.indexOf(screen)
        if (at < 0) above.add(screen) else above.removeRange(at + 1, above.size)
    }

    /** Müzik ekranındaysa `false`, geri tuşu uygulamadan çıkar. */
    fun back(): Boolean = above.isNotEmpty().also { if (it) above.removeAt(above.lastIndex) }

    companion object {
        val Saver: Saver<BackStack, Any> = listSaver(
            save = { stack -> stack.above.map { it.name } },
            restore = { names -> BackStack(names.map(Screen::valueOf)) },
        )
    }
}
