package dev.kipmusic.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import kotlinx.coroutines.flow.first

/** Shown at least this long, so it does not flash by. */
private const val BOOT_MS = 900

/** The start screen is gone. Announcements wait for it. */
val LocalBooted = staticCompositionLocalOf { true }

/** The start screen, like a phone turning on. Covers the app until it is [ready], then fades away. Comes back only when the app starts again. */
@Composable
fun Boot(ready: Boolean, animated: Boolean, onOver: () -> Unit = {}) {
    var over by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(over) { if (over) onOver() }
    if (over) return
    val done by rememberUpdatedState(ready)
    val bar = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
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
        Image(painterResource(R.drawable.ic_launcher_on), null, Modifier.size(200.dp))
        Column(Modifier.offset(y = 110.dp), Arrangement.spacedBy(22.dp), Alignment.CenterHorizontally) {
            KipText("kipmusic", 30.sp, 700)
            Box(
                Modifier.size(132.dp, 5.dp).clip(CircleShape).background(Color(0xFF2A2D35)).semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
                    .drawBehind { drawRoundRect(Color.White, size = size.copy(width = size.width * bar.value), cornerRadius = CornerRadius(size.height / 2)) },
            )
        }
    }
}
