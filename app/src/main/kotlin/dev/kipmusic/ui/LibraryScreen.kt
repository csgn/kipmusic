package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import dev.kipmusic.R
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.timeText
import dev.kipmusic.data.DownloadState
import dev.kipmusic.data.Music
import dev.kipmusic.data.Song
import dev.kipmusic.data.missing
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.device.PlayerUi

/** What can be done in the library. */
class LibraryActions(
    val add: () -> Unit = {}, val openPlayer: () -> Unit = {}, val openList: (ListRef) -> Unit = {},
    val delete: (Long) -> Unit = {}, val undo: (Long) -> Unit = {}, val favorite: (Long, Boolean) -> Unit = { _, _ -> },
    val setTag: (song: Long, tag: Long, on: Boolean) -> Unit = { _, _, _ -> }, val newTag: (song: Long, name: String) -> Unit = { _, _ -> },
    val setAlbum: (song: Long, album: Long, on: Boolean) -> Unit = { _, _, _ -> },
    /** If opened from a song's options, that song joins the album too. */
    val newAlbum: (name: String, color: Int, song: Long?) -> Unit = { _, _, _ -> },
    val newMood: (name: String, color: Int, tags: Set<Long>) -> Unit = { _, _, _ -> },
    /** With `true` the songs of the album go too. */
    val deleteList: (ListRef, Boolean) -> Unit = { _, _ -> },
    val download: (List<Song>) -> Unit = {}, val stopDownloads: () -> Unit = {},
    /** The song stays and can be downloaded again. */
    val dropFile: (Long) -> Unit = {},
    /** Looks for what is new in a playlist or a podcast. */
    val refresh: (ListRef) -> Unit = {},
)

enum class LibraryTab { Songs, Albums, Moods }

private const val FAVORITES = -1L

/** Songs, albums and moods. [music] is `null` until loaded. [undoable] is the last delete that can be undone. */
@Composable
fun LibraryScreen(music: Music?, undoable: Long?, player: PlayerUi, commands: PlayerCommands, does: LibraryActions) {
    var tab by rememberSaveable { mutableStateOf(LibraryTab.Songs) }
    var menu by rememberSaveable { mutableStateOf<Long?>(null) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    val songs = music?.songs

    Box(Modifier.fillMaxSize().ground()) {
        Column(Modifier.fillMaxSize()) {
            Header(songs?.size, songs?.count { it.missing } ?: 0, does.add)
            if (music != null && songs!!.isEmpty()) KipText(
                stringResource(R.string.library_empty), 17.sp, color = Kip.Dim, maxLines = 6, modifier = Modifier.weight(1f).padding(16.dp),
            )
            if (music != null && songs!!.isNotEmpty()) {
                Segments(
                    listOf(
                        LibraryTab.Songs to stringResource(R.string.songs), LibraryTab.Albums to stringResource(R.string.albums),
                        LibraryTab.Moods to stringResource(R.string.moods),
                    ), tab, { tab = it }, Modifier.padding(horizontal = 12.dp).tip(Tip.Kinds),
                )
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        LibraryTab.Songs -> Songs(music, player, commands, does) { menu = it }
                        LibraryTab.Albums -> Albums(music, does.openList) { sheet = true }
                        LibraryTab.Moods -> Moods(music, does.openList) { sheet = true }
                    }
                }
            }
            Popup(undoable) { id -> UndoBar(stringResource(R.string.song_deleted), { does.undo(id) }) }
            // Over the menus the player stands on every page.
            if (!LocalMenus.current) player.song?.let { Box(Modifier.tip(Tip.Mini)) { MiniPlayer(it, player.playing, does.openPlayer, commands::toggle) } }
        }
        val song = songs?.find { it.id == menu }
        Popup(song.takeIf { !sheet }) { SongSheet(it, music!!, does, { sheet = true }) { menu = null } }
        Popup(sheet && tab != LibraryTab.Moods) { AlbumSheet({ sheet = false }) { name, color -> does.newAlbum(name, color, menu) } }
        Popup(music.takeIf { sheet && tab == LibraryTab.Moods }) { MoodSheet(it, { sheet = false }, does.newMood) }
    }
}

