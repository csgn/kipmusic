package dev.kipmusic.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.sign

/** What follows the finger to the side. What shows it is [moved], the area that is touched is [swiped]. */
@Stable
class Swipe internal constructor() {
    internal val at = Animatable(0f)
    internal var width = 0f
    internal var shown by mutableStateOf<Any?>(null)
    internal var going: Job? = null

    /** The change that a finished swipe still has to make. */
    internal var due: (() -> Unit)? = null

    internal fun settle() = due.also { due = null }?.invoke()
}

/** [shown] is what a swipe changes, `null` if there is nothing to swipe. */
@Composable
fun rememberSwipe(shown: Any?): Swipe = remember { Swipe() }.also { it.shown = shown }

fun Modifier.moved(swipe: Swipe): Modifier = graphicsLayer { translationX = swipe.at.value }

/** Far or fast enough to the left [onNext] is called, to the right [onPrevious]. Where one is missing it hardly moves. */
@Composable
fun Modifier.swiped(swipe: Swipe, onNext: (() -> Unit)?, onPrevious: (() -> Unit)?): Modifier {
    val scope = rememberCoroutineScope()
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    val animated = LocalAnimated.current
    val (fast, far) = with(LocalDensity.current) { 600.dp.toPx() to 72.dp.toPx() }
    fun run(work: suspend () -> Unit) = scope.launch(start = CoroutineStart.UNDISPATCHED) { work() }
    fun act(side: Float) = if (side < 0) next else previous
    suspend fun to(x: Float) { if (animated) swipe.at.animateTo(x, tween(SWIPE_MS)) else swipe.at.snapTo(x) }
    val state = rememberDraggableState { by ->
        run {
            val x = swipe.at.value + by
            swipe.at.snapTo(if (act(x) == null) swipe.at.value + by / 5 else x.coerceIn(-swipe.width, swipe.width))
        }
    }
    return onSizeChanged { swipe.width = it.width.toFloat() }.draggable(
        state, Orientation.Horizontal, enabled = swipe.shown != null,
        onDragStarted = {
            swipe.going?.cancel()
            // The next swipe does not wait for the one before.
            if (swipe.due != null) {
                swipe.settle()
                swipe.at.snapTo(0f)
            }
        },
        onDragStopped = { speed ->
            val x = swipe.at.value
            val side = sign(x)
            val change = act(x)
            // A finger that turns back takes it back.
            val go = change != null && if (abs(speed) > fast) sign(speed) == side else abs(x) > far
            swipe.going = run {
                if (go) {
                    val before = swipe.shown
                    swipe.due = change
                    if (animated) to(side * swipe.width)
                    swipe.settle()
                    if (animated) {
                        // The new one comes in from the other side. Without another one it is the same again.
                        withTimeoutOrNull(WAIT_MS) { snapshotFlow { swipe.shown }.first { it != before } }
                        swipe.at.snapTo(-side * swipe.width)
                    }
                }
                to(0f)
            }
        },
    )
}

/** Two quick touches. */
@Composable
fun Modifier.touchedTwice(onTwice: () -> Unit): Modifier {
    val twice by rememberUpdatedState(onTwice)
    return pointerInput(Unit) { detectTapGestures(onDoubleTap = { twice() }) }
}

private const val SWIPE_MS = 160
private const val WAIT_MS = 400L
