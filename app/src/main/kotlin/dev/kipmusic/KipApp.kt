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
import dev.kipmusic.data.RoadRepository
import dev.kipmusic.data.RunRepository
import dev.kipmusic.data.Settings
import dev.kipmusic.data.SongRepository
import dev.kipmusic.data.WaterRepository
import dev.kipmusic.data.missing
import dev.kipmusic.data.utcNow
import dev.kipmusic.device.AnyDownloader
import dev.kipmusic.device.AppIcon
import dev.kipmusic.device.DownloadService
import dev.kipmusic.device.EpisodePlayer
import dev.kipmusic.device.Finder
import dev.kipmusic.device.ImportItem
import dev.kipmusic.device.Importer
import dev.kipmusic.device.Microphone
import dev.kipmusic.device.NowPlaying
import dev.kipmusic.device.OtherPlayer
import dev.kipmusic.device.PlaceFinder
import dev.kipmusic.device.PlayerClient
import dev.kipmusic.device.PodcastRecorder
import dev.kipmusic.device.Reason
import dev.kipmusic.device.RoadWalker
import dev.kipmusic.device.RunRecorder
import dev.kipmusic.device.StreetClient
import dev.kipmusic.device.Surroundings
import dev.kipmusic.device.TagReader
import dev.kipmusic.device.UpdateService
import dev.kipmusic.device.UpdateStage
import dev.kipmusic.device.Updates
import dev.kipmusic.device.LoadingService
import dev.kipmusic.device.WeatherClient
import dev.kipmusic.device.YoutubeDownloader
import dev.kipmusic.device.Ytdlp
import dev.kipmusic.device.lastPlace
import dev.kipmusic.device.left
import dev.kipmusic.device.listAt
import dev.kipmusic.device.placeName
import dev.kipmusic.ui.scene.SceneKit
import java.io.File
import java.io.OutputStream
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class KipApp : Application(), SingletonImageLoader.Factory {
    val graph by lazy { Graph(this) }

    override fun onCreate() {
        super.onCreate()
        // While the app is opened anew the old one may still hold its files.
        if (getProcessName().orEmpty().endsWith(RestartActivity.PROCESS)) return
        backup.applyWipe()
        // A prepared backup is put in place before the database and the settings are opened.
        backup.applyRestore()
    }

    val backup by lazy { Backup(dataDir) }

    /** The first frame of a video is shown like a picture too. */
    override fun newImageLoader(context: PlatformContext) = ImageLoader.Builder(context).components { add(VideoFrameDecoder.Factory()) }.build()
}

val Context.graph: Graph get() = (applicationContext as KipApp).graph

/** An empty language means the phone's own. English is used when none of the phone's languages is supported. */
fun Context.localized(language: String): Context {
    val config = Configuration(resources.configuration)
    config.setLocale(localeOf(language))
    return createConfigurationContext(config)
}

/** The phone's region is kept when the language is the same. */
fun localeOf(language: String): Locale {
    val phone = Resources.getSystem().configuration.locales
    val all = List(phone.size()) { phone[it] }
    if (language.isEmpty()) return all.firstOrNull { it.language in Settings.Languages } ?: Locale.ENGLISH
    return all.firstOrNull { it.language == language } ?: Locale.forLanguageTag(language)
}

/** The first versions kept the settings under another name. The only file in the folder is taken over once. */
fun settingsFile(context: Context): File {
    val file = context.preferencesDataStoreFile("settings")
    if (!file.exists()) file.parentFile?.listFiles().orEmpty().singleOrNull { it.name.endsWith(".preferences_pb") }?.renameTo(file)
    return file
}

/** Objects that live once per app. All of them are built here. */
class Graph(private val context: Context) {
    val scope: CoroutineScope = MainScope()

