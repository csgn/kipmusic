package dev.kipmusic.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.camera.view.video.AudioConfig
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.kipmusic.R
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Media
import dev.kipmusic.ui.scene.HeldHigh
import dev.kipmusic.data.MediaType
import java.io.File
import java.util.UUID
import kotlinx.coroutines.delay

/** A captured file, not yet chosen to be kept or not. */
data class Shot(val type: MediaType, val file: File, val durationSec: Long? = null)

/** The last picture of a lens, kept small so it is blurred. It covers the camera until the other lens has a picture. */
class Veil {
    var picture by mutableStateOf<Bitmap?>(null)
        private set
    private var stopped = false

    fun cover(last: Bitmap) {
        stopped = false
        picture = last.scale(SMALL, (last.height * SMALL / last.width).coerceAtLeast(1))
    }

    /** After [cover] the old lens can still report its picture once, so it has to stop first. */
    fun streams(on: Boolean) {
        if (!on) stopped = true else if (stopped) lift()
    }

    fun lift() { picture = null }

    private companion object { const val SMALL = 32 }
}

@Composable
private fun VeilView(veil: Veil) {
    val now = veil.picture
    // Still drawn while it fades away.
    var last by remember { mutableStateOf(now) }
    if (now != null) last = now
    val seen by animateFloatAsState(if (now != null) 1f else 0f, if (LocalAnimated.current) tween(if (now != null) 140 else 320) else snap(), label = "veil")
    LaunchedEffect(now) {
        if (now == null) return@LaunchedEffect
        delay(LONGEST_VEIL_MS)
        veil.lift()
    }
    if (seen > 0f) last?.let {
        Image(it.asImageBitmap(), null, Modifier.fillMaxSize().alpha(seen).blur(18.dp, BlurredEdgeTreatment.Rectangle), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High)
    }
}

/** A lens that never answers must not hide the camera. */
private const val LONGEST_VEIL_MS = 2_500L

/** The camera's work. The screen is tested through this. */
interface Shooter {
    /** Length of the current video, `null` when not recording. */
    val recordingSec: Long?
    val shot: Shot?
    val failed: Int?
    val front: Boolean
    val veil: Veil
    @Composable fun Preview(modifier: Modifier)
    fun photo()
    fun startVideo()
    fun stopVideo()
    fun flip()
    /** The choice was made. Without [keep] the file is deleted. */
    fun done(keep: Boolean)
}

