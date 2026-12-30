package dev.kipmusic.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics

/** How far a popup is open, 0-1. A popup on its way out takes no touches and no back key. */
class Opening(val part: () -> Float, val leaving: Boolean)

val LocalOpening = staticCompositionLocalOf { Opening({ 1f }, false) }

/** Shows [content] while there is a [value]. The last one stays until it has moved out. The guide does not talk over it unless [over] is `false`. */
@Composable
fun <T : Any> Popup(value: T?, over: Boolean = true, content: @Composable (T) -> Unit) {
    val animated = LocalAnimated.current
    val part = remember { Animatable(0f) }
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    LaunchedEffect(value != null, animated) {
        val to = if (value != null) 1f else 0f
        when {
            !animated -> part.snapTo(to)
            value != null -> part.animateTo(to, spring(.86f, 420f))
            else -> part.animateTo(to, tween(190, easing = FastOutLinearInEasing))
        }
        if (value == null) last = null
    }
    val shown = value ?: last.takeIf { animated } ?: return
    val guide = LocalGuide.current
    if (over) DisposableEffect(guide) {
        guide.popups++
        onDispose { guide.popups-- }
    }
    val opening = remember(value != null, animated) { Opening({ if (animated) part.value else 1f }, value == null) }
    CompositionLocalProvider(LocalOpening provides opening) { content(shown) }
}

@Composable
fun Popup(on: Boolean, over: Boolean = true, content: @Composable () -> Unit) = Popup(Unit.takeIf { on }, over) { content() }

/** Fades in with a small move from [from] pixels below, for popups without a dimmed background. */
@Composable
fun Modifier.popped(from: Float = 60f): Modifier {
    val opening = LocalOpening.current
    return graphicsLayer {
        alpha = opening.part().coerceIn(0f, 1f)
        translationY = from * (1 - opening.part())
    }.leaving(opening.leaving)
}

/** What is on its way out is neither touched nor read aloud. */
fun Modifier.leaving(leaving: Boolean): Modifier = (if (leaving) clearAndSetSemantics {} else this).ignoring(leaving)

fun Modifier.ignoring(leaving: Boolean): Modifier = pointerInput(leaving) {
    if (leaving) awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
}
