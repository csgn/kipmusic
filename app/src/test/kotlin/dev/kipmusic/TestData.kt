package dev.kipmusic

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import dev.kipmusic.data.KipDatabase
import dev.kipmusic.data.KipStore
import dev.kipmusic.data.Song
import kotlinx.coroutines.CoroutineScope
import java.io.File
import kotlin.coroutines.CoroutineContext

val testContext: Context get() = ApplicationProvider.getApplicationContext()

fun song(
    file: String,
    title: String = file.substringBeforeLast('.'),
    artist: String = "Kuzey Hattı",
    durationSec: Long = 217,
    favorite: Boolean = false,
    id: Long = 0,
) = Song(id, file, title, artist, durationSec, favorite = favorite, addedAt = 1_798_000_000)

fun memoryDatabase(context: CoroutineContext): KipDatabase =
    Room.inMemoryDatabaseBuilder<KipDatabase>(testContext)
        .setDriver(AndroidSQLiteDriver())
        .setQueryCoroutineContext(context)
        .build()

fun openStore(scope: CoroutineScope, file: File = File(testContext.filesDir, "test.preferences_pb")) =
    KipStore(PreferenceDataStoreFactory.create(scope = scope) { file })