@Composable
private fun Header(count: Int?, missing: Int, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 12.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            KipText(stringResource(R.string.music), 34.sp, 700, modifier = Modifier.semantics { heading() })
            if (count != null && count > 0) KipText(if (missing == 0) counted(R.plurals.songs_on_phone, count) else counted(R.plurals.songs_part_missing, count, missing), 15.sp, color = Kip.Dim, maxLines = 3)
        }
        Pill(stringResource(R.string.add_music), onAdd, Modifier.tip(Tip.AddMusic).heightIn(min = 46.dp), Kip.Accent, KipIcons.Plus, size = 16.sp)
    }
}

@Composable
private fun Songs(music: Music, player: PlayerUi, commands: PlayerCommands, does: LibraryActions, onMenu: (Long) -> Unit) {
    var filter by rememberSaveable { mutableStateOf<Long?>(null) }
    val used = music.lists.songTags.mapTo(HashSet()) { it.tagId }
    val tags = music.lists.tags.filter { it.id in used }
    val anyFavorite = music.songs.any { it.favorite }
    // A filter whose last song was deleted removes itself.
    val now = filter?.takeIf { (it == FAVORITES && anyFavorite) || it in used }
    val shown = when (now) { null -> music.songs; FAVORITES -> music.songsIn(ListRef.Favorites); else -> music.songsWithAny(setOf(now)) }
    Column {
        if (tags.isNotEmpty() || anyFavorite) Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp),
        ) {
            Chip(stringResource(R.string.all), now == null) { filter = null }
            if (anyFavorite) Chip(stringResource(R.string.favorites), now == FAVORITES) { filter = FAVORITES }
            tags.forEach { tag -> Chip(tag.name, now == tag.id) { filter = tag.id } }
        } else Box(Modifier.height(8.dp))
        DownloadAll(shown, does.download, does.stopDownloads, Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp))
        val list = if (now == FAVORITES) ListRef.Favorites else ListRef.All
        LazyColumn(contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 8.dp)) {
            items(shown, key = { it.id }) { song -> SongRow(song, music, song.id == player.song?.id, { commands.play(list, song.id) }) { onMenu(song.id) } }
        }
    }
}

/** Without [onMenu] the options key is not drawn. */
@Composable
fun SongRow(song: Song, music: Music, current: Boolean, onPlay: () -> Unit, onMenu: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (current) Kip.Card2 else Color.Transparent)
            .clickable(role = Role.Button, onClick = onPlay)
            .padding(start = 6.dp, end = if (onMenu == null) 14.dp else 0.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        SongCover(song.id, song.coverFile, Modifier.size(48.dp).clip(RoundedCornerShape(13.dp)))
        val tags = music.tagsOf(song.id).let { own -> music.lists.tags.filter { it.id in own } }.joinToString { it.name }
        Names(song, Modifier.weight(1f), listOf(song.artist, tags).filter { it.isNotEmpty() }.joinToString(". "))
        MissingMark(song)
        if (song.durationSec > 0) KipText(timeText(song.durationSec), 14.sp)
        if (onMenu != null) IconKey(KipIcons.More, stringResource(R.string.options_for, song.title), onMenu, iconSize = 24.dp)
    }
}

@Composable
private fun Names(song: Song, modifier: Modifier, under: String = song.artist) = Column(modifier) {
    KipText(song.title, 17.sp, 600)
    if (under.isNotEmpty()) KipText(under, 14.sp, color = Kip.Dim)
}

/** `6 songs, 23 min` */
@Composable
fun songsText(songs: List<Song>) = counted(R.plurals.songs_minutes, songs.size, (songs.sumOf { it.durationSec } + 30) / 60)

