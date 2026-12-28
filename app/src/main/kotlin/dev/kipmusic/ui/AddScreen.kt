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
import dev.kipmusic.core.youtubeLink
import dev.kipmusic.data.Download
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.DownloadState
import dev.kipmusic.device.ImportItem
import dev.kipmusic.device.Reason

@Composable
fun AddScreen(
    items: List<ImportItem>, downloads: List<Download>, shared: String, onDownload: (String) -> Unit, onRetry: (Long) -> Unit, onRemove: (Long) -> Unit,
    onPick: () -> Unit, onBack: () -> Unit,
) {
    var link by rememberSaveable(shared) { mutableStateOf(shared) }
    var wrong by rememberSaveable(shared) { mutableStateOf(false) }
    fun download() {
        val url = youtubeLink(link)
        wrong = url == null && link.isNotBlank()
        if (url != null) {
            onDownload(url)
            link = ""
        }
    }
    // Android arka plandaki uygulamayı durdurabilir, ekleme yarım kalırdı.
    val working = items.any { it is ImportItem.Working } || downloads.any { it.status == DownloadState.Queued || it.status == DownloadState.Running }
    val view = LocalView.current
    DisposableEffect(working) {
        view.keepScreenOn = working
        onDispose { view.keepScreenOn = false }
    }
    LazyColumn(
        Modifier.fillMaxSize().background(Kip.Bg).windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenTitle(stringResource(R.string.muzik_ekle), stringResource(R.string.telefondaki_dosyalar), onBack) }
        item {
            val label = stringResource(R.string.youtube_linki)
            Column(Modifier.padding(top = 6.dp), Arrangement.spacedBy(8.dp)) {
                KipText(label, 18.sp, 700, modifier = Modifier.semantics { heading() })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Field(link, { link = it; wrong = false }, label, Modifier.weight(1f), "https://youtu.be/…", onDone = ::download)
                    Pill(stringResource(R.string.indir), ::download, Modifier.heightIn(min = 52.dp), Kip.Accent)
                }
                if (wrong) KipText(stringResource(R.string.link_gecersiz), 15.sp, 600, Kip.Error, 2, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        item {
            Pill(
                stringResource(R.string.dosya_sec), onPick,
                Modifier.padding(top = 6.dp).fillMaxWidth().heightIn(min = 56.dp), Kip.Card2, KipIcons.File,
            )
        }
        if (downloads.isNotEmpty()) item {
            KipText(stringResource(R.string.indirilenler), 18.sp, 700, modifier = Modifier.padding(top = 12.dp).semantics { heading() })
        }
        items(downloads) { DownloadRow(it, { onRetry(it.id) }) { onRemove(it.id) } }
        if (items.isNotEmpty()) item {
            KipText(
                stringResource(R.string.eklenenler), 18.sp, 700,
                modifier = Modifier.padding(top = 12.dp).semantics { heading() },
            )
        }
        if (working) item { KipText(stringResource(R.string.acik_kalmali), 15.sp, color = Kip.Dim, maxLines = 3) }
        items(items) { ItemRow(it) }
    }
}

@Composable
private fun ItemRow(item: ImportItem) {
    val status = when (item) {
        is ImportItem.Working -> R.string.ekleniyor
        is ImportItem.Added -> R.string.hazir
        is ImportItem.Exists -> R.string.zaten_var
        is ImportItem.Failed -> when (item.reason) {
            Reason.NotAudio -> R.string.ses_degil
            Reason.Unsupported -> R.string.desteklenmiyor
            Reason.Unreadable -> R.string.okunamadi
            Reason.NoSpace -> R.string.yer_yok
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
        DownloadState.Queued -> stringResource(R.string.bekliyor)
        DownloadState.Running -> stringResource(R.string.iniyor, item.progress)
        DownloadState.Done -> stringResource(R.string.hazir)
        DownloadState.Failed -> stringResource(
            when (DownloadError.entries.find { it.name == item.error }) {
                DownloadError.BadLink -> R.string.hata_link
                DownloadError.Gone -> R.string.hata_kaldirilmis
                DownloadError.Outdated -> R.string.hata_eski
                DownloadError.NoSpace -> R.string.yer_yok
                DownloadError.NotAudio -> R.string.ses_degil
                DownloadError.Connection, null -> R.string.hata_baglanti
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
            if (failed) TextKey(stringResource(R.string.tekrar_dene), onRetry)
            if (item.status != DownloadState.Running) IconKey(KipIcons.Close, stringResource(R.string.listeden_kaldir, name), onRemove, tint = Kip.Dim, iconSize = 20.dp)
        }
        if (item.status == DownloadState.Running) Bar(item.progress / 100f)
    }
}
