package dev.kipmusic

import android.app.Application
import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import dev.kipmusic.core.PlaybackSnapshot
import dev.kipmusic.data.KipDatabase
import dev.kipmusic.data.KipStore
import dev.kipmusic.data.SongRepository
import dev.kipmusic.device.Importer
import dev.kipmusic.device.PlayerClient
import dev.kipmusic.device.TagReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

    val store = KipStore(
        PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }) {
            context.preferencesDataStoreFile("ayarlar")
        },
    )
    val songs = SongRepository(db.songs(), db.lists(), context.filesDir, scope)
    val importer = Importer(context, songs, TagReader(context), scope)
    val player = PlayerClient(context, songs, scope)

    /** Saklanan sıranın hâlâ kütüphanede olan kısmı. */
    suspend fun usableSnapshot(): PlaybackSnapshot? {
        val saved = store.snapshot.first() ?: return null
        return saved.keepOnly(songs.songs.first().mapTo(HashSet()) { it.id })
    }

    init {
        scope.launch { importer.cleanLeftovers() }
    }
}
