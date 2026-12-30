package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.localOf
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Episode
import dev.kipmusic.data.Media
import dev.kipmusic.data.Music
import dev.kipmusic.data.Run
import dev.kipmusic.data.Show
import dev.kipmusic.device.EpisodeUi
import dev.kipmusic.ui.scene.SelfieView
import kotlin.random.Random

/** The own recordings and the podcasts from the internet. Pressing a podcast of the recordings leaves only its episodes. */
@Composable
fun PodcastScreen(
    shows: List<Show>, episodes: List<Episode>, runs: List<Run>, onNew: (String, Int) -> Unit, music: Music = Music(), onFeed: (Long) -> Unit = {}, onFind: (String) -> Unit = {},
    onOpen: (Long) -> Unit,
) {
    val fmt = LocalFmt.current
    var only by rememberSaveable { mutableStateOf<Long?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var listening by rememberSaveable { mutableStateOf(episodes.isEmpty() && music.lists.feeds.isNotEmpty()) }
    var linking by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().ground()) {
        Page(gap = 6.dp) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                KipText(stringResource(R.string.podcast), 34.sp, 700, modifier = Modifier.semantics { heading() })
                if (episodes.isNotEmpty() && !listening) KipText(counted(R.plurals.episodes_time, episodes.size, fmt.duration(episodes.sumOf { it.durationSec })), 15.sp, color = Kip.Dim)
            }
            Segments(listOf(false to stringResource(R.string.my_recordings), true to stringResource(R.string.listened)), listening, { listening = it })
            if (listening) return@Page Feeds(music, onFeed) { linking = true }
            Row(Modifier.fillMaxWidth().tip(Tip.Shows).horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), Arrangement.spacedBy(10.dp)) {
                shows.forEach { show ->
                    val on = only == show.id
                    Column(
                        Modifier.width(128.dp).clip(CardShape).clickable(role = Role.Button) { only = if (on) null else show.id }.semantics { selected = on },
                        Arrangement.spacedBy(4.dp),
                    ) {
                        ShowArt(show.color, 128.dp, 24.dp, if (on) Color.White else null)
                        KipText(show.name, 15.sp, 600, maxLines = 2, modifier = Modifier.padding(horizontal = 2.dp))
                        KipText(counted(R.plurals.n_episodes, episodes.count { it.showId == show.id }), 14.sp, color = Kip.Dim, modifier = Modifier.padding(horizontal = 2.dp))
                    }
                }
                Column(
                    Modifier.size(128.dp).clip(RoundedCornerShape(24.dp)).dashed(24.dp).clickable(role = Role.Button) { adding = true },
                    Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
                ) {
                    Glyph(KipIcons.Plus, 28.dp)
                    KipText(stringResource(R.string.new_podcast), 15.sp, 600)
                }
            }
            Heading(stringResource(R.string.latest_episodes))
            val shown = episodes.filter { only == null || it.showId == only }.sortedByDescending { it.recordedUtc }
            if (shown.isEmpty()) Hint(stringResource(R.string.podcast_empty))
            shown.forEach { item -> EpisodeRow(item, shows.find { it.id == item.showId }, runs.find { it.id == item.runId }) { onOpen(item.id) } }
        }
        Popup(linking) { FeedLinkSheet({ linking = false }, onFind) }
        Popup(adding) { AlbumSheet({ adding = false }, stringResource(R.string.new_podcast), onNew) }
    }
}

@Composable
private fun ShowArt(color: Int, size: Dp, corner: Dp, ring: Color? = null) = Box(
    Modifier.size(size).clip(RoundedCornerShape(corner)).background(ring ?: rgb(color)).padding(if (ring == null) 0.dp else 3.dp).clip(RoundedCornerShape(corner - 3.dp)).background(rgb(color)),
    Alignment.Center,
) { Glyph(KipIcons.Voice, size * .46f, Color.Black) }

@Composable
fun EpisodeRow(episode: Episode, show: Show?, run: Run?, onOpen: () -> Unit) {
    val fmt = LocalFmt.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).key(shape = RoundedCornerShape(18.dp), onClick = onOpen).padding(4.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        ShowArt(show?.color ?: ListColors[0], 54.dp, 16.dp)
        Column(Modifier.weight(1f)) {
            KipText(episode.title, 17.sp, 600)
            val day = fmt.dayOrToday(localOf(episode.recordedUtc, episode.zoneId).toLocalDate())
            KipText(listOfNotNull(day, run?.let { "${fmt.distanceUnit(it.distanceM)} ${fmt.place(it.place)}" }).joinToString(), 14.sp, color = Kip.Dim)
        }
        KipText(timeText(episode.durationSec), 15.sp, 600)
    }
}

/** What can be done with an episode. Volumes are 0-100. */
class EpisodeActions(
    val toggle: () -> Unit = {}, val seek: (Long) -> Unit = {}, val volume: (Int) -> Unit = {}, val rename: (String) -> Unit = {},
    val delete: () -> Unit = {}, val memory: () -> Unit = {}, val back: () -> Unit = {},
)

