package dev.kipmusic.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** The page follows a finger that pulls it down from its top and leaves with [onDown] if it is pulled far or fast enough. Its content has to scroll. */
@Composable
fun Modifier.pulledDown(onDown: () -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val down by rememberUpdatedState(onDown)
    val animated = LocalAnimated.current
    val fast = with(LocalDensity.current) { FAST.toPx() }
    val at = LocalPulled.current ?: remember { Animatable(0f) }
    val pull = remember(fast, animated, at) { Pull(at, fast, animated, { work -> scope.launch(start = CoroutineStart.UNDISPATCHED) { work() } }) { down() } }
    return clipToBounds().onSizeChanged { pull.height = it.height.toFloat() }.nestedScroll(pull).graphicsLayer { translationY = pull.at.value }
}

/** A bar at the lower edge gives way a little to a finger that pulls it up. Far or fast enough it calls [onUp]. */
@Composable
fun Modifier.pulledUp(onUp: () -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val up by rememberUpdatedState(onUp)
    val animated = LocalAnimated.current
    val pulled = remember { mutableFloatStateOf(0f) }
    val (fast, far) = with(LocalDensity.current) { FAST.toPx() to UP.toPx() }
    val state = rememberDraggableState { pulled.floatValue = (pulled.floatValue - it).coerceAtLeast(0f) }
    return draggable(state, Orientation.Vertical, onDragStopped = { speed ->
        val open = speed < -fast || speed < fast && pulled.floatValue > far
        if (open) up()
        scope.launch { if (animated) animate(pulled.floatValue, 0f, animationSpec = tween(PULL_MS)) { v, _ -> pulled.floatValue = v } else pulled.floatValue = 0f }
    }).graphicsLayer { translationY = -(pulled.floatValue * .4f).coerceAtMost(far * .5f) }
}

private class Pull(val at: Animatable<Float, AnimationVector1D>, private val fast: Float, private val animated: Boolean, private val run: (suspend () -> Unit) -> Unit, private val onDown: () -> Unit) : NestedScrollConnection {
    var height = 0f

    /** The page is on its way out. */
    private var left = false

    private fun move(by: Float): Offset {
        val to = (at.value + by).coerceIn(0f, height)
        val moved = to - at.value
        if (moved != 0f) run { at.snapTo(to) }
        return Offset(0f, moved)
    }

    /** On the way back up the page returns to its place before its content moves. */
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = when {
        left -> available
        source == NestedScrollSource.UserInput && at.value > 0 && available.y < 0 -> move(available.y)
        else -> Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (!left && source == NestedScrollSource.UserInput && available.y > 0) move(available.y) else Offset.Zero

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (left || at.value <= 0) return Velocity.Zero
        val leave = available.y > fast || (available.y > -fast && at.value > height * FAR)
        left = leave
        val to = if (leave) height else 0f
        if (animated) at.animateTo(to, tween(PULL_MS)) else at.snapTo(to)
        if (leave) onDown()
        return available
    }
}

private val FAST = 700.dp
private const val FAR = .25f
private val UP = 48.dp
private const val PULL_MS = 180
