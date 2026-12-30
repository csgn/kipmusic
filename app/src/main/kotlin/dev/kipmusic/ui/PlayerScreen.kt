package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Repeat
import dev.kipmusic.core.timeText
import dev.kipmusic.data.SOURCE_PODCAST
import dev.kipmusic.data.online
import dev.kipmusic.device.Offline
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.ui.scene.LocalAir
import dev.kipmusic.ui.scene.Part

/** [empty] means there is no music at all, so the only way on is [onAdd]. Pulled down it goes [onDown], [onMobile] allows mobile data and plays. */
@Composable
fun PlayerScreen(
    ui: PlayerUi, listName: String, commands: PlayerCommands, onLibrary: () -> Unit, onHeadset: () -> Unit, empty: Boolean = false, onDown: () -> Unit = {}, onMobile: () -> Unit = {}, onAdd: () -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxSize().pulledDown(onDown).ground()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).fillMaxWidth().heightIn(min = maxHeight),
            Arrangement.SpaceBetween,
        ) {
            Column {
                CoverHeader(ui, listName, commands::toggleFavorite, onLibrary)
                Column(
                    Modifier
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .padding(16.dp),
                    Arrangement.spacedBy(10.dp),
                ) {
                    SongTitle(ui.song?.title ?: stringResource(R.string.no_music), 36.sp, modifier = Modifier.semantics { heading() })
                    // The row keeps its place without an artist, so the keys do not move.
                    KipText(ui.under().orEmpty(), 18.sp)
                    if (ui.song != null) {
                        Position(ui, commands::seekTo)
                        Keys(ui, commands)
                        ui.trouble?.let { TroubleCard(it, if (it == Offline.Mobile) onMobile else commands::toggle) }
                    } else BigPill(stringResource(if (empty) R.string.add_music else R.string.pick_song), if (empty) onAdd else onLibrary, icon = if (empty) KipIcons.Plus else KipIcons.Note)
                }
            }
            Pill(
                stringResource(R.string.headset_keys), onHeadset,
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                    .tip(Tip.Headset)
                    .fillMaxWidth()
                    .heightIn(min = 54.dp),
                Color.White, size = 19.sp,
            )
        }
    }
}

/** Says why nothing plays and offers the way on. */
@Composable
private fun TroubleCard(why: Offline, onGo: () -> Unit) = Card(Modifier.padding(top = 6.dp)) {
    KipText(
        stringResource(when (why) { Offline.Mobile -> R.string.stuck_mobile_text; Offline.NoNetwork -> R.string.stuck_offline_text; Offline.Refused -> R.string.stuck_refused_text }),
        16.sp, 600, maxLines = 5, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    BigPill(stringResource(if (why == Offline.Mobile) R.string.mobile_stream else R.string.try_again), onGo)
}

/** The line under the title: the artist, or what keeps the song from playing. */
@Composable
internal fun PlayerUi.under(): String? = when {
    song == null -> null
    trouble != null -> stringResource(when (trouble) { Offline.Mobile -> R.string.stuck_mobile; Offline.NoNetwork -> R.string.stuck_offline; Offline.Refused -> R.string.stuck_refused })
    loading && song.online -> stringResource(R.string.stream_loading)
    else -> song.artist
}

@Composable
private fun CoverHeader(ui: PlayerUi, list: String, onFavorite: () -> Unit, onLibrary: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(bottomStart = 38.dp, bottomEnd = 38.dp)).background(LocalAir.current?.card ?: Kip.Card)) {
        val song = ui.song
        if (song != null) SongCover(song.id, song.coverFile, Modifier.fillMaxSize())
        else Part(LocalScene.current, "app-player", 84f, Modifier.align(Alignment.Center).padding(top = 40.dp).size(180.dp).clip(RoundedCornerShape(44.dp)).background(Color(0xFF1D3B73)))
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            val label = stringResource(R.string.open_library, list)
            Row(
                Modifier
                    .weight(1f, false)
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .clickable(onClick = onLibrary)
                    .clearAndSetSemantics {
                        contentDescription = label
                        role = Role.Button
                        onClick { onLibrary(); true }
                    }
                    .padding(horizontal = 16.dp),
                Arrangement.spacedBy(8.dp),
                Alignment.CenterVertically,
            ) {
                Glyph(KipIcons.List, 20.dp)
                KipText(list, 16.sp, 600, modifier = Modifier.weight(1f, false))
            }
            ui.song?.takeIf { it.source != SOURCE_PODCAST }?.let { song ->
                IconKey(
                    if (song.favorite) KipIcons.HeartFull else KipIcons.Heart,
                    stringResource(if (song.favorite) R.string.remove_favorite else R.string.add_favorite),
                    onFavorite, Modifier.size(48.dp), iconSize = 28.dp, background = Color.Black,
                )
            }
        }
    }
}