/** With [run] the capture is linked to the current run and the user is asked about the memory. */
@Composable
fun CameraScreen(
    camera: Shooter, allowed: Boolean, inRun: Boolean, moving: Boolean, last: Media?, count: Int, onAllow: () -> Unit, onKeep: (Shot, Boolean) -> Unit,
    onGallery: () -> Unit, onClose: () -> Unit,
) {
    var video by remember { mutableStateOf(false) }
    val sec = camera.recordingSec
    BackHandler(sec != null) { camera.stopVideo() }
    HeldHigh(allowed && camera.front)
    Box(Modifier.fillMaxSize().ground()) {
        Column {
            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(38.dp)).background(Kip.Card), Alignment.Center) {
                if (allowed) {
                    camera.Preview(Modifier.fillMaxSize())
                    VeilView(camera.veil)
                } else Column(Modifier.padding(28.dp), Arrangement.spacedBy(14.dp)) {
                    KipText(stringResource(R.string.camera_permission), 18.sp, 600, maxLines = 4)
                    BigPill(stringResource(R.string.allow), onAllow)
                }
                Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    IconKey(KipIcons.Close, stringResource(R.string.close), { if (sec != null) camera.stopVideo() else onClose() }, background = Kip.Card2)
                    if (sec != null) Box(Modifier.heightIn(min = 36.dp).clip(CircleShape).background(Color(0xFFC73A3F)).padding(horizontal = 14.dp), Alignment.Center) {
                        KipText(timeText(sec), 17.sp, 700)
                    } else Box(Modifier.heightIn(min = 36.dp).clip(CircleShape).background(Kip.Card2).padding(horizontal = 14.dp), Alignment.Center) {
                        KipText(stringResource(R.string.asks_after_capture), 15.sp, 600)
                    }
                }
                val note = camera.failed ?: R.string.stop_while_shooting.takeIf { moving }
                if (note != null) Box(Modifier.align(Alignment.BottomCenter).padding(14.dp).clip(RoundedCornerShape(18.dp)).background(Color.Black).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    KipText(stringResource(note), 15.sp, 600, if (camera.failed != null) Kip.Error else Color.White, 3, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
            Row(Modifier.fillMaxWidth().height(58.dp), Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                if (sec == null) for ((value, name) in listOf(false to R.string.photo, true to R.string.video)) Chip(stringResource(name), video == value, background = Color.Transparent) { video = value }
            }
            Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 26.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Box(Modifier.size(56.dp)) {
                    if (last != null && sec == null) {
                        Box(Modifier.align(Alignment.BottomStart).size(52.dp).key(stringResource(R.string.open_gallery), RoundedCornerShape(14.dp), onClick = onGallery).border(2.dp, Color.White, RoundedCornerShape(14.dp))) {
                            MediaImage(last, Modifier.fillMaxSize())
                        }
                        if (count > 0) Box(Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape).background(Kip.Accent), Alignment.Center) {
                            KipText("$count", 13.sp, 700, readableOn(Kip.Accent))
                        }
                    }
                }
                val label = stringResource(if (sec != null) R.string.stop_video else if (video) R.string.start_video else R.string.take_photo)
                Shutter(label, if (video) Color(0xFFE5484D) else Color.White, sec != null) {
                    when {
                        !allowed -> onAllow()
                        sec != null -> camera.stopVideo()
                        video -> camera.startVideo()
                        else -> camera.photo()
                    }
                }
                Box(Modifier.size(56.dp)) {
                    if (sec == null) IconKey(KipIcons.Flip, stringResource(R.string.flip_camera), camera::flip, Modifier.size(52.dp), background = Kip.Card2)
                }
            }
        }
        val shot = camera.shot
        Popup(shot) { ShotSheet(it, inRun, { memory -> onKeep(it, memory); camera.done(true) }) { camera.done(false) } }
    }
}

@Composable
fun Shutter(label: String, color: Color, square: Boolean = false, onClick: () -> Unit) = Box(
    Modifier.size(76.dp).border(4.dp, Color.White, CircleShape).key(label, onClick = onClick), Alignment.Center,
) { Box(Modifier.size(if (square) 32.dp else 60.dp).clip(if (square) RoundedCornerShape(8.dp) else CircleShape).background(color)) }

/** A capture never enters a memory unasked. The panel closes only with a choice. */
@Composable
private fun ShotSheet(shot: Shot, inRun: Boolean, onKeep: (Boolean) -> Unit, onDelete: () -> Unit) {
    val video = shot.type == MediaType.Video
    Sheet(stringResource(if (video) R.string.video_recorded else R.string.photo_taken), { onKeep(false) }) {
        val preview = Media(runId = null, type = shot.type, file = shot.file.name, takenUtc = 0, zoneId = "UTC")
        MediaImage(preview, Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(26.dp)).photoEdge(RoundedCornerShape(26.dp)))
        KipText(stringResource(if (inRun) R.string.ask_add_to_memory else R.string.ask_save), 18.sp, 600)
        if (inRun) {
            BigPill(stringResource(R.string.add_to_memory), { onKeep(true) })
            BigPill(stringResource(R.string.keep_in_gallery), { onKeep(false) }, background = Kip.Card3, height = 54.dp)
        } else BigPill(stringResource(R.string.save_to_gallery), { onKeep(false) })
        BigPill(stringResource(R.string.delete), onDelete, background = Kip.Card3, height = 54.dp)
    }
}

/** The phone's camera. With [voice] the video has sound too. */
private class PhoneCamera(private val context: Context, private val dir: File, private val controller: LifecycleCameraController, private val voice: () -> Boolean) : Shooter {
    override var recordingSec by mutableStateOf<Long?>(null)
    override var shot by mutableStateOf<Shot?>(null)
    override var failed by mutableStateOf<Int?>(null)
    override var front by mutableStateOf(true)
    override val veil = Veil()
    private var view: PreviewView? = null
    private var recording: Recording? = null
    private var busy = false
    private val streaming = Observer<PreviewView.StreamState> { veil.streams(it == PreviewView.StreamState.STREAMING) }
    private val main = ContextCompat.getMainExecutor(context)

