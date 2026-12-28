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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import dev.kipmusic.R
import dev.kipmusic.ui.scene.HandPart
import dev.kipmusic.ui.scene.SceneState

val LocalScene = staticCompositionLocalOf<SceneState> { error("Sahne verilmedi") }

/** Dizayn 390 birim genişlikte çizildi. Her telefonda aynı oranla görünür. */
@Composable
fun DesignSize(content: @Composable () -> Unit) {
    val real = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    // Yan tutulan telefonda ve tablette dar kenar esas alınır.
    val narrow = minOf(window.width, window.height)
    val scaled = Density(narrow / 390f, real.fontScale.coerceAtMost(1.15f))
    CompositionLocalProvider(LocalDensity provides if (narrow > 0) scaled else real, content = content)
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
    val bottom = max(16.dp, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
    val keyboard = WindowInsets.ime.asPaddingValues().calculateBottomPadding() - bottom - 8.dp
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