@Composable
private fun Position(ui: PlayerUi, onSeek: (Long) -> Unit) {
    var dragged by remember(ui.song?.id) { mutableStateOf<Float?>(null) }
    val fraction = dragged ?: if (ui.durationMs > 0) (ui.positionMs.toFloat() / ui.durationMs).coerceIn(0f, 1f) else 0f
    val now = timeText(if (dragged != null) (fraction * ui.durationMs).toLong() / 1000 else ui.positionMs / 1000)
    val total = timeText(ui.durationMs / 1000)
    Column {
        Slider(fraction, stringResource(R.string.song_position), "$now / $total", { dragged = it }) {
            dragged = null
            if (ui.durationMs > 0) onSeek((it.toDouble() * ui.durationMs).toLong())
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            KipText(now, 16.sp, 600)
            KipText(total, 16.sp, 600)
        }
    }
}

@Composable
private fun Keys(ui: PlayerUi, commands: PlayerCommands) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp).tip(Tip.MusicKeys), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        val shuffle = stringResource(if (ui.shuffle) R.string.on else R.string.off)
        // Speech is moved by seconds, it is neither shuffled nor repeated.
        val speech = ui.list is ListRef.Feed
        if (speech) TextKey(stringResource(R.string.back_seconds), { commands.seekTo((ui.positionMs - 15_000).coerceAtLeast(0)) }, color = Color.White)
        else IconKey(
            KipIcons.Shuffle, stringResource(R.string.shuffle), { commands.setShuffle(!ui.shuffle) },
            Modifier.size(48.dp).semantics { stateDescription = shuffle }, if (ui.shuffle) Kip.Accent else Kip.Off,
        )
        IconKey(KipIcons.Previous, stringResource(R.string.previous_song), commands::previous, Modifier.size(60.dp), iconSize = 36.dp)
        IconKey(
            if (ui.playing) KipIcons.Pause else KipIcons.Play,
            stringResource(if (ui.playing) R.string.pause_music else R.string.play_music),
            commands::toggle, Modifier.size(92.dp, 76.dp), Color.Black, 40.dp, Kip.Accent,
        )
        IconKey(KipIcons.Next, stringResource(R.string.next_song), commands::next, Modifier.size(60.dp), iconSize = 36.dp)
        if (speech) TextKey(stringResource(R.string.forward_seconds), { commands.seekTo((ui.positionMs + 30_000).coerceAtMost(ui.durationMs)) }, color = Color.White)
        else Box {
            val repeat = stringResource(
                when (ui.repeat) {
                    Repeat.Off -> R.string.off
                    Repeat.All -> R.string.repeat_list
                    Repeat.One -> R.string.repeat_song
                },
            )
            IconKey(
                KipIcons.Repeat, stringResource(R.string.repeat), { commands.setRepeat(ui.repeat.next()) },
                Modifier.size(48.dp).semantics { stateDescription = repeat }, if (ui.repeat == Repeat.Off) Kip.Off else Kip.Accent,
            )
            if (ui.repeat == Repeat.One) {
                KipText(
                    "1", 13.sp, 700, Kip.Accent,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = (-3).dp, y = 1.dp).clearAndSetSemantics {},
                )
            }
        }
    }
}
