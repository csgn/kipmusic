package dev.kipmusic.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Song
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.device.PlayerUi
import kotlinx.coroutines.delay

/** Bütün şarkılar. [songs] yüklenene kadar `null`. */
@Composable
fun LibraryScreen(
    songs: List<Song>?,
    player: PlayerUi,
    commands: PlayerCommands,
    onAdd: () -> Unit,
    onOpenPlayer: () -> Unit,
    onDelete: (Long) -> Unit,
    onUndo: (Long) -> Unit,
    onFavorite: (Long, Boolean) -> Unit,
) {
    var menu by remember { mutableStateOf<Song?>(null) }
    var deleted by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(deleted) {
        if (deleted != null) {
            delay(UNDO_MS)
            deleted = null
        }
    }

    Box(Modifier.fillMaxSize().background(Kip.Bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Header(songs?.size, onAdd)
            Box(Modifier.weight(1f)) {
                when {
                    songs == null -> Unit
                    songs.isEmpty() -> KipText(
                        stringResource(R.string.kutuphane_bos), 17.sp, color = Kip.Dim, maxLines = 6, modifier = Modifier.padding(16.dp),
                    )
                    else -> LazyColumn(contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 8.dp)) {
                        items(songs, key = { it.id }) { song ->
                            SongRow(song, song.id == player.song?.id, { commands.play(ListRef.All, song.id) }, { menu = song })
                        }
                    }
                }
            }
            deleted?.let { id ->
                UndoBar {
                    onUndo(id)
                    deleted = null
                }
            }
            player.song?.let { MiniPlayer(it, player.playing, onOpenPlayer, commands::toggle) }
        }
        menu?.let { song ->
            SongMenu(
                song,
                onClose = { menu = null },
                onFavorite = {
                    onFavorite(song.id, !song.favorite)
                    menu = null
                },
                onDelete = {
                    onDelete(song.id)
                    deleted = song.id
                    menu = null
                },
            )
        }
    }
}

private const val UNDO_MS = 6_000L

@Composable
private fun Header(count: Int?, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 12.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            KipText(stringResource(R.string.muzik), 34.sp, 700, modifier = Modifier.semantics { heading() })
            if (count != null && count > 0) KipText(stringResource(R.string.sarki_sayisi, count), 15.sp, color = Kip.Dim, maxLines = 2)
        }
        Pill(stringResource(R.string.muzik_ekle), onAdd, Modifier.heightIn(min = 46.dp), Kip.Accent, KipIcons.Plus, size = 16.sp)
    }
}

@Composable
private fun SongRow(song: Song, current: Boolean, onPlay: () -> Unit, onMenu: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (current) Kip.Card2 else Color.Transparent)
            .clickable(role = Role.Button, onClick = onPlay)
            .padding(start = 6.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        SongCover(song.id, song.coverFile, Modifier.size(48.dp).clip(RoundedCornerShape(13.dp)))
        Names(song, Modifier.weight(1f))
        KipText(timeText(song.durationSec), 14.sp)
        IconKey(KipIcons.More, stringResource(R.string.secenekler, song.title), onMenu, iconSize = 24.dp)
    }
}

@Composable
private fun Names(song: Song, modifier: Modifier) = Column(modifier) {
    KipText(song.title, 17.sp, 600)
    if (song.artist.isNotEmpty()) KipText(song.artist, 14.sp, color = Kip.Dim)
}

@Composable
private fun MiniPlayer(song: Song, playing: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    val label = stringResource(R.string.calari_ac, song.title)
    Row(
        Modifier
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .clip(RoundedCornerShape(31.dp))
            .background(Kip.Card2)
            .padding(end = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 62.dp)
                .clickable(onClick = onOpen)
                .clearAndSetSemantics {
                    contentDescription = label
                    role = Role.Button
                    onClick { onOpen(); true }
                }
                .padding(horizontal = 9.dp),
            Arrangement.spacedBy(11.dp),
            Alignment.CenterVertically,
        ) {
            SongCover(song.id, song.coverFile, Modifier.size(44.dp).clip(CircleShape))
            Names(song, Modifier.weight(1f))
        }
        IconKey(
            if (playing) KipIcons.Pause else KipIcons.Play,
            stringResource(if (playing) R.string.muzigi_duraklat else R.string.muzigi_cal),
            onToggle, Modifier.size(48.dp), Color.Black, 22.dp, Color.White,
        )
    }
}

@Composable
private fun UndoBar(onUndo: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Kip.Card3)
            .padding(start = 18.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KipText(
            stringResource(R.string.sarki_silindi), 16.sp, 600,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        Pill(stringResource(R.string.geri_al), onUndo, background = Color.White, size = 16.sp)
    }
}

@Composable
private fun SongMenu(song: Song, onClose: () -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit) {
    BackHandler(onBack = onClose)
    val close = stringResource(R.string.secenekleri_kapat)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                .semantics { contentDescription = close },
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(Kip.Card2)
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(16.dp),
            Arrangement.spacedBy(6.dp),
        ) {
            KipText(song.title, 19.sp, 700, maxLines = 2, modifier = Modifier.padding(6.dp).semantics { heading() })
            MenuRow(
                stringResource(if (song.favorite) R.string.favoriden_cikar else R.string.favorile),
                if (song.favorite) KipIcons.HeartFull else KipIcons.Heart, Color.White, onFavorite,
            )
            MenuRow(stringResource(R.string.sarkiyi_sil), null, Kip.Error, onDelete)
        }
    }
}

@Composable
private fun MenuRow(text: String, icon: ImageVector?, color: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(CircleShape)
            .background(Kip.Card3)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        if (icon != null) Glyph(icon, 22.dp, color)
        KipText(text, 17.sp, 600, color, maxLines = 2)
    }
}
