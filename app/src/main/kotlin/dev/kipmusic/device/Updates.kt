package dev.kipmusic.device

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.SystemClock
import androidx.core.content.IntentCompat
import dev.kipmusic.R
import dev.kipmusic.core.isNewer
import dev.kipmusic.data.KipStore
import dev.kipmusic.graph
import dev.kipmusic.localized
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

/** The page every version is released on. */
const val RELEASES = "https://github.com/csgn/kipmusic/releases"

/** A version that can be installed. [sha256] is the sum GitHub made of the file, [page] tells about it. */
data class Release(val version: String, val file: String, val bytes: Long, val sha256: String?, val page: String)

/** Asks GitHub for the newest version. Nothing about the user is sent. */
class ReleaseClient(private val get: suspend (String) -> String = { download(it) }) {
    /** `null` when nothing was released that fits. Throws [IOException] without an answer. */
    suspend fun latest(): Release? = try {
        val said = JSONObject(get("https://api.github.com/repos/csgn/kipmusic/releases/latest"))
        val files = said.getJSONArray("assets")
        (0 until files.length()).map(files::getJSONObject).firstOrNull { it.getString("name").endsWith(".apk") && it.getString("browser_download_url").startsWith("$RELEASES/download/") }?.let {
            Release(
                said.getString("tag_name").removePrefix("v"), it.getString("browser_download_url"), it.getLong("size"),
                it.optString("digest").takeIf { sum -> sum.startsWith("sha256:") }?.removePrefix("sha256:"), said.optString("html_url", RELEASES),
            )
        }
    } catch (_: FileNotFoundException) {
        null
    } catch (e: JSONException) {
        throw IOException(e)
    }
}

enum class UpdateStage {
    Idle, Checking, Current, Found, Loading,

    /** The file is here and can be installed. */
    Loaded, Installing,

    /** The phone asks whether it may install. */
    Asking,
    Offline, Broken, NoSpace,

    /** The phone does not put it over the installed version. */
    Refused;

    val working: Boolean get() = this == Checking || this == Loading || this == Installing
}

/** [release] is newer than the app. [loaded] of its bytes are here. */
data class UpdateNow(val stage: UpdateStage = UpdateStage.Idle, val release: Release? = null, val loaded: Long = 0) {
    val part: Float get() = if (release == null || release.bytes <= 0) 0f else (loaded.toFloat() / release.bytes).coerceIn(0f, 1f)

    /** The user started it and it is not over. */
    val underway: Boolean get() = release != null && stage in Underway
}

private val Underway = setOf(UpdateStage.Loading, UpdateStage.Loaded, UpdateStage.Installing, UpdateStage.Asking, UpdateStage.Broken, UpdateStage.NoSpace)
private val Failed = setOf(UpdateStage.Broken, UpdateStage.NoSpace, UpdateStage.Refused)

private const val LOOK_EVERY_MS = 3600_000L
private const val TRIES = 3
private const val TRY_AGAIN_MS = 3_000L

fun megabytes(bytes: Long, locale: Locale): String = String.format(locale, "%d", (bytes + 500_000) / 1_000_000)

