package dev.kipmusic.ui

import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import dev.kipmusic.R
import dev.kipmusic.core.localOf
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Breather
import dev.kipmusic.data.Episode
import dev.kipmusic.data.Media
import dev.kipmusic.data.MediaType
import dev.kipmusic.data.Play
import dev.kipmusic.data.Run
import dev.kipmusic.data.Show
import kotlinx.coroutines.delay
import java.io.File

/** Photos and videos by run. Newest first. */
@Composable
fun GalleryScreen(media: List<Media>, runs: List<Run>, onShoot: () -> Unit, onOpen: (Long) -> Unit, onMemory: (Long) -> Unit) {
    val fmt = LocalFmt.current
    var type by rememberSaveable { mutableStateOf<MediaType?>(null) }
    val byId = runs.associateBy { it.id }
    val shown = media.filter { type == null || it.type == type }
    val groups = grouped(shown, runs)
    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    KipText(stringResource(R.string.gallery), 34.sp, 700, modifier = Modifier.semantics { heading() })
                    if (media.isNotEmpty()) {
                        val from = media.mapNotNull { it.runId }.distinct().size
                        KipText("${counted(R.plurals.n_memories, media.size)}, ${counted(R.plurals.n_runs, from)}", 15.sp, color = Kip.Dim)
                    }
                }
                Pill(stringResource(R.string.capture), onShoot, Modifier.tip(Tip.Shoot).heightIn(min = 46.dp), Kip.Accent, KipIcons.Camera)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(null to R.string.all, MediaType.Photo to R.string.photo, MediaType.Video to R.string.video).forEach { (value, name) ->
                    Chip(stringResource(name), type == value) { type = value }
                }
            }
        }
        if (shown.isEmpty()) item { Hint(stringResource(R.string.gallery_empty), Modifier.padding(top = 16.dp)) }
        groups.forEach { (key, items) ->
            val run = key.first?.let(byId::get)
            item(key = "$key") {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 6.dp)
                        .then(if (run == null) Modifier else Modifier.key(shape = RoundedCornerShape(14.dp)) { onMemory(run.id) }).padding(horizontal = 4.dp),
                    Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                ) {
                    KipText(fmt.dayOrToday(run?.day ?: items.first().day), 17.sp, 700)
                    KipText(run?.let { "${fmt.distanceUnit(it.distanceM)}, ${fmt.place(it.place)}" } ?: stringResource(R.string.outside_run), 15.sp, color = Kip.Dim, modifier = Modifier.weight(1f))
                    if (run != null) Glyph(KipIcons.Forward, 22.dp)
                }
            }
            items.chunked(2).forEach { line -> item(key = line.first().id) { Pair(line, onOpen) } }
        }
    }
}

/** Grouped by run, or by day outside a run. */
private fun grouped(media: List<Media>, runs: List<Run>): List<Pair<Pair<Long?, java.time.LocalDate?>, List<Media>>> {
    val known = runs.mapTo(HashSet()) { it.id }
    return media.sortedByDescending { it.takenUtc }.groupBy { if (it.runId in known) it.runId to null else null to it.day }.toList()
}

/** Swiping follows the order shown in the gallery. */
fun galleryOrder(media: List<Media>, runs: List<Run>): List<Media> = grouped(media, runs).flatMap { it.second }

val Media.day get() = localOf(takenUtc, zoneId).toLocalDate()

@Composable
private fun Pair(line: List<Media>, onOpen: (Long) -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
    line.forEach { Thumb(it, Modifier.weight(1f)) { onOpen(it.id) } }
    if (line.size == 1) Box(Modifier.weight(1f))
}

@Composable
private fun Thumb(media: Media, modifier: Modifier, onOpen: () -> Unit) {
    val fmt = LocalFmt.current
    val at = localOf(media.takenUtc, media.zoneId)
    val video = media.type == MediaType.Video
    val label = "${stringResource(if (video) R.string.video else R.string.photo)}, ${fmt.day(at.toLocalDate())} ${fmt.clock(at)}"
    Box(
        modifier.aspectRatio(.77f).clip(RoundedCornerShape(24.dp)).clickable(onClick = onOpen)
            .clearAndSetSemantics { contentDescription = label; role = Role.Button; onClick { onOpen(); true } },
    ) {
        MediaImage(media, Modifier.fillMaxSize().photoEdge(RoundedCornerShape(24.dp)))
        if (video) Row(
            Modifier.align(Alignment.BottomStart).padding(8.dp).clip(CircleShape).background(Color.Black).padding(horizontal = 9.dp, vertical = 4.dp),
            Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
        ) {
            Glyph(KipIcons.Play, 12.dp)
            KipText(timeText(media.durationSec ?: 0), 14.sp, 600)
        }
    }
}

