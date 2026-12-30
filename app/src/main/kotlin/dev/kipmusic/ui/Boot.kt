package dev.kipmusic.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.data.IconLook
import kotlinx.coroutines.flow.first

/** Shown at least this long, so it does not flash by. */
private const val BOOT_MS = 1_200

/** Two steps of the running note. */
private const val STEPS_MS = 480

/** The start screen is gone. Announcements wait for it. */
val LocalBooted = staticCompositionLocalOf { true }

/** The start screen, like a phone turning on. Covers the app until it is [ready], then fades away. Comes back only when the app starts again. */
@Composable
fun Boot(ready: Boolean, animated: Boolean, look: IconLook = IconLook(), onOver: () -> Unit = {}) {
    var over by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(over) { if (over) onOver() }
    if (over) return
    val done by rememberUpdatedState(ready)
    val bar = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val effort = remember { Animatable(0f) }
    val step = remember { Animatable(0f) }
    // The phone's own start screen shows the icon at rest, so the run starts from there.
    LaunchedEffect(animated) { if (animated) effort.animateTo(1f, tween(260)) }
    LaunchedEffect(animated) { if (animated) step.animateTo(1f, infiniteRepeatable(tween(STEPS_MS, easing = LinearEasing))) }
    LaunchedEffect(animated) {
        if (animated) bar.animateTo(.85f, tween(BOOT_MS, easing = LinearOutSlowInEasing))
        snapshotFlow { done }.first { it }
        if (animated) {
            bar.animateTo(1f, tween(150))
            fade.animateTo(0f, tween(300))
        }
        over = true
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(Color.Black)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
        Alignment.Center,
    ) {
        // The logo stands where the phone's own start screen shows the app icon.
        RunningNote({ step.value }, { effort.value }, Modifier.size(LOGO), look)
        Column(Modifier.graphicsLayer { translationY = size.height / 2 + (LOGO * (ROAD_AT - .5f)).toPx() }, Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally) {
            Road({ step.value }, { bar.value })
            KipText("kipmusic", 30.sp, 700)
        }
    }
}

private val LOGO = 200.dp

/** The loading bar is the road under the runner. It fills the way he runs, to the left, and its lines pass by with his steps. */
@Composable
private fun Road(step: () -> Float, done: () -> Float) = Canvas(
    Modifier.size(216.dp, 12.dp).clip(CircleShape).semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
) {
    fun lines(color: Color) {
        val gap = LINE_GAP.dp.toPx()
        var x = (step() * LINES % 1 - 1) * gap
        while (x < size.width) {
            drawLine(color, Offset(x, center.y), Offset(x + gap * .5f, center.y), 2.dp.toPx(), StrokeCap.Round)
            x += gap
        }
    }
    drawRect(Color(0xFF2A2D35))
    lines(Color(0xFF8A8F9C))
    clipRect(left = size.width * (1 - done())) {
        drawRect(Color.White)
        lines(Color.Black)
    }
}

/** So many lines pass by in two steps, as fast as a foot on the road. */
private const val LINES = 8
private const val LINE_GAP = 21