/** Looks for a newer [version], fetches it and hands it to the phone. The file stays until it is installed, so it is fetched only once. */
class Updates(
    private val context: Context,
    private val store: KipStore,
    val version: String,
    /** The update ends the app, so a run or a recording goes first. */
    private val busy: () -> Boolean,
    internal var client: ReleaseClient = ReleaseClient(),
    /** Adds what is missing to the file and tells how much of it is here. */
    private val fetch: suspend (String, File, (Long) -> Unit) -> Unit = ::fetchFile,
    private val hand: suspend (File) -> Unit = PhoneInstaller(context)::invoke,
) {
    private val state = MutableStateFlow(UpdateNow())
    val now: StateFlow<UpdateNow> = state
    private val dir = File(context.cacheDir, "update")
    private val notes = context.getSystemService(NotificationManager::class.java)
    private var looked: Long? = null

    /** The app is on the screen. Only then can the phone ask whether it may install. */
    var seen = false

    private val Release.name get() = version.filter { it.isLetterOrDigit() || it == '.' }
    private val Release.apk get() = File(dir, "$name.apk")
    private val Release.part get() = File(dir, "$name.part")
    private val Release.here get() = apk.length() == bytes

    suspend fun check() {
        val old = state.value
        if (old.stage.working || old.stage == UpdateStage.Asking) return
        // What was found stays readable meanwhile.
        val start = if (old.release == null) old.copy(stage = UpdateStage.Checking) else old
        state.value = start
        val next = try {
            val release = client.latest()?.takeIf { isNewer(it.version, version) }
            when {
                release == null -> UpdateNow(UpdateStage.Current)
                old.stage in Failed && release == old.release -> old
                else -> UpdateNow(if (withContext(Dispatchers.IO) { release.here }) UpdateStage.Loaded else UpdateStage.Found, release)
            }
        } catch (e: CancellationException) {
            state.compareAndSet(start, old)
            throw e
        } catch (_: IOException) {
            if (old.release == null) state.compareAndSet(start, UpdateNow(UpdateStage.Offline))
            return
        }
        // A download may have begun meanwhile.
        if (state.compareAndSet(start, next)) clean(next.release)
    }

    /** Deletes every file but those of the release to [keep]. */
    private suspend fun clean(keep: Release?) = withContext(Dispatchers.IO) {
        dir.listFiles()?.forEach { if (keep == null || it != keep.apk && it != keep.part) it.delete() }
    }

    /** The app came to the screen at [nowMs]. A version released while it was open in the background is found too. */
    suspend fun look(nowMs: Long = SystemClock.elapsedRealtime()) {
        if (!store.settings.first().updates || looked?.let { nowMs - it < LOOK_EVERY_MS } == true) return
        looked = nowMs
        check()
    }

    suspend fun install() {
        val release = state.value.release ?: return
        if (state.value.stage.working || busy()) return
        fun stage(to: UpdateStage) { state.value = UpdateNow(to, release) }
        stage(if (release.here) UpdateStage.Installing else UpdateStage.Loading)
        notes.cancel(NOTE_UPDATE)
        try {
            if (!whole(release.apk, release)) {
                stage(UpdateStage.Loading)
                val failed = load(release)
                if (failed != null) {
                    stage(failed)
                    if (!seen) note(R.string.update_stopped, release.version, R.string.update_stopped_note, OPEN_UPDATE)
                    return
                }
            }
            // Out of sight the phone cannot ask, and a run may have begun meanwhile.
            if (!seen || busy()) {
                stage(UpdateStage.Loaded)
                if (!busy()) note(R.string.update_loaded, release.version, R.string.update_loaded_note, OPEN_UPDATE)
                return
            }
            stage(UpdateStage.Installing)
            store.change { it.copy(updating = release.version) }
            hand(release.apk)
        } catch (e: CancellationException) {
            stage(UpdateStage.Found)
            throw e
        } catch (_: IOException) {
            stage(UpdateStage.Broken)
        }
    }

    /** Fetches what is missing. Tells what went wrong, `null` when the file is whole. */
    private suspend fun load(release: Release): UpdateStage? {
        val part = release.part
        withContext(Dispatchers.IO) { dir.mkdirs() }
        // The phone copies the file before it installs it.
        if (dir.usableSpace + part.length() < release.bytes * 3) return UpdateStage.NoSpace
        var tries = 0
        while (part.length() < release.bytes) {
            val before = part.length()
            try {
                fetch(release.file, part) { state.value = UpdateNow(UpdateStage.Loading, release, it) }
                break
            } catch (_: IOException) {
                // Changing from Wi-Fi to mobile data cuts the connection once.
                tries = if (part.length() > before) 1 else tries + 1
                if (tries >= TRIES) return UpdateStage.Broken
                delay(TRY_AGAIN_MS)
            }
        }
        if (whole(part, release) && withContext(Dispatchers.IO) { part.renameTo(release.apk) }) return null
        // Going on with a wrong file would never end well.
        withContext(Dispatchers.IO) { if (part.length() >= release.bytes) part.delete() }
        return UpdateStage.Broken
    }

    private suspend fun whole(file: File, release: Release) = withContext(Dispatchers.IO) { file.length() == release.bytes && (release.sha256 == null || file.sum() == release.sha256) }

    /** What the phone said to the handed file. With [ask] it wants to ask the user first. */
    fun answered(status: Int, ask: Intent?) {
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION && ask != null) runCatching { context.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        state.update {
            it.copy(
                stage = when (status) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> UpdateStage.Asking
                    PackageInstaller.STATUS_SUCCESS -> UpdateStage.Current
                    PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateStage.Loaded
                    PackageInstaller.STATUS_FAILURE_STORAGE -> UpdateStage.NoSpace
                    else -> UpdateStage.Refused
                },
            )
        }
    }

    /** Announces a new version once. During a run it waits for the next time. */
    suspend fun tell() {
        if (!store.settings.first().updates || busy()) return
        check()
        val settings = store.settings.first()
        val release = state.value.release ?: return
        if (state.value.stage != UpdateStage.Found || settings.toldVersion == release.version || busy()) return
        store.change { it.copy(toldVersion = release.version) }
        note(R.string.update_ready, release.version, R.string.update_ready_note, OPEN_UPDATE)
    }

    /** The new version runs for the first time. The phone closed the old one, a notification leads back. */
    suspend fun replaced() {
        val settings = store.settings.first()
        if (settings.updating.isEmpty()) return
        store.change { it.copy(updating = "") }
        clean(null)
        if (settings.updating == version) note(R.string.update_done, version, R.string.update_done_note, null)
    }

    private suspend fun note(title: Int, version: String, text: Int, open: String?) {
        val words = context.localized(store.settings.first().language)
        val note = notification(words, Channel.Update, words.getString(title, version), words.getString(text), open).setAutoCancel(true)
        notes.notify(NOTE_UPDATE, note.build())
    }
}