@Composable
private fun Albums(music: Music, onOpen: (ListRef) -> Unit, onNew: () -> Unit) = Column(
    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp), Arrangement.spacedBy(14.dp),
) {
    (music.lists.albums + null).chunked(2).forEach { line ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            line.forEach { album ->
                if (album == null) Column(
                    Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(28.dp)).dashed(28.dp).clickable(role = Role.Button, onClick = onNew),
                    Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
                ) {
                    Glyph(KipIcons.Plus, 28.dp)
                    KipText(stringResource(R.string.new_album), 16.sp, 600)
                } else {
                    val songs = music.songsIn(ListRef.Album(album.id))
                    Column(Modifier.weight(1f).clip(CardShape).clickable(role = Role.Button) { onOpen(ListRef.Album(album.id)) }) {
                        AlbumArt(album.color, songs, Modifier.fillMaxWidth().aspectRatio(1f))
                        KipText(album.name, 17.sp, 600, maxLines = 2, modifier = Modifier.padding(top = 8.dp, start = 2.dp))
                        KipText(counted(R.plurals.n_songs, songs.size), 14.sp, color = Kip.Dim, modifier = Modifier.padding(start = 2.dp))
                    }
                }
            }
            if (line.size == 1) Box(Modifier.weight(1f))
        }
    }
}

/** The first song's cover in front, the second behind it like a record. */
@Composable
fun AlbumArt(color: Int, songs: List<Song>, modifier: Modifier) = BoxWithConstraints(modifier.clip(RoundedCornerShape(28.dp)).background(rgb(color))) {
    val side = maxWidth * .58f
    songs.getOrNull(1)?.let { SongCover(it.id, it.coverFile, Modifier.align(Alignment.Center).offset(x = side * .33f).size(side * .92f).clip(CircleShape)) }
    songs.firstOrNull()?.let { SongCover(it.id, it.coverFile, Modifier.align(Alignment.Center).offset(x = side * -.12f).size(side).clip(RoundedCornerShape(24.dp))) }
}

