package dev.kipmusic

import android.content.Context
import android.os.Looper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import dev.kipmusic.data.KipDatabase
import dev.kipmusic.data.KipStore
import dev.kipmusic.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext

/** İşi arka planda yürütür, bu sırada ana döngüyü döndürür. Media3 ana döngüye iş bırakır. */
fun <T> pump(block: suspend () -> T): T {
    val work = CoroutineScope(Dispatchers.Default).async { block() }
    pumpUntil("arka plan işi") { work.isCompleted }
    return runBlocking { work.await() }
}

/** [done] olana kadar ana döngüyü ve zamanı 10 ms'lik adımlarla ilerletir. */
fun pumpUntil(what: String, timeoutMs: Long = 15_000, done: () -> Boolean) {
    val end = System.nanoTime() + timeoutMs * 1_000_000
    while (!done()) {
        check(System.nanoTime() < end) { "Beklenen olmadı: $what" }
        shadowOf(Looper.getMainLooper()).idleFor(10, TimeUnit.MILLISECONDS)
        Thread.sleep(1)
    }
}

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
