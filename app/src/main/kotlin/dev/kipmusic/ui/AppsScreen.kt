package dev.kipmusic.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R

/** The other apps of the phone while kipmusic is its home screen. [apps] is `null` until they are read. */
@Composable
fun AppsScreen(apps: List<PhoneApp>?, icon: suspend (PhoneApp) -> ImageBitmap?, onBack: () -> Unit, onOpen: (PhoneApp) -> Unit) {
    val locale = LocalFmt.current.locale
    var wanted by rememberSaveable { mutableStateOf("") }
    val shown = apps.orEmpty().filter { wanted.isBlank() || wanted.trim().lowercase(locale) in it.name.lowercase(locale) }
    Column(Modifier.fillMaxSize().ground().padding(start = 12.dp, end = 12.dp, top = 14.dp), Arrangement.spacedBy(12.dp)) {
        Title(stringResource(R.string.all_apps), onBack, 30.sp)
        Field(wanted, { wanted = it }, stringResource(R.string.find_app), Modifier.fillMaxWidth(), stringResource(R.string.find_app), onDone = { shown.singleOrNull()?.let(onOpen) })
        if (apps != null && shown.isEmpty()) Hint(stringResource(R.string.no_app))
        LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f), contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(shown, { it.at.flattenToString() }) { app ->
                val picture by produceState<ImageBitmap?>(null, app) { value = icon(app) }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button) { onOpen(app) }.semantics(true) {}.padding(vertical = 4.dp),
                    Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Kip.Card2)) { picture?.let { Image(it, null, Modifier.fillMaxSize()) } }
                    KipText(app.name, 13.sp, 600, maxLines = 2, align = TextAlign.Center, modifier = Modifier.padding(horizontal = 3.dp), fit = true)
                }
            }
        }
    }
}

/** Stands in place of a private page while the phone is locked. */
@Composable
fun LockedScreen(onBack: () -> Unit, onUnlock: () -> Unit) = Column(
    Modifier.fillMaxSize().ground().padding(horizontal = 16.dp, vertical = 14.dp), Arrangement.spacedBy(12.dp),
) {
    Title(stringResource(R.string.phone_locked), onBack)
    Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Glyph(KipIcons.Lock, 64.dp, Kip.Dim)
        KipText(stringResource(R.string.phone_locked_text), 17.sp, 600, maxLines = 4, align = TextAlign.Center)
    }
    BigPill(stringResource(R.string.unlock_phone), onUnlock, Modifier.padding(bottom = 8.dp))
}

/** The back key on the home screen of the phone. */
@Composable
fun LeaveHomeSheet(onStay: () -> Unit, onLeave: () -> Unit) = Sheet(stringResource(R.string.leave_home), onStay) {
    KipText(stringResource(R.string.leave_home_text), 17.sp, maxLines = 6)
    BigPill(stringResource(R.string.stay_home), onStay, Modifier.padding(top = 6.dp))
    BigPill(stringResource(R.string.leave_home_key), onLeave, background = Kip.Card3)
}
