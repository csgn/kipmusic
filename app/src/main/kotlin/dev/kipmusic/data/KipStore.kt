package dev.kipmusic.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.kipmusic.core.HeadsetAction
import dev.kipmusic.core.HeadsetMap
import dev.kipmusic.core.PlaybackSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Small records that need no table. An unknown value falls back to its default. */
class KipStore(private val store: DataStore<Preferences>) {
    val headset: Flow<HeadsetMap> = store.data.map { saved ->
        val default = HeadsetMap()
        HeadsetMap(
            double = action(saved[Double], HeadsetMap.DoubleOptions) ?: default.double,
            triple = action(saved[Triple], HeadsetMap.TripleOptions) ?: default.triple,
        )
    }.distinctUntilChanged()

    suspend fun setHeadset(map: HeadsetMap) {
        store.edit {
            it[Double] = map.double.name
            it[Triple] = map.triple.name
        }
    }

    val snapshot: Flow<PlaybackSnapshot?> =
        store.data.map { it[Snapshot]?.let(PlaybackSnapshot::decode) }.distinctUntilChanged()

    suspend fun setSnapshot(value: PlaybackSnapshot?) {
        store.edit { if (value == null) it.remove(Snapshot) else it[Snapshot] = value.encode() }
    }

    val settings: Flow<Settings> = store.data.map { Settings.decode(it[All]) }.distinctUntilChanged()

    /** Applied in order, two quick changes never overwrite each other. */
    suspend fun change(edit: (Settings) -> Settings) {
        store.edit { it[All] = edit(Settings.decode(it[All])).encode() }
    }

    val sound: Flow<Sound> = store.data.map { Sound.decode(it[Mix]) }.distinctUntilChanged()

    suspend fun changeSound(edit: (Sound) -> Sound) {
        store.edit { it[Mix] = edit(Sound.decode(it[Mix])).encode() }
    }

    /** Back to the first settings, those of the headset too. */
    suspend fun reset() {
        store.edit {
            it[All] = Settings.decode(it[All]).reset().encode()
            it.remove(Double)
            it.remove(Triple)
        }
    }

    private fun action(name: String?, options: List<HeadsetAction>) = options.find { it.name == name }

    private companion object {
        val Double = stringPreferencesKey("headsetDouble")
        val Triple = stringPreferencesKey("headsetTriple")
        val All = stringPreferencesKey("settings")
        val Mix = stringPreferencesKey("sound")
        val Snapshot = stringPreferencesKey("snapshot")
    }
}
