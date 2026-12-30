package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.data.Download
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.DownloadState
import dev.kipmusic.data.why
import dev.kipmusic.data.said
import dev.kipmusic.device.ImportItem
import dev.kipmusic.device.Reason

/** This many rows of what is going on stand over the sources, so a long playlist does not push them out of sight. */
private const val ON_TOP = 3

/** Where music can come from. What is loading or went wrong is said first. */
@Composable
fun AddScreen(
    items: List<ImportItem>, downloads: List<Download>, onRetry: (Long) -> Unit, onRemove: (Long) -> Unit,
    onPick: () -> Unit, onLink: (LinkKind) -> Unit, onOther: () -> Unit, onBack: () -> Unit, onSongs: (() -> Unit)? = null, onStop: () -> Unit = {},
) {
    // Android may stop an app in the background, adding would be left half done.
    val working = items.any { it is ImportItem.Working }
    val view = LocalView.current
    DisposableEffect(working) {
        view.keepScreenOn = working
        onDispose { view.keepScreenOn = false }
    }
    val order = listOf(DownloadState.Running, DownloadState.Failed, DownloadState.Queued)
    val first = downloads.filter { it.status in order }.sortedBy { order.indexOf(it.status) }.take(ON_TOP)
    val firstItems = items.filter { it is ImportItem.Working || it is ImportItem.Failed }.sortedBy { it is ImportItem.Failed }.take(ON_TOP)
    val rest = downloads - first.toSet()
    val restItems = items - firstItems.toSet()
    LazyColumn(
        Modifier.fillMaxSize().ground().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenTitle(stringResource(R.string.add_music), stringResource(R.string.add_where), onBack) }
        // In the middle of a run the next thing is to play them.
        if (onSongs != null) item { BigPill(stringResource(R.string.to_songs), onSongs) }
        if (first.isNotEmpty()) item {
            Heading(stringResource(R.string.downloads)) {
                if (downloads.count { it.status == DownloadState.Queued } > 1) TextKey(stringResource(R.string.stop_downloads), onStop)
            }
        }
        items(first) { DownloadRow(it, { onRetry(it.id) }) { onRemove(it.id) } }
        if (working) item { KipText(stringResource(R.string.keep_app_open), 15.sp, color = Kip.OnGround, maxLines = 3, modifier = Modifier.padding(horizontal = 4.dp)) }
        items(firstItems) { ItemRow(it) }
        item {
            Group(stringResource(R.string.from_web)) {
                SourceRow(KipIcons.Playlist, stringResource(R.string.playlist), stringResource(R.string.playlist_text)) { onLink(LinkKind.List) }
                SourceRow(KipIcons.Note, stringResource(R.string.one_song), stringResource(R.string.one_song_text)) { onLink(LinkKind.Song) }
                SourceRow(KipIcons.Mic, stringResource(R.string.podcast), stringResource(R.string.add_feed_text)) { onLink(LinkKind.Podcast) }
            }
        }
        item { Group(stringResource(R.string.from_phone)) { SourceRow(KipIcons.File, stringResource(R.string.audio_file), stringResource(R.string.audio_file_text), onPick) } }
        item { Group(stringResource(R.string.from_app)) { SourceRow(KipIcons.Menu, stringResource(R.string.other_app_which), stringResource(R.string.other_app_text), onOther) } }
        if (rest.isNotEmpty()) item { Heading(stringResource(R.string.downloads), Modifier.padding(top = 12.dp)) }
        items(rest) { DownloadRow(it, { onRetry(it.id) }) { onRemove(it.id) } }
        if (restItems.isNotEmpty()) item { Heading(stringResource(R.string.added), Modifier.padding(top = 12.dp)) }
        items(restItems) { ItemRow(it) }
    }
}

