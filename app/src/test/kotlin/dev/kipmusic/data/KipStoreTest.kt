package dev.kipmusic.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.kipmusic.core.HeadsetAction
import dev.kipmusic.core.HeadsetMap
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.PlaybackSnapshot
import dev.kipmusic.core.Repeat
import dev.kipmusic.openStore
import dev.kipmusic.testContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KipStoreTest {
    private suspend fun TestScope.session(block: suspend (KipStore) -> Unit) {
        val scope = CoroutineScope(coroutineContext + Job())
        block(openStore(scope))
        scope.coroutineContext.job.cancelAndJoin()
    }

    @Test
    fun `ayar yeniden acilinca durur`() = runTest {
        session { it.setHeadset(HeadsetMap(double = HeadsetAction.Forward15)) }
        session { assertEquals(HeadsetMap(double = HeadsetAction.Forward15), it.headset.first()) }
    }

    @Test
    fun `sira yeniden acilinca durur`() = runTest {
        val saved = PlaybackSnapshot(ListRef.Favorites, listOf(3, 5), 1, 84_000, listOf(1, 0), Repeat.One)
        session { it.setSnapshot(saved) }
        session { assertEquals(saved, it.snapshot.first()) }
        session { it.setSnapshot(null) }
        session { assertNull(it.snapshot.first()) }
    }

    @Test
    fun `bozuk ayar varsayilana doner`() = runTest {
        val scope = CoroutineScope(coroutineContext + Job())
        val raw = PreferenceDataStoreFactory.create(scope = scope) { File(testContext.filesDir, "raw.preferences_pb") }
        raw.edit { it[stringPreferencesKey("headsetDouble")] = "yok_boyle"; it[stringPreferencesKey("snapshot")] = "x" }
        assertEquals(HeadsetMap(), KipStore(raw).headset.first())
        assertNull(KipStore(raw).snapshot.first())
        scope.coroutineContext.job.cancelAndJoin()
    }
}
