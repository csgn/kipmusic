package dev.kipmusic

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.SystemClock
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.video.VideoFrameDecoder
import dev.kipmusic.core.PlaybackSnapshot
import dev.kipmusic.data.Backup
import dev.kipmusic.data.DB_NAME
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.DownloadFailed
import dev.kipmusic.data.DownloadQueue
import dev.kipmusic.data.KipDatabase
import dev.kipmusic.data.KipStore
import dev.kipmusic.data.MediaRepository
import dev.kipmusic.data.PodcastRepository
import dev.kipmusic.data.RunRepository
import dev.kipmusic.data.Settings
import dev.kipmusic.data.SongRepository
import dev.kipmusic.data.WaterRepository
import dev.kipmusic.data.utcNow
import dev.kipmusic.device.EpisodePlayer
import dev.kipmusic.device.ImportItem
import dev.kipmusic.device.Importer
import dev.kipmusic.device.Microphone
import dev.kipmusic.device.NowPlaying
import dev.kipmusic.device.PlayerClient
import dev.kipmusic.device.PodcastRecorder
import dev.kipmusic.device.Reason
import dev.kipmusic.device.RunRecorder
import dev.kipmusic.device.Surroundings
import dev.kipmusic.device.TagReader
import dev.kipmusic.device.WeatherClient
import dev.kipmusic.device.YoutubeDownloader
import dev.kipmusic.device.lastPlace
import dev.kipmusic.ui.scene.SceneKit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.io.OutputStream
import java.util.Locale

class KipApp : Application(), SingletonImageLoader.Factory {
    val graph by lazy { Graph(this) }

    override fun onCreate() {
        super.onCreate()
        // Hazır yedek, veritabanı ve ayarlar açılmadan yerine konur.
        backup.applyRestore()
    }

    val backup by lazy { Backup(dataDir) }

    /** Videoların ilk karesi de resim gibi gösterilir. */
    override fun newImageLoader(context: PlatformContext) = ImageLoader.Builder(context).components { add(VideoFrameDecoder.Factory()) }.build()
}

val Context.graph: Graph get() = (applicationContext as KipApp).graph

/** Boş dil telefonunkidir. Telefonun dilleri desteklenmiyorsa Türkçe kalır. */
fun Context.localized(language: String): Context {
    val config = Configuration(resources.configuration)
    config.setLocale(localeOf(language))
    return createConfigurationContext(config)
}

/** Telefonun bölgesi, dil aynıysa korunur. */
fun localeOf(language: String): Locale {
    val phone = Resources.getSystem().configuration.locales
    val all = List(phone.size()) { phone[it] }
    if (language.isEmpty()) return all.firstOrNull { it.language in Settings.Languages } ?: Locale.forLanguageTag("tr")
    return all.firstOrNull { it.language == language } ?: Locale.forLanguageTag(language)
}

/** Uygulama boyunca tek olan nesneler. Hepsi burada kurulur. */
class Graph(private val context: Context) {
    val scope: CoroutineScope = MainScope()

    private val db = Room.databaseBuilder<KipDatabase>(context, DB_NAME)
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

    /** Çizimler bir kez okunur, ekran yeniden kurulunca beklenmez. */
    val scenes = scope.async(Dispatchers.Default, CoroutineStart.LAZY) { SceneKit.load(context) }

    /** Çalma servisi yazar. */
    val nowPlaying = MutableStateFlow(NowPlaying())
    val surroundings = Surroundings(store.settings, scope, WeatherClient(), context::lastPlace)
    val runs = RunRepository(db.runs(), scope)
    val run = RunRecorder(db.runs(), scope, SystemClock::elapsedRealtime, ::utcNow) { store.settings.first().weightKg }
    val media = MediaRepository(db.media(), context.filesDir, scope)
    val podcasts = PodcastRepository(db.podcasts(), context.filesDir, scope)
    val podcast = PodcastRecorder(db.podcasts(), Microphone(context), podcasts.dir, scope, nowPlaying, clockMs = SystemClock::elapsedRealtime)
    val episodes = EpisodePlayer(context, podcasts, songs, scope)
    val water = WaterRepository(db.water())
    val downloads = DownloadQueue(db.downloads(), YoutubeDownloader(context), context.cacheDir, scope) { got, url ->
        when (val item = importer.addDownloaded(got.file, url, got.title, got.artist, got.cover)) {
            is ImportItem.Added -> item.songId
            is ImportItem.Exists -> item.songId
            is ImportItem.Failed -> throw DownloadFailed(if (item.reason == Reason.NoSpace) DownloadError.NoSpace else DownloadError.NotAudio)
            is ImportItem.Working -> error("Bitmemiş ekleme")
        }
    }

    /** Veritabanı günlüğü dosyaya işlenir, sonra bütün dosyalar yazılır. */
    suspend fun backup(out: OutputStream) {
        db.checkpoint()
        (context.applicationContext as KipApp).backup.write(out)
    }

    /** Saklanan sıranın hâlâ kütüphanede olan kısmı. */
    suspend fun usableSnapshot(): PlaybackSnapshot? {
        val saved = store.snapshot.first() ?: return null
        return saved.keepOnly(songs.songs.first().mapTo(HashSet()) { it.id })
    }

    init {
        scope.launch { importer.cleanLeftovers() }
        scope.launch { podcasts.rescue() }
        scope.launch { media.cleanLeftovers(media.all.first().mapTo(HashSet()) { it.file }) }
        downloads.resume()
    }
}
