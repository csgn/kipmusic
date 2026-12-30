package dev.kipmusic.ui.scene

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import dev.kipmusic.core.Body
import dev.kipmusic.core.Look
import dev.kipmusic.core.Motion
import dev.kipmusic.core.Pick
import dev.kipmusic.core.figure.FigurePose
import dev.kipmusic.core.figure.Glow
import dev.kipmusic.core.figure.Hand
import dev.kipmusic.core.figure.P3
import dev.kipmusic.core.figure.Picture
import dev.kipmusic.core.figure.Shot
import dev.kipmusic.core.figure.poseOf
import dev.kipmusic.core.figure.selfiePart
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** One picture of the runner. A [quick] one is one of many. */
internal class Take(val look: Look, val body: Body, val pose: FigurePose, val hand: Hand, val shot: Shot, val glow: Glow, val quick: Boolean = false)

internal fun SceneKit.paint(take: Take): Picture = painter.draw(take.look, take.pose, take.body, take.shot, take.hand, take.glow, quick = take.quick)

internal fun Picture.bitmap(): Bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)

/** The runner as he or she is now. With a [turn] they pose for the front camera. */
internal fun SceneState.take(turn: Float?, shot: Shot): Take {
    watch()
    val selfie = turn?.let(::selfiePart) ?: 0f
    return Take(look, body, poseOf(motion, selfie), if (selfie > .5f) Hand.Greeting else Hand.Fist, shot, glow, quick = animated)
}

/** The moving runner. [take] is asked for a picture of the given size whenever something it reads has changed. */
@Composable
internal fun Live(kit: SceneKit, modifier: Modifier, take: (IntSize) -> Take) {
    // The first runner on the screen starts the engine.
    val studio = remember(kit) { kit.studio }
    if (studio == null) return Painted(kit, modifier, take)
    val latest by rememberUpdatedState(take)
    var seen by remember { mutableStateOf(false) }
    // A layer that is quite invisible would never be drawn, and the first picture is the one that makes it visible.
    val clear by animateFloatAsState(if (seen) 1f else .01f, tween(140), label = "runner")
    AndroidEmbeddedExternalSurface(modifier.graphicsLayer { alpha = clear }, isOpaque = false) {
        onSurface { surface, width, height ->
            var size by mutableStateOf(IntSize(width, height))
            val film = studio.film(surface)
            surface.onChanged { w, h -> size = IntSize(w, h) }
            surface.onDestroyed {
                film.close()
                seen = false
            }
            snapshotFlow { latest(size) }.collect {
                while (!film.draw(it)) delay(4)
                seen = true
            }
        }
    }
}

/** Pixels painted at most, for a picture that moves and for one that stands still. */
private const val QUICK = 160_000f
private const val FINE = 500_000f

/** The runner painted without the engine. */
@Composable
internal fun Painted(kit: SceneKit, modifier: Modifier, take: (IntSize) -> Take) {
    val latest by rememberUpdatedState(take)
    var size by remember { mutableStateOf(IntSize.Zero) }
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(kit) {
        snapshotFlow { if (size.width < 2 || size.height < 2) null else latest(size).let { if (it.quick) latest(size.within(QUICK)) else latest(size.within(FINE)) } }
            .collect { if (it != null) picture = withContext(kit.hand) { kit.paint(it).bitmap().asImageBitmap() } }
    }
    Shown(picture, modifier.onSizeChanged { size = it })
}

@Composable
private fun Shown(picture: ImageBitmap?, modifier: Modifier) = Canvas(modifier) {
    if (picture != null) drawImage(picture, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
}

private fun IntSize.within(most: Float): IntSize {
    val part = sqrt(most / (width * height)).coerceAtMost(1f)
    return IntSize((width * part).roundToInt().coerceAtLeast(1), (height * part).roundToInt().coerceAtLeast(1))
}

/** A picture that is painted once and kept while it is needed somewhere. */
@Composable
internal fun Still(kit: SceneKit, key: Any, modifier: Modifier, paint: (IntSize) -> Picture) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    // What was painted for another key stays until the new picture is ready.
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(kit, key, size) {
        if (size.width < 2 || size.height < 2) return@LaunchedEffect
        val small = size.within(FINE)
        val name = key to small
        picture = kit.stills[name] ?: withContext(kit.hand) { paint(small).bitmap().asImageBitmap() }.also { kit.stills.put(name, it) }
    }
    Shown(picture, modifier.onSizeChanged { size = it })
}

