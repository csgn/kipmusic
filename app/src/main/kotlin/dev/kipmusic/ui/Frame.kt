package dev.kipmusic.ui

import dev.kipmusic.ui.scene.weatherGround
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import dev.kipmusic.R
import dev.kipmusic.core.smooth
import dev.kipmusic.ui.scene.HandPart
import dev.kipmusic.ui.scene.SceneState

val LocalScene = staticCompositionLocalOf<SceneState> { error("No scene provided") }

/** Room left below the app on a wide screen, in pixels. On a phone the app fills the screen and this is `null`. */
private val LocalBelow = staticCompositionLocalOf<Int?> { null }

private val WIDE = 480.dp
private val PHONE_WIDTH = 430.dp
private val PHONE_HEIGHT = 932.dp

/** The design is drawn 390 units wide. It keeps the same proportions on every phone. On a tablet it does not stretch, it stands in the middle as an upright phone. */
@Composable
fun DesignSize(content: @Composable () -> Unit) {
    val real = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    if (with(real) { window.width.toDp() } <= WIDE) return Scaled(minOf(window.width, window.height), content)
    val bars = WindowInsets.systemBars
    val top = bars.getTop(real)
    val bottom = bars.getBottom(real)
    val room = window.height - top - bottom
    val height = with(real) { minOf(room, PHONE_HEIGHT.roundToPx()) }
    // On a low screen the proportions of the shortest phone are kept, so keys do not overlap.
    val width = with(real) { minOf(PHONE_WIDTH.roundToPx(), height * 9 / 16) }
    Box(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(bars), Alignment.Center) {
        Box(with(real) { Modifier.size(width.toDp(), height.toDp()) }.clipToBounds().consumeWindowInsets(WindowInsets.safeDrawing)) {
            CompositionLocalProvider(LocalBelow provides bottom + (room - height) / 2) { Scaled(width, content) }
        }
    }
}

@Composable
private fun Scaled(width: Int, content: @Composable () -> Unit) {
    val real = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides if (width > 0) Density(width / 390f, real.fontScale.coerceAtMost(1.15f)) else real, content = content)
}

/** The phone's status bar. On a tablet the app does not touch it. */
@Composable
fun topBar(): Dp = if (LocalBelow.current != null) 0.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

@Composable
fun bottomBar(): Dp = if (LocalBelow.current != null) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** The phone's own keys turn dark while the ground under them is [bright]. */
@Composable
fun LightKeys(bright: Boolean) {
    val window = LocalActivity.current?.window
    DisposableEffect(window, bright) {
        val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        bars?.isAppearanceLightNavigationBars = bright
        onDispose { bars?.isAppearanceLightNavigationBars = false }
    }
}

/** How much of the app the keyboard covers from below. */
@Composable
internal fun keyboard(): Dp {
    val density = LocalDensity.current
    return with(density) { (WindowInsets.ime.getBottom(density) - (LocalBelow.current ?: 0)).coerceAtLeast(0).toDp() }
}

/** Shows text and keys in the chosen size. The scene and the hand stay out of it, they always follow the phone. */
@Composable
fun Sized(content: @Composable () -> Unit) {
    val now = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(now.density * sizeScale(), now.fontScale), content = content)
}

@Composable
@ReadOnlyComposable
fun sizeScale(): Float = LocalFmt.current.settings.size.scale

/** Pixels of the phone's screen below the opened screen. */
private val LocalGroundBelow = staticCompositionLocalOf { 0f }

/** The menus of the classic style are at the bottom. There is no home line over the screen, and the weather lies behind all of it. */
val LocalMenus = staticCompositionLocalOf { false }

/** Background of an opened screen. It goes on in the strip of the home line below without a step. */
@Composable
fun Modifier.ground(): Modifier = if (LocalMenus.current) this else weatherGround(LocalScene.current, below = LocalGroundBelow.current)

/** Room left on each side of the phone in the hand, so it looks as slim as a real one. The hand moves in with it. */
private val SIDE = 34.dp
private const val HAND = 18f