    private val db = Room.databaseBuilder<KipDatabase>(context, DB_NAME)
        .setDriver(AndroidSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    val store = KipStore(
        PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }) {
            settingsFile(context)
        },
    )
    val songs = SongRepository(db.songs(), db.lists(), context.filesDir, scope, db.feeds())
    val importer = Importer(context, songs, TagReader(context), scope)
    val player = PlayerClient(context, songs, scope, { downloads.addAll(listOf(it)) })
    val other = OtherPlayer(context, scope) { nowPlaying.value.playing }

    /** The drawings are read once, a rebuilt screen does not wait for them. */
    val scenes = scope.async(Dispatchers.Default, CoroutineStart.LAZY) { SceneKit.load(context) }

    /** Written by the playback service. */
    val nowPlaying = MutableStateFlow(NowPlaying())
    val surroundings = Surroundings(store.settings, scope, WeatherClient(), context::lastPlace, context::placeName)
    val streets = StreetClient()
    private val finding = PlaceFinder(SystemClock::elapsedRealtime)
    val icon = AppIcon(context)
    val runs = RunRepository(db.runs(), scope)
    val roads = RoadRepository(db.roads(), db.runs(), db.songs())
    val run = RunRecorder(db.runs(), scope, SystemClock::elapsedRealtime, ::utcNow, RoadWalker(roads, db.runs())) { store.settings.first().weightKg }
    val media = MediaRepository(db.media(), context.filesDir, scope)
    val podcasts = PodcastRepository(db.podcasts(), context.filesDir, scope)
    val podcast = PodcastRecorder(db.podcasts(), Microphone(context), podcasts.dir, scope, nowPlaying, clockMs = SystemClock::elapsedRealtime)
    private val ytdlp = Ytdlp(context)
    val episodes = EpisodePlayer(context, podcasts, songs, scope)
    val water = WaterRepository(db.water())

    /** Something is being recorded that must not be cut off. */
    val busy: Boolean get() = run.now.value != null || run.starting.value || podcast.now.value != null
    val updates = Updates(context, store, context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty(), { busy })
    val downloads = DownloadQueue(db.downloads(), AnyDownloader(YoutubeDownloader(ytdlp)), context.cacheDir, scope) { got, wanted ->
        val song = wanted.songId?.let { songs.byIds(listOf(it))[it] } ?: songs.byUrl(wanted.url)
        val item = when {
            song?.missing == true -> importer.fill(song, got.file, got.cover)
            // It was deleted while it was downloading.
            wanted.songId != null -> ImportItem.Exists(wanted.title, wanted.songId)
            else -> importer.addDownloaded(got.file, wanted.url, got.title, got.artist, got.cover)
        }
        when (item) {
            is ImportItem.Added -> item.songId
            is ImportItem.Exists -> item.songId
            is ImportItem.Failed -> throw DownloadFailed(if (item.reason == Reason.NoSpace) DownloadError.NoSpace else DownloadError.NotAudio)
            is ImportItem.Working -> error("Unfinished import")
        }
    }

    val finder = Finder(songs, downloads, scope) { listAt(it, ytdlp) }

    /** The database log is moved into its file first, then every file is written. */
    suspend fun backup(out: OutputStream) {
        db.checkpoint()
        (context.applicationContext as KipApp).backup.write(out)
    }

    /** The part of the saved queue that is still in the library. */
    suspend fun usableSnapshot(): PlaybackSnapshot? {
        val saved = store.snapshot.first() ?: return null
        return saved.keepOnly(songs.songs.first().filter { !it.missing }.mapTo(HashSet()) { it.id })
    }

    init {
        scope.launch {
            finding.follow(run.now, store.settings.map { it.stage.auto }) { place ->
                run.place(place.key)
                store.change { if (it.stage.auto) it.copy(stage = it.stage.copy(place = place)) else it }
            }
        }
        scope.launch { importer.cleanLeftovers() }
        scope.launch { podcasts.rescue() }
        scope.launch { media.cleanLeftovers(media.files()) }
        downloads.resume()
        scope.launch { finder.cover() }
        scope.launch {
            downloads.items.map { it.left.isNotEmpty() }.distinctUntilChanged().collect { if (it) LoadingService.start(context, DownloadService::class.java) }
        }
        scope.launch {
            updates.now.map { it.stage == UpdateStage.Loading }.distinctUntilChanged().collect { if (it) LoadingService.start(context, UpdateService::class.java) }
        }
    }
}