    @Composable
    override fun Preview(modifier: Modifier) = AndroidView(
        {
            PreviewView(it).apply {
                layoutParams = ViewGroup.LayoutParams(-1, -1)
                // So the corners can be rounded.
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                controller = this@PhoneCamera.controller
                view = this
                previewStreamState.observeForever(streaming)
            }
        }, modifier, onRelease = {
            it.previewStreamState.removeObserver(streaming)
            view = null
        },
    )

    private fun file(end: String) = File(dir.apply { mkdirs() }, "${UUID.randomUUID()}.$end")

    override fun photo() {
        if (busy || shot != null) return
        busy = true
        failed = null
        val file = file("jpg")
        try {
            controller.setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            controller.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), main, object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                    busy = false
                    shot = Shot(MediaType.Photo, file)
                }

                override fun onError(e: ImageCaptureException) = fail(file)
            })
        } catch (_: IllegalStateException) {
            fail(file)
        }
    }

    private fun fail(file: File) {
        busy = false
        recordingSec = null
        file.delete()
        failed = R.string.capture_failed
    }

    @SuppressLint("MissingPermission")
    override fun startVideo() {
        if (busy || shot != null) return
        busy = true
        failed = null
        val file = file("mp4")
        try {
            controller.setEnabledUseCases(CameraController.VIDEO_CAPTURE)
            recording = controller.startRecording(FileOutputOptions.Builder(file).build(), AudioConfig.create(voice()), main) { event ->
                when (event) {
                    is VideoRecordEvent.Status -> recordingSec = event.recordingStats.recordedDurationNanos / 1_000_000_000
                    is VideoRecordEvent.Finalize -> finished(event, file)
                }
            }
            recordingSec = 0
        } catch (_: IllegalStateException) {
            fail(file)
        }
    }

    /** A video cut short by a full disk or by leaving the app can still be watched and kept. */
    private fun finished(event: VideoRecordEvent.Finalize, file: File) {
        recording = null
        val sec = lengthOf(file)
        if (sec == null) return fail(file)
        busy = false
        recordingSec = null
        shot = Shot(MediaType.Video, file, sec)
        if (event.error == VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE) failed = R.string.capture_failed
    }

    private fun lengthOf(file: File): Long? = MediaMetadataRetriever().run {
        try {
            setDataSource(file.path)
            extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong()?.let { (it + 500) / 1000 }
        } catch (_: RuntimeException) {
            null
        } finally {
            release()
        }
    }

    override fun stopVideo() { recording?.stop() }

    override fun flip() {
        val next = if (controller.cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
        if (!runCatching { controller.hasCamera(next) }.getOrDefault(false)) return
        view?.bitmap?.let(veil::cover)
        controller.cameraSelector = next
        front = next == CameraSelector.DEFAULT_FRONT_CAMERA
    }

    override fun done(keep: Boolean) {
        if (!keep) shot?.file?.delete()
        shot = null
    }

    fun close() {
        recording?.stop()
        controller.unbind()
    }
}

/** Opens with the front camera. Says so in words when there is no camera or another app is using it. */
@Composable
fun rememberCamera(allowed: Boolean, dir: File, voice: Boolean): Shooter {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    val withVoice = androidx.compose.runtime.rememberUpdatedState(voice)
    val controller = remember { LifecycleCameraController(context) }
    val camera = remember { PhoneCamera(context, dir, controller) { withVoice.value } }
    LaunchedEffect(allowed) {
        if (!allowed) return@LaunchedEffect
        controller.setEnabledUseCases(CameraController.IMAGE_CAPTURE)
        controller.initializationFuture.addListener({
            try {
                controller.initializationFuture.get()
                controller.cameraSelector = listOf(CameraSelector.DEFAULT_FRONT_CAMERA, CameraSelector.DEFAULT_BACK_CAMERA).first(controller::hasCamera)
                camera.front = controller.cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA
                controller.bindToLifecycle(owner)
            } catch (_: Exception) {
                camera.failed = R.string.camera_failed
            }
        }, ContextCompat.getMainExecutor(context))
    }
    DisposableEffect(Unit) { onDispose { camera.close() } }
    return camera
}
