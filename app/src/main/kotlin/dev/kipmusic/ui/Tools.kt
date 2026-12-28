package dev.kipmusic.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.device.MediaListener
import android.content.ComponentName
import dev.kipmusic.device.shareIntent
import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.kipmusic.Graph
import dev.kipmusic.R
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.Media
import dev.kipmusic.data.Run
import dev.kipmusic.data.utcNow
import dev.kipmusic.device.RunService
import dev.kipmusic.device.WaterAlarm
import dev.kipmusic.device.may
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Permission and file dialogs. They stay the same when the language changes. */
@Stable
class Tools(private val context: Context) {
    /** Permissions are read again at every return to the app. */
    internal var seen by mutableIntStateOf(0)
    internal var ask: (Array<String>) -> Unit = {}
    internal var after: ((Boolean) -> Unit)? = null
    var pickSongs: () -> Unit = {}
    var writeBackup: () -> Unit = {}
    var readBackup: () -> Unit = {}
    var backup by mutableStateOf(BackupState.Idle)

    fun may(permission: String): Boolean = seen >= 0 && context.may(permission)

    val canNotify get() = seen >= 0 && context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    val located get() = may(Manifest.permission.ACCESS_COARSE_LOCATION) || may(Manifest.permission.ACCESS_FINE_LOCATION)
    val locationOn get() = seen >= 0 && may(Manifest.permission.ACCESS_FINE_LOCATION) &&
        LocationManagerCompat.isLocationEnabled(context.getSystemService(LocationManager::class.java))

    /** Asks for missing permissions. [then] learns whether the first one was given. */
    fun request(vararg permissions: String, then: (Boolean) -> Unit = {}) {
        val missing = permissions.filterNot(context::may)
        if (missing.isEmpty()) return then(true)
        after = { then(context.may(permissions.first())) }
        ask(missing.toTypedArray())
    }

    /** Opens the app's settings page when the phone no longer asks. */
    fun requestOrSettings(vararg permissions: String, then: (Boolean) -> Unit = {}) {
        val at = SystemClock.elapsedRealtime()
        request(*permissions) { given ->
            // A refusal without any dialog means it will not be asked again.
            if (!given && SystemClock.elapsedRealtime() - at < 400) openSettings()
            then(given)
        }
    }

    /** Asks for whatever keeps the distance from being measured: the permission, or location itself. */
    fun turnOnLocation(then: () -> Unit) {
        if (!may(Manifest.permission.ACCESS_FINE_LOCATION)) return requestOrSettings(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION) { if (it) then() }
        runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** Offers the picture to the other apps on the phone. */
    suspend fun share(picture: android.graphics.Bitmap, name: String) {
        val offer = withContext(Dispatchers.IO) { runCatching { context.shareIntent(picture, name) }.getOrNull() } ?: return
        runCatching { context.startActivity(offer) }
    }

    /** Installed music apps: package and name. The two best known ones do not all answer to the general question. */
    fun musicApps(): List<Pair<String, String>> {
        val all = context.packageManager
        val said = all.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC), 0).map { it.activityInfo.packageName }
        return (KnownMusicApps + said).distinct().filter { it != context.packageName && all.getLaunchIntentForPackage(it) != null }
            .map { it to all.getApplicationLabel(all.getApplicationInfo(it, 0)).toString() }
    }

    /** Opens the music app [app], or whichever there is. */
    fun openMusic(app: String = "") {
        val wanted = app.ifEmpty { musicApps().firstOrNull()?.first } ?: return
        context.packageManager.getLaunchIntentForPackage(wanted)?.let { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    /** The phone's page where notification access is given. */
    fun allowOther() {
        val me = ComponentName(context, MediaListener::class.java).flattenToString()
        val own = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, me)
        val pages = listOfNotNull(own.takeIf { android.os.Build.VERSION.SDK_INT >= 30 }, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        pages.firstOrNull { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
    }

    fun openSettings() {
        val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        runCatching { context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

@Composable
fun rememberTools(graph: Graph): Tools {
    val context = LocalContext.current.applicationContext
    val tools = remember { Tools(context) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        tools.seen++
        tools.after?.invoke(true)
        tools.after = null
    }
    val songs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) graph.importer.import(it) }
    val write = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) graph.scope.launch { tools.backup = write(graph, context, uri, tools) }
    }
    val read = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) graph.scope.launch { read(context, uri, tools) }
    }
    tools.ask = { permissions.launch(it) }
    tools.pickSongs = { songs.launch(arrayOf("audio/*", "application/ogg")) }
    tools.writeBackup = { write.launch("kipmusic-${java.time.LocalDate.now()}.zip") }
    tools.readBackup = { read.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) }
    LifecycleResumeEffect(tools) {
        tools.seen++
        onPauseOrDispose { }
    }
    return tools
}

