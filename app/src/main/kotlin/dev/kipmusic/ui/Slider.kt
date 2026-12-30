package dev.kipmusic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/** Slider from 0 to 1. Dragging calls [onDrag] all the time, releasing calls [onDone] once. On cancel [onDrag] gets `null`. */
@Composable
fun Slider(value: Float, label: String, state: String, onDrag: (Float?) -> Unit, onDone: (Float) -> Unit) {
    val drag by rememberUpdatedState(onDrag)
    val done by rememberUpdatedState(onDone)
    val back = Kip.Card3
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(32.dp)
            .semantics {
                contentDescription = label
                stateDescription = state
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { done(it.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) { detectTapGestures { done((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                var at = 0f
                detectHorizontalDragGestures(
                    onDragEnd = { done(at) },
                    onDragCancel = { drag(null) },
                ) { change, _ ->
                    change.consume()
                    at = (change.position.x / size.width).coerceIn(0f, 1f)
                    drag(at)
                }
            },
    ) {
        val height = 8.dp.toPx()
        val radius = CornerRadius(height / 2)
        val top = center.y - height / 2
        val knob = 7.5.dp.toPx()
        val x = knob + (size.width - 2 * knob) * value
        drawRoundRect(Kip.Edge, Offset(0f, top), Size(size.width, height), radius)
        val line = 1.dp.toPx()
        drawRoundRect(back, Offset(line, top + line), Size(size.width - 2 * line, height - 2 * line), radius)
        drawRoundRect(Kip.Accent, Offset(0f, top), Size(x, height), radius)
        drawCircle(Kip.Accent, knob, Offset(x, center.y))
    }
}