/** The screens are drawn 342 units wide and shrink to the glass between the edges. */
private val FIT = (390f - 2 * (SIDE.value + 8f)) / 342f

/**
 * The app on the phone held in the hand, or on the whole screen when the first person view is off. With [onHome] the home line is at the bottom.
 * The classic style has its menus there, with the open [tab], and [onBack] for screens that have no such key. Its first page is at the [front], and [above] stands right over the menus.
 */
@Composable
fun PhoneFrame(
    onHome: (() -> Unit)?, bleed: Boolean = false, tab: Tab? = null, onTab: (Tab) -> Unit = {}, onBack: (() -> Unit)? = null, front: Boolean = false, above: (@Composable () -> Unit)? = null, content: @Composable () -> Unit,
) {
    val scene = LocalScene.current
    val settings = LocalFmt.current.settings
    if (settings.classic) return ClassicFrame(tab, onTab, onBack, front, above, content)
    if (!settings.held) {
        Glass(onHome, bleed, bottomBar(), 1f, Modifier.fillMaxSize().weatherGround(scene).padding(top = topBar(), bottom = bottomBar()), content)
        return
    }
    val bottom = max(16.dp, bottomBar())
    Box(Modifier.fillMaxSize()) {
        HandPart(scene, "palm", -HAND, Modifier.fillMaxSize().cached())
        Box(
            Modifier.padding(start = SIDE, end = SIDE, top = 92.dp, bottom = bottom).fillMaxSize()
                .clip(RoundedCornerShape(46.dp)).background(Color.Black).border(2.dp, Color(0xFF5B616C), RoundedCornerShape(46.dp)),
        )
        Glass(
            onHome, bleed, bottom + 8.dp, FIT,
            Modifier.padding(start = SIDE + 8.dp, end = SIDE + 8.dp, top = 100.dp, bottom = bottom + 8.dp).fillMaxSize()
                .clip(RoundedCornerShape(38.dp)).weatherGround(scene),
            content,
        )
        HandPart(scene, "fingers", HAND, Modifier.fillMaxSize().cached())
        HandPart(scene, "thumb", -HAND, Modifier.fillMaxSize().cached())
    }
}

/** The screen of the phone with the home line. It does not see the phone's own bars. [below] is the room under it, [fit] the size of its content. */
@Composable
private fun Glass(onHome: (() -> Unit)?, bleed: Boolean, below: Dp, fit: Float, modifier: Modifier, content: @Composable () -> Unit) {
    val keyboard = keyboard() - below
    Box(modifier.consumeWindowInsets(WindowInsets.safeDrawing)) {
        val real = LocalDensity.current
        val under = if (keyboard > 0.dp) keyboard else if (onHome != null && !bleed) BAR else 0.dp
        val ground = with(real) { under.toPx() }
        Box(Modifier.padding(bottom = under).fillMaxSize()) {
            CompositionLocalProvider(LocalGroundBelow provides ground, LocalDensity provides Density(real.density * fit, real.fontScale)) { Sized(content) }
        }
        if (onHome != null && keyboard <= 0.dp) Box(
            Modifier.align(Alignment.BottomCenter).size(180.dp, BAR).key(stringResource(R.string.home_screen), onClick = onHome),
            Alignment.Center,
        ) { Box(Modifier.padding(top = 14.dp).size(128.dp, 5.dp).clip(CircleShape).background(Color.White)) }
    }
}

/** While the drawing is unchanged its ready picture is used. Hundreds of parts are not repainted when a screen opens over it. */
fun Modifier.cached(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }

/** The phone tips away and drops. [turn] is the whole transition, the phone is out of sight in its first half. */
fun Modifier.dropped(turn: () -> Float): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
    val down = smooth(turn() / .42).toFloat()
    transformOrigin = TransformOrigin(.5f, 1f)
    translationY = down * 960.dp.toPx()
    // The top edge tips away from the eye, so the phone shrinks out of view.
    rotationX = down * 38f
    // The design looks from 900 units away. The value here is in units of 72 per inch.
    cameraDistance = 900.dp.toPx() / 72f
}