private suspend fun write(graph: Graph, context: Context, uri: Uri, tools: Tools): BackupState {
    tools.backup = BackupState.Writing
    return try {
        withContext(Dispatchers.IO) { checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { graph.backup(it) } }
        BackupState.Written
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // So a half written backup is not mistaken for a good one.
        runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }
        BackupState.WriteFailed
    }
}

/** The backup is checked and set aside first. The data changes when the app is opened again. */
private suspend fun read(context: Context, uri: Uri, tools: Tools) {
    tools.backup = BackupState.Reading
    try {
        withContext(Dispatchers.IO) {
            checkNotNull(context.contentResolver.openInputStream(uri)).use { (context as dev.kipmusic.KipApp).backup.prepareRestore(it) }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        tools.backup = BackupState.Broken
        return
    }
    val start = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)).component
    context.startActivity(Intent.makeRestartActivityTask(start))
    Runtime.getRuntime().exit(0)
}

private val KnownMusicApps = listOf("com.spotify.music", "com.google.android.apps.youtube.music")

/** The player that is heard: another app if the runs use one, unless the own player was started since. */
@Composable
fun heard(graph: Graph, settings: dev.kipmusic.data.Settings): Pair<PlayerUi, PlayerCommands> {
    val own by graph.player.ui.collectAsStateWithLifecycle()
    val other by graph.other.now.collectAsStateWithLifecycle()
    return if (settings.otherApp && !own.playing) other.ui to graph.other else own to graph.player
}

/** Every message is a new object, so the same text can be shown twice in a row. */
class Notice(val text: Int)

/** The work that starts and finishes a run. It lives as long as the app, so closing the screen leaves nothing half done. */
class RunJobs(private val graph: Graph, private val context: Context, private val stack: BackStack) {
    private val app = context.applicationContext

    /** Short message shown over the scene, away from the keys. */
    var notice by mutableStateOf<Notice?>(null)

    private fun say(text: Int) { notice = Notice(text) }

    suspend fun start(list: ListRef?, settings: dev.kipmusic.data.Settings) {
        val sky = graph.surroundings.sky.value
        // Only real weather is recorded, never the one picked for the scene.
        val weather = sky?.weather
        graph.run.start(settings.goal, settings.stage.place.key, weather?.name?.lowercase().orEmpty(), sky?.tempC, graph.surroundings.world.value.zone.id)
        RunService.start(app)
        // The start does not wait for the disk.
        graph.scope.launch { graph.store.change { it.copy(otherApp = list == ListRef.Other) } }
        if (list == ListRef.Other) {
            if (graph.player.ui.value.playing) graph.player.toggle()
            if (!graph.other.now.value.ui.playing) graph.other.play()
            return
        }
        if (list != null) graph.songs.music.first().songsIn(list).firstOrNull()?.let { graph.player.play(list, it.id) }
    }

    fun carryOn(run: Run) = graph.scope.launch {
        graph.run.carryOn(run)
        RunService.start(app)
        stack.openOnly(Screen.Run)
    }

    fun save(run: Run) = graph.scope.launch {
        graph.run.save(run)
        stack.openOnly(Screen.Summary, run.id)
    }

    fun finish() = graph.scope.launch {
        finishVoice()
        val id = graph.run.finish() ?: return@launch
        stack.openOnly(Screen.Summary, id)
        WaterAlarm.afterRun(app)
    }

    fun record(title: String, firstShow: String) = graph.scope.launch {
        val run = graph.run.now.value ?: return@launch
        val show = graph.podcasts.shows.first().firstOrNull()?.id ?: graph.podcasts.addShow(firstShow, ListColors[0])
        val volume = graph.store.settings.first().duck
        if (graph.podcast.start(show, run.id, title, volume, utcNow(), graph.surroundings.world.value.zone.id)) RunService.start(app, mic = true)
        else say(R.string.microphone_failed)
    }

    suspend fun finishVoice() {
        if (graph.podcast.now.value == null) return
        val done = graph.podcast.finish(graph.store.settings.first().duck)
        if (done != null) say(R.string.episode_saved)
    }

    fun keep(shot: Shot, memory: Boolean) = graph.scope.launch {
        val zone = graph.surroundings.world.value.zone.id
        val id = graph.media.add(Media(runId = graph.run.now.value?.id, type = shot.type, file = shot.file.name, takenUtc = utcNow(), zoneId = zone, durationSec = shot.durationSec))
        if (memory) graph.media.setInMemory(id, true)
    }
}
