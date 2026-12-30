package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.playlistLink
import dev.kipmusic.core.webLink
import dev.kipmusic.data.Download
import dev.kipmusic.data.DownloadState
import dev.kipmusic.data.FeedItem
import dev.kipmusic.data.Music
import dev.kipmusic.data.Song
import dev.kipmusic.data.missing
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.left

/** Downloads that wait, run or failed, by the song they are for. */
val LocalLoading = staticCompositionLocalOf<Map<Long, Download>> { emptyMap() }

fun List<Download>.bySong(): Map<Long, Download> = filter { it.status != DownloadState.Done }.mapNotNull { one -> one.songId?.let { it to one } }.toMap()

/** Says that a song is not on the phone yet and how far its download is. */
@Composable
fun MissingMark(song: Song) {
    if (!song.missing) return
    val loading = LocalLoading.current[song.id]
    if (loading?.status == DownloadState.Running) return KipText("${loading.progress}%", 14.sp, 700)
    val text = stringResource(when (loading?.status) { null -> R.string.not_here; DownloadState.Failed -> loading.reason; else -> R.string.waiting })
    Glyph(
        when (loading?.status) { null -> KipIcons.Save; DownloadState.Failed -> KipIcons.Close; else -> KipIcons.Time }, 20.dp,
        if (loading?.status == DownloadState.Failed) Kip.Error else Kip.Dim, Modifier.semantics { contentDescription = text },
    )
}

/** Offers to download what is not here of a list, or tells how many are left. Says why the last try failed. */
@Composable
fun DownloadAll(songs: List<Song>, onDownload: (List<Song>) -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    val loading = LocalLoading.current
    val missing = songs.filter { it.missing }
    if (missing.isEmpty()) return
    val here = missing.mapNotNull { loading[it.id] }
    val waiting = here.count { it.status != DownloadState.Failed }
    if (waiting == 0) Column(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        here.firstOrNull()?.let {
            KipText(stringResource(it.reason), 15.sp, 600, Kip.OnGround, maxLines = 3, modifier = Modifier.padding(horizontal = 6.dp).semantics { liveRegion = LiveRegionMode.Polite })
            Said(it, Modifier.padding(horizontal = 6.dp))
        }
        Pill(counted(R.plurals.download_n, missing.size), { onDownload(missing) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), Kip.Card2, KipIcons.Save, size = 16.sp)
    } else Row(modifier.fillMaxWidth().heightIn(min = 50.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        KipText(counted(R.plurals.downloads_left, waiting), 16.sp, 600, Kip.OnGround, modifier = Modifier.weight(1f).padding(start = 6.dp).semantics { liveRegion = LiveRegionMode.Polite })
        if (waiting > 1) TextKey(stringResource(R.string.stop), onStop)
    }
}

/** The podcasts from the internet. */
@Composable
fun Feeds(music: Music, onOpen: (Long) -> Unit, onAdd: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    if (music.lists.feeds.isEmpty()) Hint(stringResource(R.string.feeds_empty), Modifier.padding(vertical = 8.dp))
    music.lists.feeds.forEach { feed ->
        val items = music.lists.feedItems.filter { it.feedId == feed.id }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 84.dp).clip(RoundedCornerShape(24.dp)).background(Kip.Card2).clickable(role = Role.Button) { onOpen(feed.id) }.padding(8.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            SongCover(feed.id, feed.coverFile, Modifier.size(68.dp).clip(RoundedCornerShape(18.dp)))
            Column(Modifier.weight(1f)) {
                KipText(feed.title, 18.sp, 700, maxLines = 2)
                val fresh = items.count { !it.heard }
                KipText(listOf(counted(R.plurals.n_episodes, items.size), counted(R.plurals.new_episodes, fresh)).joinToString(), 14.sp, color = Kip.Dim, maxLines = 2)
            }
            Glyph(KipIcons.Forward, 20.dp, Kip.Dim)
        }
    }
    BigPill(stringResource(R.string.add_podcast), onAdd, Modifier.padding(top = 6.dp), if (music.lists.feeds.isEmpty()) Kip.Accent else Kip.Card2, icon = KipIcons.Plus)
}