/** One photo or video. [all] is the gallery's order, swiped left and right. [song] is what played while capturing. */
@Composable
fun PhotoScreen(
    media: Media, all: List<Media>, run: Run?, song: Play?, onMove: (Long) -> Unit, onInMemory: (Boolean) -> Unit, onDelete: () -> Unit,
    onMemory: () -> Unit, onBack: () -> Unit,
) {
    val fmt = LocalFmt.current
    val at = all.indexOfFirst { it.id == media.id }
    fun move(by: Int) { all.getOrNull(at + by)?.let { onMove(it.id) } }
    val swipe by rememberUpdatedState(::move)
    val video = media.type == MediaType.Video
    val collage = media.type == MediaType.Collage
    Column(Modifier.fillMaxSize().ground()) {
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(38.dp)).background(Kip.Card).photoEdge(RoundedCornerShape(38.dp)).pointerInput(Unit) {
                var moved = 0f
                detectHorizontalDragGestures({ moved = 0f }, { if (moved < -44.dp.toPx()) swipe(1) else if (moved > 44.dp.toPx()) swipe(-1) }) { _, by -> moved += by }
            },
        ) {
            if (video) Video(media) else MediaImage(media, Modifier.fillMaxSize(), if (collage) ContentScale.Fit else ContentScale.Crop)
            Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                IconKey(KipIcons.Back, stringResource(R.string.back), onBack, background = Kip.Card2)
                Box(Modifier.heightIn(min = 34.dp).clip(CircleShape).background(Kip.Card2).padding(horizontal = 14.dp), Alignment.Center) {
                    KipText("${at + 1} / ${all.size}", 16.sp, 600)
                }
                IconKey(KipIcons.Trash, stringResource(if (video) R.string.delete_video else if (collage) R.string.delete_collage else R.string.delete_photo), onDelete, background = Kip.Card2, iconSize = 22.dp)
            }
            if (at > 0) IconKey(KipIcons.Back, stringResource(R.string.previous_memory), { move(-1) }, Modifier.align(Alignment.CenterStart).padding(start = 10.dp), background = Kip.Card2)
            if (at < all.lastIndex) IconKey(KipIcons.Forward, stringResource(R.string.next_memory), { move(1) }, Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), background = Kip.Card2)
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(4.dp)) {
            val time = localOf(media.takenUtc, media.zoneId)
            KipText("${fmt.day(time.toLocalDate())}, ${fmt.clock(time)}", 20.sp, 700)
            KipText(
                run?.let { "${fmt.distanceUnit(it.distanceM)}, ${timeText(it.activeSec)}, ${fmt.rateUnit(it.distanceM, it.activeSec)}" } ?: stringResource(R.string.outside_run), 16.sp,
            )
            // A collage is made of the run, it is not a moment of it.
            if (run != null && !collage) {
                Row(Modifier.heightIn(min = 26.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Glyph(KipIcons.Note, 18.dp, Kip.Dim)
                    val name = song?.let { listOf(it.title, it.artist).filter(String::isNotEmpty).joinToString() }
                    KipText(if (name == null) stringResource(R.string.run_without_music) else stringResource(R.string.now_playing, name), 15.sp, color = Kip.Dim)
                }
                ToggleRow(stringResource(R.string.show_in_memory), media.inMemory, onInMemory)
            }
            if (run != null) BigPill(stringResource(R.string.open_run_memory), onMemory, background = Color.White, height = 54.dp)
        }
    }
}

/** The video keeps its own proportions and fills the area. */
@Composable
private fun Video(media: Media) {
    val context = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    var ratio by remember { mutableFloatStateOf(0f) }
    val player = remember(media.file) {
        ExoPlayer.Builder(context.applicationContext).setHandleAudioBecomingNoisy(true).build().apply {
            setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(File(context.filesDir, "media/${media.file}"))))
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                override fun onVideoSizeChanged(size: VideoSize) { if (size.height > 0) ratio = size.width * size.pixelWidthHeightRatio / size.height }
            })
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        AndroidView(::TextureView, Modifier.then(if (ratio > 0) Modifier.aspectRatio(ratio) else Modifier.fillMaxSize()), update = { player.setVideoTextureView(it) })
        if (!playing) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .15f)))
        Box(
            Modifier.size(76.dp).key(stringResource(if (playing) R.string.pause_video else R.string.play_video), background = Color.Black.copy(alpha = if (playing) .25f else .85f)) {
                if (playing) player.pause() else {
                    if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                    player.play()
                }
            }, Alignment.Center,
        ) { Glyph(if (playing) KipIcons.Pause else KipIcons.Play, 34.dp) }
    }
}

