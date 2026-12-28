package dev.kipmusic.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.HeadsetAction
import dev.kipmusic.core.HeadsetMap

@Composable
fun HeadsetScreen(map: HeadsetMap, onChange: (HeadsetMap) -> Unit, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Kip.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 14.dp),
        Arrangement.spacedBy(18.dp),
    ) {
        ScreenTitle(stringResource(R.string.headset_keys), stringResource(R.string.headset_intro), onBack)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Section(R.string.single_press, R.string.cannot_change, Modifier.weight(1f))
            KipText(
                stringResource(nameOf(HeadsetAction.PlayPause)), 17.sp, 700, maxLines = 3,
                modifier = Modifier.weight(1.4f), align = TextAlign.End,
            )
        }
        Options(R.string.double_press, R.string.double_press_sub, HeadsetMap.DoubleOptions, map.double) { onChange(map.copy(double = it)) }
        Options(R.string.triple_press, R.string.triple_press_sub, HeadsetMap.TripleOptions, map.triple) { onChange(map.copy(triple = it)) }
        KipText(stringResource(R.string.triple_press_note), 15.sp, maxLines = 4)
        Box(
            Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { onChange(HeadsetMap()) },
            Alignment.CenterStart,
        ) { KipText(stringResource(R.string.back_to_default), 17.sp, 700, Kip.Accent) }
    }
}

@Composable
private fun Section(@StringRes title: Int, @StringRes note: Int, modifier: Modifier = Modifier) = Column(modifier) {
    KipText(stringResource(title), 19.sp, 700, maxLines = 2, modifier = Modifier.semantics { heading() })
    KipText(stringResource(note), 15.sp, maxLines = 4)
}

@Composable
private fun Options(
    @StringRes title: Int, @StringRes note: Int, options: List<HeadsetAction>, chosen: HeadsetAction, onChoose: (HeadsetAction) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Section(title, note, Modifier.padding(bottom = 2.dp))
    options.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { action ->
                Pill(
                    stringResource(nameOf(action)), { onChoose(action) }, Modifier.weight(1f).heightIn(min = 52.dp),
                    if (action == chosen) Kip.Accent else Kip.Card2, selected = action == chosen, size = 16.sp, weight = 600,
                )
            }
        }
    }
}

@StringRes
private fun nameOf(action: HeadsetAction): Int = when (action) {
    HeadsetAction.PlayPause -> R.string.play_or_pause
    HeadsetAction.Next -> R.string.next_song
    HeadsetAction.Previous -> R.string.previous_song
    HeadsetAction.Forward15 -> R.string.forward_15
    HeadsetAction.Back15 -> R.string.back_15
    HeadsetAction.NextList -> R.string.next_list
    HeadsetAction.PreviousList -> R.string.previous_list
    HeadsetAction.Favorite -> R.string.add_favorite
}