@Composable
private fun SourceRow(icon: ImageVector, title: String, text: String, onOpen: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(LocalRowShape.current).background(Kip.Card2).clickable(role = Role.Button, onClick = onOpen).semantics(true) {}.padding(horizontal = 14.dp, vertical = 12.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Kip.Card3), Alignment.Center) { Glyph(icon, 24.dp, Kip.Accent) }
    Column(Modifier.weight(1f)) {
        KipText(title, 17.sp, 700, maxLines = 2)
        KipText(text, 14.sp, color = Kip.Dim, maxLines = 4)
    }
    Glyph(KipIcons.Forward, 22.dp, Kip.Dim)
}

/** Music of another app: how it works, the choice for the runs and the apps to open. */
@Composable
fun OtherAppScreen(on: Boolean, other: OtherMusic, onUse: (Boolean) -> Unit, onBack: () -> Unit) = Page(gap = 12.dp) {
    Title(stringResource(R.string.other_app), onBack, 28.sp)
    KipText(stringResource(R.string.other_how), 16.sp, color = Kip.OnGround, maxLines = 8, modifier = Modifier.padding(horizontal = 4.dp))
    ToggleRow(stringResource(R.string.other_app_use), stringResource(R.string.other_app_which), on, onUse)
    if (other.apps.isNotEmpty()) Group(stringResource(R.string.other_app_open)) {
        other.apps.forEach { (app, name) -> LinkRow(stringResource(R.string.open_app, name), "", { other.onOpen(app) }) }
    }
}

@Composable
private fun ItemRow(item: ImportItem) {
    val status = when (item) {
        is ImportItem.Working -> R.string.adding
        is ImportItem.Added -> R.string.ready
        is ImportItem.Exists -> R.string.already_added
        is ImportItem.Failed -> when (item.reason) {
            Reason.NotAudio -> R.string.not_audio
            Reason.Unsupported -> R.string.unsupported_format
            Reason.Unreadable -> R.string.unreadable
            Reason.NoSpace -> R.string.no_space
        }
    }
    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.Center) {
        KipText(item.name, 17.sp, 600)
        KipText(stringResource(status), 14.sp, color = if (item is ImportItem.Failed) Kip.Error else Color.White, maxLines = 2)
    }
}

@Composable
private fun DownloadRow(item: Download, onRetry: () -> Unit, onRemove: () -> Unit) {
    val failed = item.status == DownloadState.Failed
    val status = when (item.status) {
        DownloadState.Queued -> stringResource(R.string.waiting)
        DownloadState.Running -> stringResource(R.string.downloading, item.progress)
        DownloadState.Done -> stringResource(R.string.ready)
        DownloadState.Failed -> stringResource(item.reason)
    }
    val name = item.title.ifEmpty { item.url.removePrefix("https://") }
    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                KipText(name, 17.sp, 600)
                KipText(status, 14.sp, color = if (failed) Kip.Error else Color.White, maxLines = 3)
                if (failed) Said(item)
            }
            if (failed) TextKey(stringResource(R.string.try_again), onRetry)
            if (item.status != DownloadState.Running) IconKey(KipIcons.Close, stringResource(R.string.remove_from_list, name), onRemove, tint = Kip.Dim, iconSize = 20.dp)
        }
        if (item.status == DownloadState.Running) Bar(item.progress / 100f)
    }
}

/** The downloader's own words. They tell what to repair when YouTube changes something. */
@Composable
internal fun Said(item: Download, modifier: Modifier = Modifier) {
    item.said?.takeIf { item.why == DownloadError.Outdated || item.why == DownloadError.Gone }?.let { KipText(it, 12.sp, color = Kip.Dim, maxLines = 4, modifier = modifier) }
}

/** Why it did not arrive. */
internal val Download.reason: Int
    get() = when (why) {
        DownloadError.BadLink -> R.string.error_link
        DownloadError.Gone -> R.string.error_removed
        DownloadError.Outdated -> R.string.error_outdated
        DownloadError.NoSpace -> R.string.no_space
        DownloadError.NotAudio -> R.string.not_audio
        DownloadError.Connection, null -> R.string.error_connection
    }
