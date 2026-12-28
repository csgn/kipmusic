package dev.kipmusic

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kipmusic.core.HeadsetMap
import dev.kipmusic.ui.AddScreen
import dev.kipmusic.ui.BackStack
import dev.kipmusic.ui.HeadsetScreen
import dev.kipmusic.ui.LibraryScreen
import dev.kipmusic.ui.PlayerScreen
import dev.kipmusic.ui.Screen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Zemin hep siyah, telefonun teması açık olsa da simgeler beyaz kalır.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent { KipScreens(graph) }
    }

    override fun onStart() {
        super.onStart()
        graph.player.connect()
    }

    override fun onStop() {
        graph.player.release()
        super.onStop()
    }
}

@Composable
private fun KipScreens(graph: Graph) {
    val stack = rememberSaveable(saver = BackStack.Saver) { BackStack() }
    val saved = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val songs by graph.songs.songs.collectAsStateWithLifecycle(null)
    val undoable by graph.songs.undoable.collectAsStateWithLifecycle()
    val player by graph.player.ui.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) graph.importer.import(uris)
    }
    BackHandler(stack.current != Screen.Library) { stack.back() }

    // Ekranın kaydırma yeri, başka ekrana gidip dönünce korunur.
    saved.SaveableStateProvider(stack.current) {
        when (stack.current) {
            Screen.Add -> {
                val items by graph.importer.items.collectAsStateWithLifecycle()
                AddScreen(items, { picker.launch(arrayOf("audio/*", "application/ogg")) }, { stack.back() })
            }
            Screen.Player -> PlayerScreen(player, graph.player, { stack.open(Screen.Library) }, { stack.open(Screen.Headset) })
            Screen.Headset -> {
                val map by graph.store.headset.collectAsStateWithLifecycle(HeadsetMap())
                HeadsetScreen(map, { scope.launch { graph.store.setHeadset(it) } }, { stack.back() })
            }
            Screen.Library -> LibraryScreen(
                songs, undoable, player, graph.player,
                onAdd = { stack.open(Screen.Add) },
                onOpenPlayer = { stack.open(Screen.Player) },
                onDelete = graph.songs::delete,
                onUndo = graph.songs::undoDelete,
                onFavorite = { id, on -> scope.launch { graph.songs.setFavorite(id, on) } },
            )
        }
    }
}
