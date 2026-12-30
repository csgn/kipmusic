package dev.kipmusic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.data.IconBack
import dev.kipmusic.data.IconLook
import dev.kipmusic.data.IconShoe

/** The colours of the app icon. */
@Composable
fun IconScreen(look: IconLook, onChoose: (IconLook) -> Unit, onBack: () -> Unit) = Page {
    Title(stringResource(R.string.app_icon), onBack)
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), Alignment.Center) { NoteIcon(look, Modifier.size(168.dp).clip(RoundedCornerShape(46.dp))) }
    Colors(stringResource(R.string.icon_shoes), IconShoe.entries, look.shoe, { it.main }, { it.name12 }) { onChoose(look.copy(shoe = it)) }
    Colors(stringResource(R.string.icon_back), IconBack.entries, look.back, { it.from }, { it.name12 }) { onChoose(look.copy(back = it)) }
    Hint(stringResource(R.string.icon_note), Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Colors(title: String, all: List<T>, chosen: T, color: (T) -> Int, name: (T) -> Int, onChoose: (T) -> Unit) = Card {
    KipText(title, 17.sp, 600)
    val names = LocalResources.current.getStringArray(R.array.colors)
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Arrangement.spacedBy(8.dp), maxItemsInEachRow = if (all.size % 6 == 0) 6 else 4) {
        all.forEach { Swatch(rgb(color(it)), "$title: ${names[name(it)]}", it == chosen) { onChoose(it) } }
    }
}
