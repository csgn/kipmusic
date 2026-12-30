package dev.kipmusic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.Band
import dev.kipmusic.core.MAX_GAIN
import dev.kipmusic.data.Preset
import dev.kipmusic.data.Sound
import dev.kipmusic.data.Tag
import kotlin.math.abs
import kotlin.math.roundToInt

/** The mixer. [heard] is the tag that decides about the song that plays, so the general mix is not heard now. */
@Composable
fun SoundScreen(sound: Sound, tags: List<Tag>, heard: Tag?, onChange: ((Sound) -> Sound) -> Unit, onBack: () -> Unit) {
    var naming by rememberSaveable { mutableStateOf(false) }
    var asked by remember { mutableStateOf<Tag?>(null) }
    Page {
        ScreenTitle(stringResource(R.string.sound), stringResource(R.string.sound_text), onBack)
        if (heard != null) KipText(stringResource(R.string.sound_heard, heard.name, sound.nameOf(sound.byTag[heard.id])), 15.sp, 600, Kip.OnGround, maxLines = 4, modifier = Modifier.padding(horizontal = 4.dp))
        Card {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                val gains = sound.gains(sound.chosen)
                Band.entries.forEach { band -> BandSlider(stringResource(band.text), gains[band.ordinal], Modifier.weight(1f)) { gain -> onChange { it.with(band, gain) } } }
            }
        }
        Column(Modifier.padding(top = 6.dp), Arrangement.spacedBy(8.dp)) {
            Chips {
                sound.choices().forEach { (key, name) -> Chip(name, key == sound.chosen) { onChange { it.copy(chosen = key) } } }
                if (sound.chosen == Sound.DRAFT) Chip(stringResource(R.string.mix_draft), true) {}
            }
            val own = sound.own.find { it.key == sound.chosen }
            if (sound.chosen == Sound.DRAFT) Pill(stringResource(R.string.save_mix), { naming = true }, Modifier.fillMaxWidth(), Kip.Accent, KipIcons.Plus)
            if (own != null) Pill(stringResource(R.string.delete_mix, own.name), { onChange { it.without(own.key) } }, Modifier.fillMaxWidth(), Kip.Card2, KipIcons.Trash)
        }
        if (tags.isEmpty()) Hint(stringResource(R.string.sound_no_tags), Modifier.padding(top = 10.dp))
        else Group(stringResource(R.string.sound_by_tag)) {
            tags.forEach { tag -> LinkRow(tag.name, sound.nameOf(sound.byTag[tag.id]), { asked = tag }) }
        }
    }
    Popup(naming) {
        var name by rememberSaveable { mutableStateOf("") }
        fun save() {
            if (name.isBlank()) return
            onChange { it.saved(name) }
            naming = false
        }
        Sheet(stringResource(R.string.save_mix), { naming = false }) {
            Field(name, { name = it.take(24) }, stringResource(R.string.name_label), Modifier.fillMaxWidth(), onDone = ::save)
            BigPill(stringResource(R.string.save), ::save, background = if (name.isBlank()) Kip.Off else Kip.Accent)
        }
    }
    Popup(asked) { tag ->
        fun choose(key: String?) {
            onChange { it.forTag(tag.id, key) }
            asked = null
        }
        Sheet(stringResource(R.string.sound_for_tag, tag.name), { asked = null }) {
            val now = sound.byTag[tag.id]
            Chips {
                Chip(stringResource(R.string.mix_general), now == null, background = Kip.Card3) { choose(null) }
                sound.choices().forEach { (key, name) -> Chip(name, key == now, background = Kip.Card3) { choose(key) } }
            }
        }
    }
}

/** Everything that can be chosen, with its name. */
@Composable
private fun Sound.choices(): List<Pair<String, String>> = Preset.entries.map { it.name to stringResource(it.text) } + own.map { it.key to it.name }

/** Without a key it is the general mix. */
@Composable
fun Sound.nameOf(key: String?): String = when (key) {
    null -> stringResource(R.string.mix_general)
    Sound.DRAFT -> stringResource(R.string.mix_draft)
    else -> own.find { it.key == key }?.name ?: stringResource((Preset.entries.find { it.name == key } ?: Preset.Normal).text)
}

private val Preset.text: Int
    get() = when (this) {
        Preset.Normal -> R.string.mix_normal
        Preset.Bass -> R.string.band_bass
        Preset.Treble -> R.string.band_treble
        Preset.Voice -> R.string.mix_voice
        Preset.Energy -> R.string.mix_energy
    }

private val Band.text: Int
    get() = when (this) {
        Band.Bass -> R.string.band_bass
        Band.Low -> R.string.band_low
        Band.Mid -> R.string.band_mid
        Band.High -> R.string.band_high
        Band.Treble -> R.string.band_treble
    }

/** An upright slider. It is filled from the middle, where the band is as recorded. */
@Composable
private fun BandSlider(label: String, gain: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    val change by rememberUpdatedState(onChange)
    val saved by rememberUpdatedState(gain)
    var drag by remember { mutableStateOf<Int?>(null) }
    val shown = drag ?: gain
    val text = if (shown > 0) "+$shown" else if (shown < 0) "−${abs(shown)}" else "0"
    Column(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        KipText(text, 16.sp, 700, modifier = Modifier.clearAndSetSemantics {})
        val back = Kip.Card3
        Canvas(
            Modifier.fillMaxWidth().height(190.dp)
                .semantics {
                    contentDescription = label
                    stateDescription = "$text dB"
                    progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), -MAX_GAIN.toFloat()..MAX_GAIN.toFloat(), MAX_GAIN * 2 - 1)
                    setProgress { change(it.roundToInt().coerceIn(-MAX_GAIN, MAX_GAIN)); true }
                }
                .pointerInput(Unit) { detectTapGestures { change(gainAt(it.y, size.height.toFloat())) } }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(onDragEnd = { drag = null }, onDragCancel = { drag = null }) { touch, _ ->
                        touch.consume()
                        val next = gainAt(touch.position.y, size.height.toFloat())
                        if (next != (drag ?: saved)) change(next)
                        drag = next
                    }
                },
        ) {
            val wide = 8.dp.toPx()
            val knob = 13.dp.toPx()
            val x = center.x - wide / 2
            val y = knob + (size.height - 2 * knob) * (MAX_GAIN - shown) / (2f * MAX_GAIN)
            drawRoundRect(Kip.Edge, Offset(x, 0f), Size(wide, size.height), CornerRadius(wide / 2))
            val line = 1.dp.toPx()
            drawRoundRect(back, Offset(x + line, line), Size(wide - 2 * line, size.height - 2 * line), CornerRadius(wide / 2))
            drawRect(Kip.Edge, Offset(center.x - knob, center.y - line), Size(2 * knob, 2 * line))
            drawRect(Kip.Accent, Offset(x, minOf(y, center.y)), Size(wide, abs(y - center.y)))
            drawCircle(if (shown == 0) Color.White else Kip.Accent, knob, Offset(center.x, y))
        }
        KipText(label, 14.sp, 600, maxLines = 1, align = TextAlign.Center, fit = true, modifier = Modifier.fillMaxWidth().clearAndSetSemantics {})
    }
}

/** The knob does not leave the slider, so its ends lie a little inside. */
private fun gainAt(y: Float, height: Float): Int = (MAX_GAIN * 2.3f * (.5f - y / height)).roundToInt().coerceIn(-MAX_GAIN, MAX_GAIN)