@Composable
fun EpisodeScreen(episode: Episode, show: Show?, run: Run?, photo: Media?, now: EpisodeUi?, does: EpisodeActions) {
    val fmt = LocalFmt.current
    var naming by rememberSaveable { mutableStateOf(false) }
    val length = episode.durationSec * 1000
    val position = now?.positionMs ?: 0
    Box(Modifier.fillMaxSize().ground()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(252.dp).clip(RoundedCornerShape(38.dp))) {
                if (photo != null) MediaImage(photo, Modifier.fillMaxSize()) else SelfieView(LocalScene.current, 1f, 0f, 0f, 342f, Modifier.fillMaxSize())
                Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.SpaceBetween) {
                    IconKey(KipIcons.Back, stringResource(R.string.back), does.back, background = Kip.Card2)
                    IconKey(KipIcons.Trash, stringResource(R.string.delete_episode), does.delete, background = Kip.Card2, iconSize = 22.dp)
                }
                Box(Modifier.align(Alignment.BottomStart).padding(14.dp)) { ShowArt(show?.color ?: ListColors[0], 62.dp, 18.dp) }
            }
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp), Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KipText(episode.title, 26.sp, 700, maxLines = 2, modifier = Modifier.weight(1f).semantics { heading() })
                    IconKey(KipIcons.Pencil, stringResource(R.string.rename), { naming = true }, iconSize = 20.dp)
                }
                Column {
                    if (show != null) KipText(show.name, 15.sp, 600)
                    val at = localOf(episode.recordedUtc, episode.zoneId)
                    KipText(
                        "${fmt.day(at.toLocalDate())}, ${fmt.clock(at)}" + (run?.let { ". ${fmt.distanceUnit(it.distanceM)}, ${fmt.place(it.place)}" } ?: ""), 15.sp, color = Kip.Dim, maxLines = 2,
                    )
                }
                EpisodeBar(episode.id, position, length, does.seek)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                    TextKey(stringResource(R.string.back_seconds), { does.seek(position - 15_000) }, color = Color.White)
                    IconKey(
                        if (now?.playing == true) KipIcons.Pause else KipIcons.Play, stringResource(if (now?.playing == true) R.string.pause else R.string.play), does.toggle,
                        Modifier.size(84.dp, 64.dp), Color.Black, 32.dp, Color.White,
                    )
                    TextKey(stringResource(R.string.forward_seconds), { does.seek(position + 30_000) }, color = Color.White)
                }
                Card(gap = 4.dp) {
                    var drag by remember { mutableStateOf<Float?>(null) }
                    val value = drag ?: ((now?.volume ?: episode.musicVolume) / 100f)
                    val percent = stringResource(R.string.percent, (value * 100).toInt())
                    val name = stringResource(R.string.background_music)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        KipText(name, 16.sp, 600)
                        KipText(percent, 16.sp)
                    }
                    KipText(now?.song ?: stringResource(R.string.no_music), 14.sp, color = Kip.Dim)
                    Slider(value, name, percent, { drag = it }) { drag = null; does.volume((it * 100).toInt()) }
                }
                if (run != null) BigPill(stringResource(R.string.open_run_memory), does.memory, background = Kip.Card2, height = 52.dp)
            }
        }
        Popup(naming) {
            var name by rememberSaveable { mutableStateOf(episode.title) }
            fun save() {
                if (name.isNotBlank()) does.rename(name.trim())
                naming = false
            }
            Sheet(stringResource(R.string.rename), { naming = false }) {
                Field(name, { name = it.take(60) }, stringResource(R.string.name_label), Modifier.fillMaxWidth(), onDone = ::save)
                BigPill(stringResource(R.string.save), ::save)
            }
        }
    }
}

/** The sound bars are decoration and do not show the loudness. The slider below moves through the episode. */
@Composable
private fun EpisodeBar(id: Long, position: Long, length: Long, onSeek: (Long) -> Unit) {
    var drag by remember(id) { mutableStateOf<Float?>(null) }
    val part = drag ?: if (length > 0) (position.toFloat() / length).coerceIn(0f, 1f) else 0f
    val bars = remember(id) { Random(id).let { r -> List(46) { .2f + .8f * r.nextFloat() } } }
    val shown = timeText((part * length).toLong() / 1000)
    Column {
        Box(
            Modifier.fillMaxWidth().height(52.dp).clearAndSetSemantics {}.drawBehind {
                val step = size.width / bars.size
                bars.forEachIndexed { i, h ->
                    val tall = size.height * h
                    drawRoundRect(if ((i + .5f) / bars.size <= part) Color.White else Kip.Edge, Offset(i * step, (size.height - tall) / 2), Size(step * .52f, tall), CornerRadius(step / 2))
                }
            },
        )
        Slider(part, stringResource(R.string.episode_position), "$shown / ${timeText(length / 1000)}", { drag = it }) { drag = null; onSeek((it.toDouble() * length).toLong()) }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            KipText(shown, 15.sp, 600)
            KipText(timeText(length / 1000), 15.sp, 600)
        }
    }
}