/** Name given to a run by its time of day. */
@Composable
fun runTitle(run: Run): String = stringResource(
    when (run.local.hour) {
        in 4..10 -> R.string.title_morning
        in 11..16 -> R.string.title_day
        in 17..21 -> R.string.title_evening
        else -> R.string.title_night
    }, LocalFmt.current.place(run.place),
)

/** The memory of a run: measures, photos, podcast, songs and a note. */
@Composable
fun MemoryScreen(
    run: Run, breathers: List<Breather>, media: List<Media>, episodes: List<Episode>, shows: List<Show>, plays: List<Play>,
    onPhoto: (Long) -> Unit, onEpisode: (Long) -> Unit, onNote: (String) -> Unit, onDelete: () -> Unit, onCollage: () -> Unit, onBack: () -> Unit,
) {
    val fmt = LocalFmt.current
    val inside = media.filter { it.inMemory }.sortedBy { it.takenUtc }
    Column(Modifier.fillMaxSize().ground().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(262.dp).clip(RoundedCornerShape(38.dp))) {
            val cover = inside.firstOrNull()
            if (cover != null) MediaImage(cover, Modifier.fillMaxSize().photoEdge(RoundedCornerShape(38.dp))) else dev.kipmusic.ui.scene.SelfieView(LocalScene.current, 1f, 0f, 0f, 342f, Modifier.fillMaxSize())
            IconKey(KipIcons.Back, stringResource(R.string.back), onBack, Modifier.padding(12.dp), background = Kip.Card2)
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), Arrangement.spacedBy(12.dp)) {
            Column {
                KipText(runTitle(run), 28.sp, 700, maxLines = 2, modifier = Modifier.semantics { heading() })
                KipText("${fmt.longDay(run.day)}, ${fmt.clock(run.local)}", 15.sp, color = Kip.Dim)
            }
            RunStats(run)
            val pauses = if (breathers.isEmpty()) stringResource(R.string.no_breaks)
            else counted(R.plurals.breaks_time, breathers.size, timeText(breathers.sumOf { it.durationSec }))
            val sky = listOfNotNull(fmt.weather(run.weather).replaceFirstChar { it.lowercase(fmt.locale) }, run.tempC?.let(fmt.units::temperature)).joinToString(" ")
            KipText("${fmt.place(run.place)}, $sky. $pauses", 16.sp, maxLines = 2)
            inside.chunked(2).forEach { Pair(it, onPhoto) }
            val others = media.filter { !it.inMemory }
            if (others.isNotEmpty()) BigPill(stringResource(R.string.add_photo), { onPhoto(others.first().id) }, background = Kip.Card2, height = 50.dp, icon = KipIcons.Plus)
            BigPill(stringResource(R.string.collage_make), onCollage, height = 50.dp, icon = KipIcons.Share)
            if (episodes.isNotEmpty()) {
                Heading(stringResource(R.string.podcast), Modifier.padding(top = 6.dp))
                episodes.forEach { item -> EpisodeRow(item, shows.find { it.id == item.showId }, run) { onEpisode(item.id) } }
            }
            if (plays.isNotEmpty()) {
                Heading(stringResource(R.string.played_songs), Modifier.padding(top = 6.dp))
                plays.sortedBy { it.startUtc }.forEach { play ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        KipText(fmt.clock(localOf(play.startUtc, run.zoneId)), 15.sp, color = Kip.Dim)
                        Column(Modifier.weight(1f)) {
                            KipText(play.title, 16.sp, 600)
                            if (play.artist.isNotEmpty()) KipText(play.artist, 14.sp, color = Kip.Dim)
                        }
                    }
                }
            }
            Heading(stringResource(R.string.note), Modifier.padding(top = 6.dp))
            var note by rememberSaveable(run.id) { mutableStateOf(run.note) }
            val save by rememberUpdatedState(onNote)
            LaunchedEffect(note) {
                if (note == run.note) return@LaunchedEffect
                delay(500)
                save(note)
            }
            // The last letters are kept even when leaving right after typing.
            DisposableEffect(run.id) { onDispose { save(note) } }
            Field(note, { note = it }, stringResource(R.string.note), Modifier.fillMaxWidth(), stringResource(R.string.note_hint), lines = 3)
            BigPill(stringResource(R.string.delete_run), onDelete, Modifier.padding(top = 8.dp), Kip.Card2, 50.dp, KipIcons.Trash)
        }
    }
}
