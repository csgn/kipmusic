package dev.kipmusic.ui

import androidx.compose.foundation.background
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

val LocalScene = staticCompositionLocalOf<SceneState> { error("Sahne verilmedi") }

/** Geniş ekranda uygulamanın altında kalan boşluk, nokta olarak. Telefonda uygulama ekranı doldurur, değer `null` olur. */
private val LocalBelow = staticCompositionLocalOf<Int?> { null }

private val WIDE = 480.dp
private val PHONE_WIDTH = 430.dp
private val PHONE_HEIGHT = 932.dp

/** Dizayn 390 birim genişlikte çizildi. Her telefonda aynı oranla görünür. Tablette uzamaz, ortada dik bir telefon boyunda durur. */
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
    // Alçak ekranda en kısa telefonun oranı korunur, tuşlar üst üste binmez.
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

/** Telefonun üst çubuğu. Tablette uygulama çubuğa değmez. */
@Composable
fun topBar(): Dp = if (LocalBelow.current != null) 0.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

@Composable
fun bottomBar(): Dp = if (LocalBelow.current != null) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** Klavyenin uygulamayı alttan örttüğü yükseklik. */
@Composable
private fun keyboard(): Dp {
    val density = LocalDensity.current
    return with(density) { (WindowInsets.ime.getBottom(density) - (LocalBelow.current ?: 0)).coerceAtLeast(0).toDp() }
}

/** Yazı ve tuşları seçilen boyutta gösterir. Sahne ve el bunun dışında kalır, hep telefona göre çizilir. */
@Composable
fun Sized(content: @Composable () -> Unit) {
    val now = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(now.density * sizeScale(), now.fontScale), content = content)
}

@Composable
@ReadOnlyComposable
fun sizeScale(): Float = LocalFmt.current.settings.size.scale

/** Elde tutulan telefon. İçindeki ekran telefonun kendi çubuklarını görmez. [onHome] verilirse altta ana ekran çizgisi durur. */
@Composable
fun PhoneFrame(onHome: (() -> Unit)?, bleed: Boolean = false, content: @Composable () -> Unit) {
    val scene = LocalScene.current
    val bottom = max(16.dp, bottomBar())
    val keyboard = keyboard() - bottom - 8.dp
    Box(Modifier.fillMaxSize()) {
        HandPart(scene, "palm", Modifier.fillMaxSize().cached())
        Box(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 92.dp, bottom = bottom).fillMaxSize()
                .clip(RoundedCornerShape(46.dp)).background(Color.Black).border(2.dp, Color(0xFF5B616C), RoundedCornerShape(46.dp)),
        )
        Box(
            Modifier.padding(start = 24.dp, end = 24.dp, top = 100.dp, bottom = bottom + 8.dp).fillMaxSize()
                .clip(RoundedCornerShape(38.dp)).background(Kip.Bg).consumeWindowInsets(WindowInsets.safeDrawing),
        ) {
            val under = if (keyboard > 0.dp) keyboard else if (onHome != null && !bleed) BAR else 0.dp
            Box(Modifier.padding(bottom = under).fillMaxSize()) { Sized(content) }
            if (onHome != null && keyboard <= 0.dp) Box(
                Modifier.align(Alignment.BottomCenter).size(180.dp, BAR).key(stringResource(R.string.menu), onClick = onHome),
                Alignment.Center,
            ) { Box(Modifier.padding(top = 14.dp).size(128.dp, 5.dp).clip(CircleShape).background(Color.White)) }
        }
        HandPart(scene, "fingers", Modifier.fillMaxSize().cached())
    }
}

/** Çizim değişmedikçe hazır resmi kullanılır. Üstünde ekran açılırken yüzlerce parça yeniden boyanmaz. */
fun Modifier.cached(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }

/** Telefon öne eğilerek aşağı iner. [turn] geçişin bütünüdür, telefon ilk yarısında gözden çıkar. */
fun Modifier.dropped(turn: () -> Float): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
    val down = smooth(turn() / .42).toFloat()
    transformOrigin = TransformOrigin(.5f, 1f)
    translationY = down * 960.dp.toPx()
    // The top edge tips away from the eye, so the phone shrinks out of view.
    rotationX = down * 38f
    // Taslaktaki 900 birimlik bakış uzaklığı. Buradaki değer inç başına 72 birimdir.
    cameraDistance = 900.dp.toPx() / 72f
}
