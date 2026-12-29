package dev.kipmusic.ui

import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.textOn

/** A text with a number: one run, two runs. */
@Composable
@ReadOnlyComposable
fun counted(id: Int, count: Int, vararg more: Any): String = pluralStringResource(id, count, count, *more)

@Composable
fun KipText(
    text: String,
    size: TextUnit,
    weight: Int = 400,
    color: Color = Color.White,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
    fit: Boolean = false,
) {
    // The text shrinks so a long word is not split in the middle.
    val density = LocalDensity.current.density
    var scale by remember(if (maxLines == 1) text.length else text, size, density) { mutableFloatStateOf(1f) }
    // A shrunken line keeps its first height, so what is below does not move.
    var line by remember { mutableStateOf(TextUnit.Unspecified) }
    val sp = LocalDensity.current
    val shrunk = !fit && scale < 1f
    BasicText(
        text,
        modifier,
        TextStyle(
            color = color,
            fontSize = size * scale,
            fontWeight = FontWeight(weight),
            fontFamily = Geist,
            // Large titles are set tight in the design.
            letterSpacing = if (size.value >= 30f) (-0.04).em else TextUnit.Unspecified,
            lineHeightStyle = if (shrunk) LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None) else null,
            lineHeight = if (shrunk) line else if (size.value >= 30f && maxLines > 1) 1.1.em else TextUnit.Unspecified,
            textAlign = align,
        ),
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
        onTextLayout = {
            if (fit && scale > .6f && it.breaksWord()) scale -= .05f
            // A single line that is slightly too long shrinks instead of being cut.
            else if (!fit && maxLines == 1 && it.isLineEllipsized(0)) {
                if (scale == 1f) line = with(sp) { it.multiParagraph.height.toSp() }
                // One that is far too long is cut anyway, it stays large.
                val next = scale * (it.size.width / it.multiParagraph.intrinsics.maxIntrinsicWidth * .98f).coerceAtMost(.98f)
                if (next > .6f) scale = next
            }
        },
    )
}

/** The title of the song that plays. One that is too long passes by, so all of it can be read. Without animations it is cut. */
@Composable
fun SongTitle(text: String, size: TextUnit, color: Color = Color.White, modifier: Modifier = Modifier) {
    if (!LocalAnimated.current) return KipText(text, size, 700, color, modifier = modifier)
    var full by remember { mutableIntStateOf(0) }
    KipText(
        text, size, 700, color,
        modifier = modifier.graphicsLayer { compositingStrategy = if (full > this.size.width) CompositingStrategy.Offscreen else CompositingStrategy.Auto }.drawWithContent {
            drawContent()
            // It fades out where it leaves the line.
            if (full > this.size.width) {
                val edge = 18.dp.toPx()
                drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), this.size.width - edge, this.size.width), Offset(this.size.width - edge, 0f), blendMode = BlendMode.DstIn)
            }
        }.basicMarquee(Int.MAX_VALUE, repeatDelayMillis = 2_000, spacing = MarqueeSpacing(48.dp), velocity = 40.dp).onSizeChanged { full = it.width },
    )
}

/** Shape of the text keys. The run screen follows the corners of the chosen theme. */
val LocalPillShape = staticCompositionLocalOf<Shape> { CircleShape }

/** Key with round ends. The text is black or white, depending on the background. */
@Composable
fun Pill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color,
    icon: ImageVector? = null,
    selected: Boolean? = null,
    size: TextUnit = 17.sp,
    weight: Int = 700,
) {
    val ink = readableOn(background)
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(LocalPillShape.current)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (selected != null) this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Glyph(icon, 21.dp, ink)
        KipText(text, size, weight, ink, maxLines = 2, align = TextAlign.Center, fit = true)
    }
}

/** The line ends in the middle of a word or the text does not fit. */
private fun TextLayoutResult.breaksWord(): Boolean = hasVisualOverflow || (0 until lineCount - 1).any { line ->
    val end = getLineEnd(line)
    layoutInput.text.getOrNull(end - 1)?.isLetterOrDigit() == true && layoutInput.text.getOrNull(end)?.isLetterOrDigit() == true
}

/** Cover with text below. The lower corners are less round so they do not cut the text. */
val CardShape = RoundedCornerShape(24.dp, 24.dp, 4.dp, 4.dp)

/** Key made of an icon only. The touch area is at least 44 dp. */
@Composable
fun IconKey(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    iconSize: Dp = 26.dp,
    background: Color = Color.Transparent,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) { Glyph(icon, iconSize, if (enabled) tint else Kip.Edge) }
}

@Composable
fun Glyph(icon: ImageVector, size: Dp, tint: Color = Color.White, modifier: Modifier = Modifier) {
    Image(icon, null, modifier.size(size), colorFilter = ColorFilter.tint(tint))
}

@Composable
fun ScreenTitle(title: String, subtitle: String, onBack: (() -> Unit)?) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconKey(KipIcons.Back, stringResource(R.string.back), onBack, Modifier.offset(x = (-10).dp), iconSize = 28.dp)
            }
            KipText(title, 34.sp, 700, modifier = Modifier.semantics { heading() })
        }
        KipText(subtitle, 15.sp, maxLines = 2)
    }
}

fun readableOn(background: Color): Color = Color(0xFF000000.toInt() or textOn(background.toArgb() and 0xFFFFFF))