/** The episodes of one podcast. */
@Composable
fun FeedScreen(id: Long, music: Music, player: PlayerUi, commands: PlayerCommands, looking: Boolean, does: LibraryActions, onBack: () -> Unit) {
    val feed = music.lists.feeds.find { it.id == id } ?: return
    val ref = ListRef.Feed(id)
    val songs = music.songsIn(ref)
    val places = music.lists.feedItems.filter { it.feedId == id }.associateBy { it.songId }
    var sure by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().ground()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(8.dp)) {
            item {
                Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        IconKey(KipIcons.Back, stringResource(R.string.back), onBack, background = Kip.Card2)
                        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp, Alignment.End)) {
                            if (sure) Pill(stringResource(R.string.confirm_delete), { does.deleteList(ref, true); onBack() }, background = Kip.Error, size = 16.sp)
                            else {
                                IconKey(KipIcons.Repeat, stringResource(R.string.check_new), { does.refresh(ref) }, background = Kip.Card2, iconSize = 22.dp)
                                IconKey(KipIcons.Trash, stringResource(R.string.delete_podcast), { sure = true }, background = Kip.Card2, iconSize = 22.dp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                        SongCover(feed.id, feed.coverFile, Modifier.size(96.dp).clip(RoundedCornerShape(24.dp)))
                        Column(Modifier.weight(1f)) {
                            KipText(feed.title, 24.sp, 700, Kip.OnGround, maxLines = 3, modifier = Modifier.semantics { heading() })
                            if (feed.author.isNotEmpty() && feed.author != feed.title) KipText(feed.author, 15.sp, color = Kip.OnGround)
                            KipText(if (looking) stringResource(R.string.checking_new) else counted(R.plurals.n_episodes, songs.size), 15.sp, color = Kip.OnGround, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                    }
                }
            }
            items(songs, key = { it.id }) { song ->
                EpisodeLine(song, places[song.id], song.id == player.song?.id && player.playing, { commands.play(ref, song.id) }, { does.download(listOf(song)) }) { does.dropFile(song.id) }
            }
        }
        if (!LocalMenus.current) player.song?.let { MiniPlayer(it, player.playing, does.openPlayer, commands::toggle) }
    }
}

@Composable
private fun EpisodeLine(song: Song, place: FeedItem?, playing: Boolean, onPlay: () -> Unit, onDownload: () -> Unit, onDrop: () -> Unit) {
    val fmt = LocalFmt.current
    val stopped = place?.stoppedMs ?: 0
    val loading = LocalLoading.current[song.id]
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(20.dp)).background(if (playing) Kip.Card2 else Color.Transparent)
            .clickable(role = Role.Button, onClick = onPlay).padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Glyph(if (playing) KipIcons.Pause else KipIcons.Play, 20.dp, if (playing) Kip.Accent else if (song.missing) Kip.Off else Color.White)
        Column(Modifier.weight(1f).padding(start = 4.dp), Arrangement.spacedBy(3.dp)) {
            KipText(song.title, 17.sp, 600, if (place?.heard == true && stopped == 0L) Kip.Dim else Color.White, maxLines = 2)
            val length = when {
                stopped > 0 && song.durationSec > 0 -> stringResource(R.string.time_left, fmt.duration((song.durationSec - stopped / 1000).coerceAtLeast(60)))
                place?.heard == true -> stringResource(R.string.heard)
                song.durationSec > 0 -> fmt.duration(song.durationSec)
                else -> ""
            }
            KipText(listOf(place?.published?.let(fmt::dayAt).orEmpty(), length).filter { it.isNotEmpty() }.joinToString(), 14.sp, color = Kip.Dim, maxLines = 2)
            if (song.missing && loading?.status == DownloadState.Failed) KipText(stringResource(loading.reason), 14.sp, color = Kip.Error, maxLines = 3)
            if (stopped > 0 && song.durationSec > 0) Bar((stopped / 1000f / song.durationSec).coerceIn(0f, 1f), Modifier.fillMaxWidth(), 5.dp)
        }
        when {
            !song.missing -> IconKey(KipIcons.Trash, stringResource(R.string.drop_one, song.title), onDrop, tint = Kip.Dim, iconSize = 20.dp)
            loading != null && loading.status != DownloadState.Failed -> Row(Modifier.size(48.dp), Arrangement.Center, Alignment.CenterVertically) { MissingMark(song) }
            else -> IconKey(KipIcons.Save, stringResource(R.string.download_one, song.title), onDownload, iconSize = 22.dp)
        }
    }
}
