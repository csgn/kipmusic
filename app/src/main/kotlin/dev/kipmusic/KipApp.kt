package dev.kipmusic

import android.app.Application
import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import dev.kipmusic.data.KipDatabase
import dev.kipmusic.data.KipStore
import dev.kipmusic.data.SongRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope

class KipApp : Application() {
    val graph by lazy { Graph(this) }
}

val Context.graph: Graph get() = (applicationContext as KipApp).graph

/** Uygulama boyunca tek olan nesneler. Hepsi burada kurulur. */
class Graph(context: Context) {
    val scope: CoroutineScope = MainScope()

    private val db = Room.databaseBuilder<KipDatabase>(context, "kipmusic.db")
        .setDriver(AndroidSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    val store = KipStore(context.settings)
    val songs = SongRepository(db.songs(), context.filesDir, scope)
}

private val Context.settings by preferencesDataStore(
    name = "ayarlar",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)