@Composable
private fun Moods(music: Music, onOpen: (ListRef) -> Unit, onNew: () -> Unit) = Column(
    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp), Arrangement.spacedBy(8.dp),
) {
    Hint(stringResource(R.string.mood_intro))
    music.lists.moods.forEach { mood ->
        val ink = readableOn(rgb(mood.color))
        val tags = music.tagsOfMood(mood.id).let { own -> music.lists.tags.filter { it.id in own } }.joinToString { it.name }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 92.dp).key(shape = RoundedCornerShape(26.dp), background = rgb(mood.color)) { onOpen(ListRef.Mood(mood.id)) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                KipText(mood.name, 22.sp, 700, ink)
                KipText(tags, 15.sp, color = ink)
                KipText(songsText(music.songsIn(ListRef.Mood(mood.id))), 15.sp, 700, ink)
            }
            Glyph(KipIcons.Forward, 24.dp, ink)
        }
    }
    Row(
        Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(26.dp)).dashed(26.dp).clickable(role = Role.Button, onClick = onNew),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Glyph(KipIcons.Plus, 24.dp)
        KipText(stringResource(R.string.new_mood), 16.sp, 600)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Chips(content: @Composable FlowRowScope.() -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun SongSheet(song: Song, music: Music, does: LibraryActions, onNewAlbum: () -> Unit, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    fun addTag() {
        if (name.isNotBlank()) does.newTag(song.id, name)
        name = ""
    }
    Sheet("", onClose) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            SongCover(song.id, song.coverFile, Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
            Column(Modifier.weight(1f)) {
                KipText(song.title, 22.sp, 700, maxLines = 2, modifier = Modifier.semantics { heading() })
                if (song.artist.isNotEmpty()) KipText(song.artist, 15.sp, color = Kip.Dim)
            }
        }
        Heading(stringResource(R.string.albums))
        val inAlbums = music.albumsOf(song.id)
        Chips {
            music.lists.albums.forEach { album -> Chip(album.name, album.id in inAlbums, background = Kip.Card3) { does.setAlbum(song.id, album.id, album.id !in inAlbums) } }
            Row(
                Modifier.heightIn(min = 44.dp).clip(CircleShape).dashed(22.dp).clickable(role = Role.Button, onClick = onNewAlbum).padding(horizontal = 14.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
            ) {
                Glyph(KipIcons.Plus, 18.dp)
                KipText(stringResource(R.string.new_album), 16.sp, 600)
            }
        }
        Heading(stringResource(R.string.tags))
        val own = music.tagsOf(song.id)
        if (music.lists.tags.isNotEmpty()) Chips {
            music.lists.tags.forEach { tag -> Chip(tag.name, tag.id in own, background = Kip.Card3) { does.setTag(song.id, tag.id, tag.id !in own) } }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            val hint = stringResource(R.string.new_tag)
            Field(name, { name = it.take(24) }, hint, Modifier.weight(1f), hint, onDone = ::addTag)
            Pill(stringResource(R.string.add), ::addTag, Modifier.heightIn(min = 52.dp), if (name.isBlank()) Kip.Off else Color.White, size = 16.sp)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            MenuRow(
                stringResource(if (song.favorite) R.string.remove_favorite else R.string.add_favorite),
                if (song.favorite) KipIcons.HeartFull else KipIcons.Heart, Color.White, Modifier.weight(1f),
            ) { does.favorite(song.id, !song.favorite) }
            MenuRow(stringResource(R.string.delete_song), KipIcons.Trash, Kip.Error, Modifier.weight(1f)) {
                does.delete(song.id)
                onClose()
            }
        }
        if (song.missing) Row(Modifier.fillMaxWidth()) {
            val loading = LocalLoading.current[song.id]
            when {
                loading == null || loading.status == DownloadState.Failed -> MenuRow(stringResource(R.string.download), KipIcons.Save, Color.White, Modifier.weight(1f)) { does.download(listOf(song)) }
                loading.status == DownloadState.Running -> MenuRow(stringResource(R.string.downloading, loading.progress), KipIcons.Save, Kip.Dim, Modifier.weight(1f)) {}
                else -> MenuRow(stringResource(R.string.waiting), KipIcons.Time, Kip.Dim, Modifier.weight(1f)) {}
            }
        }
        BigPill(stringResource(R.string.done), { addTag(); onClose() })
    }
}

/** A new album and a new podcast use the same panel. */
@Composable
fun AlbumSheet(onClose: () -> Unit, title: String = stringResource(R.string.new_album), onCreate: (String, Int) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var color by rememberSaveable { mutableStateOf(ListColors[0]) }
    fun create() {
        if (name.isBlank()) return
        onCreate(name, color)
        onClose()
    }
    Sheet(title, onClose) {
        KipText(stringResource(R.string.name_label), 16.sp, 600)
        Field(name, { name = it.take(40) }, stringResource(R.string.name_label), Modifier.fillMaxWidth(), onDone = ::create)
        KipText(stringResource(R.string.color), 16.sp, 600)
        ColorPicker(color) { color = it }
        BigPill(stringResource(R.string.create), ::create, Modifier.padding(top = 8.dp), if (name.isBlank()) Kip.Off else Kip.Accent)
    }
}

@Composable
private fun MoodSheet(music: Music, onClose: () -> Unit, onCreate: (String, Int, Set<Long>) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var color by rememberSaveable { mutableStateOf(ListColors[music.lists.moods.size % ListColors.size]) }
    var chosen by remember { mutableStateOf(emptySet<Long>()) }
    val ready = name.isNotBlank() && chosen.isNotEmpty()
    Sheet(stringResource(R.string.new_mood), onClose) {
        KipText(stringResource(R.string.name_label), 16.sp, 600)
        Field(name, { name = it.take(40) }, stringResource(R.string.name_label), Modifier.fillMaxWidth())
        KipText(stringResource(R.string.tags), 16.sp, 600)
        if (music.lists.tags.isEmpty()) Hint(stringResource(R.string.no_tags)) else Chips {
            music.lists.tags.forEach { tag -> Chip(tag.name, tag.id in chosen, background = Kip.Card3) { chosen = if (tag.id in chosen) chosen - tag.id else chosen + tag.id } }
        }
        val match = music.songsWithAny(chosen)
        if (chosen.isNotEmpty()) KipText(counted(R.plurals.songs_match, match.size, (match.sumOf { it.durationSec } + 30) / 60), 16.sp, 600)
        KipText(stringResource(R.string.color), 16.sp, 600)
        ColorPicker(color) { color = it }
        BigPill(stringResource(R.string.create), {
            if (ready) {
                onCreate(name, color, chosen)
                onClose()
            }
        }, Modifier.padding(top = 8.dp), if (ready) Kip.Accent else Kip.Off)
    }
}

/** The songs of an album or a mood. */
@Composable
fun ListScreen(ref: ListRef, music: Music, player: PlayerUi, commands: PlayerCommands, does: LibraryActions, onBack: () -> Unit) {
    val songs = music.songsIn(ref)
    val color = when (ref) {
        is ListRef.Album -> music.lists.albums.find { it.id == ref.id }?.color
        is ListRef.Mood -> music.lists.moods.find { it.id == ref.id }?.color
        else -> null
    } ?: ListColors[0]
    var sure by remember { mutableStateOf(false) }
    val back = rgb(color)
    val ink = readableOn(back)
    // The songs that would be in no album afterwards.
    val own = if (ref is ListRef.Album) music.onlyIn(ref.id) else emptyList()
    fun delete(withSongs: Boolean) {
        does.deleteList(ref, withSongs)
        onBack()
    }
    Column(Modifier.fillMaxSize().ground()) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp)).background(back).padding(12.dp), Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                IconKey(KipIcons.Back, stringResource(R.string.back), onBack, background = Color.Black)
                val label = stringResource(if (ref is ListRef.Mood) R.string.delete_mood else R.string.delete_album)
                if (sure && own.isNotEmpty()) IconKey(KipIcons.Close, stringResource(R.string.cancel), { sure = false }, background = Color.Black, iconSize = 22.dp)
                else if (sure) Pill(stringResource(R.string.confirm_delete), { delete(false) }, background = Kip.Error, size = 16.sp)
                else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ref is ListRef.Album && music.lists.albums.find { it.id == ref.id }?.sourceUrl != null) IconKey(KipIcons.Repeat, stringResource(R.string.check_new), { does.refresh(ref) }, background = Color.Black, iconSize = 22.dp)
                    IconKey(KipIcons.Trash, label, { sure = true }, background = Color.Black, iconSize = 22.dp)
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    KipText(music.nameOf(ref).orEmpty(), 32.sp, 700, ink, maxLines = 2, modifier = Modifier.semantics { heading() })
                    KipText(songsText(songs), 16.sp, 600, ink)
                }
                val first = songs.firstOrNull { !it.missing }
                if (first != null) IconKey(
                    KipIcons.Play, stringResource(R.string.play), { commands.play(ref, first.id) }, Modifier.size(60.dp), Color.White, 28.dp, Color.Black,
                )
            }
        }
        val below = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp)
        if (sure && own.isNotEmpty()) Column(below, Arrangement.spacedBy(8.dp)) {
            Pill(counted(R.plurals.album_and_songs, own.size), { delete(true) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), Kip.Error, KipIcons.Trash, size = 16.sp)
            Pill(stringResource(R.string.only_album), { delete(false) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), Kip.Card2, size = 16.sp)
        } else DownloadAll(songs, does.download, does.stopDownloads, below)
        if (songs.isEmpty()) Hint(stringResource(R.string.list_empty), Modifier.padding(16.dp).weight(1f))
        else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(6.dp)) {
            items(songs, key = { it.id }) { song -> SongRow(song, music, song.id == player.song?.id, { commands.play(ref, song.id) }, null) }
        }
        if (!LocalMenus.current) player.song?.let { MiniPlayer(it, player.playing, does.openPlayer, commands::toggle) }
    }
}

@Composable
fun MiniPlayer(song: Song, playing: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    val label = stringResource(R.string.open_player, song.title)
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
            Column(Modifier.weight(1f)) {
                SongTitle(song.title, 17.sp)
                if (song.artist.isNotEmpty()) KipText(song.artist, 14.sp, color = Kip.Dim)
            }
        }
        IconKey(
            if (playing) KipIcons.Pause else KipIcons.Play,
            stringResource(if (playing) R.string.pause_music else R.string.play_music),
            onToggle, Modifier.size(48.dp), Color.Black, 22.dp, Color.White,
        )
    }
}

@Composable
private fun MenuRow(text: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .heightIn(min = 52.dp)
            .clip(CircleShape)
            .background(Kip.Card3)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Glyph(icon, 22.dp, color)
        KipText(text, 15.sp, 600, color, maxLines = 2)
    }
}
