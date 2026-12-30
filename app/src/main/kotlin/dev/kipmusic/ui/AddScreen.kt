package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.playlistLink
import dev.kipmusic.core.webLink
import dev.kipmusic.core.youtubeLink
import dev.kipmusic.data.Download
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.DownloadState
import dev.kipmusic.device.ImportItem
import dev.kipmusic.device.Reason

@Composable
fun AddScreen(
    items: List<ImportItem>, downloads: List<Download>, shared: String, onDownload: (String) -> Unit, onRetry: (Long) -> Unit, onRemove: (Long) -> Unit,
    onPick: () -> Unit, onBack: () -> Unit, onSongs: (() -> Unit)? = null, onStop: () -> Unit = {}, onFind: (String) -> Unit = {},
) {
    var link by rememberSaveable(shared) { mutableStateOf(shared) }
    var wrong by rememberSaveable(shared) { mutableStateOf(false) }
    fun download() {
        val url = youtubeLink(link)
        val list = playlistLink(link) ?: webLink(link)
        wrong = url == null && list == null && link.isNotBlank()
        if (url != null) onDownload(url) else if (list != null) onFind(list)
        if (!wrong) link = ""
    }
    // Android may stop an app in the background, adding would be left half done.
    val working = items.any { it is ImportItem.Working }
    val view = LocalView.current
    DisposableEffect(working) {
        view.keepScreenOn = working
        onDispose { view.keepScreenOn = false }
    }
    LazyColumn(
        Modifier.fillMaxSize().ground().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenTitle(stringResource(R.string.add_music), stringResource(R.string.link_or_file), onBack) }
        item {
            val label = stringResource(R.string.youtube_link)
            Column(Modifier.padding(top = 6.dp), Arrangement.spacedBy(8.dp)) {
                KipText(label, 18.sp, 700, modifier = Modifier.semantics { heading() })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Field(link, { link = it; wrong = false }, label, Modifier.weight(1f), "https://youtu.be/…", onDone = ::download)
                    Pill(stringResource(if (youtubeLink(link) == null && (playlistLink(link) ?: webLink(link)) != null) R.string.open_link else R.string.download), ::download, Modifier.heightIn(min = 52.dp), Kip.Accent)
                }
                // The link of a song inside a playlist names both.
                val whole = playlistLink(link)
                if (whole != null && youtubeLink(link) != null) Pill(stringResource(R.string.whole_list), { onFind(whole) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), Kip.Card2, KipIcons.List, size = 16.sp)
                if (!wrong) KipText(stringResource(R.string.link_hint), 14.sp, color = Kip.Dim, maxLines = 3)
                else KipText(stringResource(R.string.invalid_link), 15.sp, 600, Kip.Error, 2, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        item {
            Pill(
                stringResource(R.string.pick_files), onPick,
                Modifier.padding(top = 6.dp).fillMaxWidth().heightIn(min = 56.dp), Kip.Card2, KipIcons.File,
            )
        }
        // In the middle of a run the next thing is to play them.
        if (onSongs != null) item { BigPill(stringResource(R.string.to_songs), onSongs) }
        if (downloads.isNotEmpty()) item {
            Heading(stringResource(R.string.downloads), Modifier.padding(top = 12.dp)) {
                if (downloads.count { it.status == DownloadState.Queued } > 1) TextKey(stringResource(R.string.stop_downloads), onStop)
            }
        }
        items(downloads) { DownloadRow(it, { onRetry(it.id) }) { onRemove(it.id) } }
        if (items.isNotEmpty()) item {
            KipText(
                stringResource(R.string.added), 18.sp, 700,
                modifier = Modifier.padding(top = 12.dp).semantics { heading() },
            )
        }
        if (working) item { KipText(stringResource(R.string.keep_app_open), 15.sp, color = Kip.Dim, maxLines = 3) }
        items(items) { ItemRow(it) }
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
        DownloadState.Failed -> stringResource(
            when (DownloadError.entries.find { it.name == item.error }) {
                DownloadError.BadLink -> R.string.error_link
                DownloadError.Gone -> R.string.error_removed
                DownloadError.Outdated -> R.string.error_outdated
                DownloadError.NoSpace -> R.string.no_space
                DownloadError.NotAudio -> R.string.not_audio
                DownloadError.Connection, null -> R.string.error_connection
            },
        )
    }
    val name = item.title.ifEmpty { item.url.removePrefix("https://") }
    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                KipText(name, 17.sp, 600)
                KipText(status, 14.sp, color = if (failed) Kip.Error else Color.White, maxLines = 3)
            }
            if (failed) TextKey(stringResource(R.string.try_again), onRetry)
            if (item.status != DownloadState.Running) IconKey(KipIcons.Close, stringResource(R.string.remove_from_list, name), onRemove, tint = Kip.Dim, iconSize = 20.dp)
        }
        if (item.status == DownloadState.Running) Bar(item.progress / 100f)
    }
}
