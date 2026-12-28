package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.device.ImportItem
import dev.kipmusic.device.Reason

@Composable
fun AddScreen(items: List<ImportItem>, onPick: () -> Unit, onBack: () -> Unit) {
    // Android arka plandaki uygulamayı durdurabilir, ekleme yarım kalırdı.
    val working = items.any { it is ImportItem.Working }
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
            Pill(
                stringResource(R.string.dosya_sec), onPick,
                Modifier.padding(top = 6.dp).fillMaxWidth().heightIn(min = 56.dp), Kip.Card2, KipIcons.File,
            )
        }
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