private fun File.sum(): String {
    val sum = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val part = ByteArray(1 shl 16)
        while (true) sum.update(part, 0, input.read(part).takeIf { it > 0 } ?: break)
    }
    return sum.digest().joinToString("") { "%02x".format(it) }
}

private const val TELL_EVERY = 256L * 1024

/** Fetches what is missing of the file [to]. */
internal suspend fun fetchFile(url: String, to: File, onPart: (Long) -> Unit) = withContext(Dispatchers.IO) {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 15_000
    connection.readTimeout = 30_000
    val here = to.length()
    if (here > 0) connection.setRequestProperty("Range", "bytes=$here-")
    val job = coroutineContext[Job]
    try {
        connection.inputStream.use { input ->
            // A server that does not know parts sends it from the beginning.
            val goesOn = connection.responseCode == HttpURLConnection.HTTP_PARTIAL
            FileOutputStream(to, goesOn).use { output ->
                val part = ByteArray(1 shl 16)
                var all = if (goesOn) here else 0L
                var told = all
                while (job?.isActive != false) {
                    val read = input.read(part)
                    if (read < 0) break
                    output.write(part, 0, read)
                    all += read
                    if (all - told >= TELL_EVERY) { told = all; onPart(all) }
                }
            }
        }
    } finally {
        connection.disconnect()
    }
}

/** Gives the file to the phone. From the second time on most phones install it without a question. */
class PhoneInstaller(private val context: Context) {
    suspend operator fun invoke(file: File) = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        val wish = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        // What an interrupted try left behind takes room.
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val id = installer.createSession(wish)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("kipmusic", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                // The phone writes its answer into the intent, so it has to be changeable.
                val changeable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val answer = PendingIntent.getBroadcast(context, id, Intent(context, UpdateReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or changeable)
                session.commit(answer.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}

/** The answer of the phone's installer. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = context.graph.updates.answered(
        intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE), IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java),
    )
}

/** Looks for a new version a few times a day while the app is closed. */
class UpdateJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        work = graph.scope.launch {
            try {
                graph.updates.tell()
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }

    companion object {
        const val ID = 1
        private const val EVERY_MS = 6 * 3600_000L

        fun plan(context: Context, on: Boolean) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            if (!on) return jobs.cancel(ID)
            // Planned again it would start counting from the beginning.
            if (jobs.getPendingJob(ID) != null) return
            jobs.schedule(
                JobInfo.Builder(ID, ComponentName(context, UpdateJob::class.java)).setPeriodic(EVERY_MS).setPersisted(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build(),
            )
        }
    }
}