/** Kept pictures, 24 MB at most: all choices of the wardrobe and a few large ones. */
internal fun stills() = object : LruCache<Any, ImageBitmap>(24 shl 10) {
    override fun sizeOf(key: Any, value: ImageBitmap) = value.width * value.height / 256 + 1
}

/** Who stands for a picture. */
internal fun posed(look: Look, body: Body, shot: Shot) = Take(look, body, poseOf(Motion().apply { snap(0.0) }, 1f), Hand.Greeting, shot, Glow())

/** The place on the body where something is worn, and from where it is seen. */
private enum class Spot(val at: P3, val span: Float, val yaw: Float, val pitch: Float = .1f) {
    Head(P3(0f, 2.36f, 0f), 1.55f, -1.0f),
    Hat(P3(0f, 2.46f, 0f), 1.5f, -.6f),
    Face(P3(0f, 2.14f, 0f), 1.05f, .25f),
    Ear(P3(0f, 2.34f, 0f), 1.5f, -.75f),
    Wire(P3(0f, 2.02f, 0f), 1.6f, -.45f),
    Chest(P3(0f, 1.36f, 0f), 1.0f, -.35f),
    Back(P3(0f, 1.35f, 0f), 1.35f, -2.2f),
    Belt(P3(0f, 1.16f, 0f), 1.15f, -.5f),
    Arm(P3(-.30f, 1.36f, 0f), .8f, -.9f),
    Legs(P3(0f, .62f, 0f), 1.25f, -.45f),
    Feet(P3(0f, .20f, .05f), .85f, -.8f, .25f),
    Hand(P3(-.42f, .98f, .05f), .5f, -.8f),
    Neck(P3(0f, 1.62f, 0f), .8f, 0f),
}

private fun spot(pick: Pick, value: Int): Spot = when (pick) {
    Pick.Sex, Pick.Beard, Pick.Glass -> Spot.Face
    Pick.Hair -> Spot.Head
    Pick.Head -> Spot.Hat
    Pick.Phone -> Spot.Ear
    Pick.Wire -> Spot.Wire
    Pick.Top, Pick.Pattern -> Spot.Chest
    Pick.Bottom -> Spot.Legs
    Pick.Shoe, Pick.Sock -> Spot.Feet
    Pick.Glove -> Spot.Hand
    Pick.Bag -> when (value) { 1 -> Spot.Belt; 2 -> Spot.Chest; 4 -> Spot.Arm; else -> Spot.Back }
    Pick.Jewel -> when (value) { 4 -> Spot.Neck; 8 -> Spot.Face; else -> Spot.Hand }
}

/** The runner of [look] who wears [value], as large as needed to see it. */
internal fun worn(kit: SceneKit, look: Look, pick: Pick, value: Int, size: Int): Picture {
    var one = look.with(pick, value)
    // What is worn above it would hide it.
    if (pick == Pick.Hair || pick == Pick.Beard) one = one.with(Pick.Head, 0).with(Pick.Phone, 2)
    if (pick == Pick.Jewel && value > 2 && one[Pick.Head] == 4) one = one.with(Pick.Head, 0)
    if (pick == Pick.Phone || pick == Pick.Wire) one = one.with(Pick.Head, 0)
    if (pick == Pick.Jewel && value == 8 || pick == Pick.Glass) one = one.with(Pick.Phone, 2)
    val spot = spot(pick, value)
    val shot = Shot.close(size, spot.at, spot.span, spot.yaw, spot.pitch)
    return kit.painter.draw(one, poseOf(Motion().apply { snap(0.0) }, 0f), Body(), shot, Hand.Fist, ground = false)
}

/** [value] of [pick] on the runner's own body. */
@Composable
fun Worn(state: SceneState, pick: Pick, value: Int, modifier: Modifier) {
    val kit = state.kit ?: return
    val look = state.look
    Still(kit, Triple(look.with(pick, value), pick, value), modifier) { worn(kit, look, pick, value, it.width) }
}
