package dev.kipmusic.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Nothing is animated when the user has turned it off. */
val LocalAnimated = staticCompositionLocalOf { true }

/** Room taken by the line at the bottom of the phone. Scrolling screens add it at their end. */
val BAR = 44.dp

fun Modifier.key(label: String? = null, shape: Shape = CircleShape, background: Color = Color.Transparent, onClick: () -> Unit) =
    clip(shape).background(background).clickable(role = Role.Button, onClick = onClick)
        .then(if (label == null) Modifier else Modifier.semantics(true) { contentDescription = label })

/** Main column of a screen, scrolls when it does not fit. */
@Composable
fun Page(modifier: Modifier = Modifier, gap: Dp = 8.dp, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().ground().verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 16.dp)
        .then(modifier),
    Arrangement.spacedBy(gap), content = content,
)

/** Screen title. Settings pages get a back key on its left. */
@Composable
fun Title(text: String, onBack: (() -> Unit)? = null, size: TextUnit = 34.sp, right: @Composable RowScope.() -> Unit = {}) = Row(
    Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(start = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
) {
    if (onBack != null) IconKey(KipIcons.Back, stringResource(R.string.back), onBack)
    KipText(text, size, 700, modifier = Modifier.weight(1f).semantics { heading() })
    right()
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, right: @Composable () -> Unit = {}) = Row(
    modifier.fillMaxWidth().padding(horizontal = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically,
) {
    KipText(text, 18.sp, 700, modifier = Modifier.weight(1f, false).semantics { heading() })
    right()
}

/** Small key made of text. */
@Composable
fun TextKey(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Kip.OnGround) =
    Box(modifier.heightIn(min = 44.dp).key(onClick = onClick).padding(horizontal = 8.dp), Alignment.Center) { KipText(text, 15.sp, 600, color) }

@Composable
fun Card(modifier: Modifier = Modifier, gap: Dp = 10.dp, color: Color = Kip.Card2, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(color).padding(16.dp), Arrangement.spacedBy(gap), content = content,
)

/** One choice among equal options. The chosen one is white. */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier, fill: Boolean = true, background: Color = Kip.Card2) =
    Row(modifier.clip(CircleShape).background(background).padding(4.dp)) {
        for ((value, name) in options) {
            val on = value == chosen
            Box(
                (if (fill) Modifier.weight(1f) else Modifier.widthIn(min = 58.dp)).heightIn(min = 44.dp).clip(CircleShape)
                    .background(if (on) Color.White else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onChoose(value) }.semantics { selected = on }.padding(horizontal = 8.dp),
                Alignment.Center,
            ) { KipText(name, 16.sp, 600, if (on) Color.Black else Color.White) }
        }
    }

@Composable
fun Toggle(on: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (on) 32.dp else 4.dp, if (LocalAnimated.current) tween(150) else tween(0), label = "")
    Box(
        Modifier.size(64.dp, 44.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Switch) { onChange(!on) }
            .semantics { contentDescription = label; toggleableState = ToggleableState(on) },
        Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(36.dp).clip(CircleShape).background(if (on) Kip.Accent else Kip.Edge))
        Box(Modifier.offset(x).size(28.dp).clip(CircleShape).background(if (on && Kip.Accent == Color.White) Color.Black else Color.White))
    }
}

@Composable
fun ToggleRow(text: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 52.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
) {
    KipText(text, 16.sp, 600, maxLines = 2, modifier = Modifier.weight(1f).clearAndSetSemantics {})
    Toggle(on, text, onChange)
}

/** A row that decreases and increases a value. The key fades at the limit. */
@Composable
fun StepRow(text: String, value: String, unit: String = "", less: Boolean = true, more: Boolean = true, onStep: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
) {
    KipText(text, 16.sp, 600, maxLines = 2, modifier = Modifier.weight(1f), fit = true)
    StepKey(KipIcons.Minus, "${stringResource(R.string.decrease)}: $text", less) { onStep(-1) }
    Row(Modifier.width(88.dp), Arrangement.Center, Alignment.Bottom) {
        KipText(value, 20.sp, 700, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (unit.isNotEmpty()) KipText(" $unit", 14.sp, 600)
    }
    StepKey(KipIcons.Plus, "${stringResource(R.string.increase)}: $text", more) { onStep(1) }
}

@Composable
fun StepKey(icon: ImageVector, label: String, enabled: Boolean = true, size: Dp = 48.dp, background: Color = Kip.Card3, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val held by touch.collectIsPressedAsState()
    val step by rememberUpdatedState(onClick)
    var ran by remember { mutableStateOf(false) }
    // A held key goes on stepping. Letting go is then not one step more.
    LaunchedEffect(held, enabled) {
        if (!held || !enabled) return@LaunchedEffect
        ran = false
        delay(450)
        ran = true
        while (true) { step(); delay(80) }
    }
    Box(
        Modifier.size(size).clip(CircleShape).background(background)
            .clickable(touch, LocalIndication.current, enabled, role = Role.Button) { if (ran) ran = false else onClick() }.semantics { contentDescription = label },
        Alignment.Center,
    ) { Glyph(icon, 24.dp, if (enabled) Color.White else Kip.Edge) }
}

@Composable
fun Chip(text: String, on: Boolean, modifier: Modifier = Modifier, background: Color = Kip.Card2, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 44.dp).clip(CircleShape).background(if (on) Color.White else background)
        .clickable(role = Role.Checkbox, onClick = onClick).semantics { selected = on }.padding(horizontal = 16.dp),
    Alignment.Center,
) { KipText(text, 16.sp, 600, if (on) Color.Black else Color.White) }

/** "Add" key with a dashed edge. */
@Composable
fun Modifier.dashed(corner: Dp) = drawBehind {
    val line = 2.dp.toPx()
    drawRoundRect(
        Kip.Edge, topLeft = androidx.compose.ui.geometry.Offset(line / 2, line / 2), size = Size(size.width - line, size.height - line),
        cornerRadius = CornerRadius(corner.toPx()), style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4 * line, 3 * line))),
    )
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, hint: String = "", lines: Int = 1, onDone: (() -> Unit)? = null) {
    BasicTextField(
        value, onChange, modifier.heightIn(min = 52.dp).semantics { contentDescription = label },
        textStyle = TextStyle(Color.White, 17.sp, FontWeight(500), fontFamily = Geist),
        singleLine = lines == 1, minLines = lines, cursorBrush = SolidColor(Kip.Accent),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = if (lines > 1) ImeAction.Default else ImeAction.Done),
        keyboardActions = KeyboardActions { onDone?.invoke(); defaultKeyboardAction(ImeAction.Done) },
    ) { inner ->
        Box(
            Modifier.clip(RoundedCornerShape(22.dp)).background(Kip.Card3).border(1.5.dp, Kip.Edge, RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            if (lines == 1) Alignment.CenterStart else Alignment.TopStart,
        ) {
            if (value.isEmpty() && hint.isNotEmpty()) KipText(hint, 17.sp, color = Kip.Dim, modifier = Modifier.clearAndSetSemantics {})
            inner()
        }
    }
}

@Composable
fun Bar(part: Float, modifier: Modifier = Modifier, height: Dp = 8.dp, color: Color = Kip.Accent, back: Color = Kip.Card3) =
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(back)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(part.coerceIn(0f, 1f)).clip(CircleShape).background(color))
    }

/** An icon with a value below it. */
@Composable
fun Stat(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier, size: TextUnit = 24.sp, ink: Color = Color.White, tint: Color = Kip.OnGround, iconSize: Dp = 26.dp) =
    Column(modifier.clearAndSetSemantics { contentDescription = "$label $value" }, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Glyph(icon, iconSize, tint)
        KipText(value, size, 700, ink)
    }

/** Panel opening from the bottom. Closes by touching outside or with the back key. [below] is the room left under it. [footer] stays in place while the rest scrolls. */
@Composable
fun Sheet(title: String, onClose: () -> Unit, below: Dp = 0.dp, footer: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val opening = LocalOpening.current
    BackHandler(!opening.leaving, onClose)
    val close = stringResource(R.string.close)
    Box(Modifier.fillMaxSize().clipToBounds().leaving(opening.leaving)) {
        Box(
            Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = .6f * opening.part().coerceIn(0f, 1f)) }
                .clickable(remember { MutableInteractionSource() }, null, onClick = onClose).semantics { contentDescription = close },
        )
        Column(
            Modifier.align(Alignment.BottomCenter).padding(top = 48.dp).fillMaxWidth()
                // The spring may pass its end a little, the panel does not leave the lower edge then.
                .graphicsLayer { translationY = size.height * (1 - opening.part()).coerceAtLeast(0f) }.clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                .background(Kip.Card).clickable(remember { MutableInteractionSource() }, null) {}
                .padding(bottom = below),
        ) {
            Column(
                Modifier.weight(1f, false).verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = if (footer == null) 20.dp else 10.dp),
                Arrangement.spacedBy(10.dp),
            ) {
                if (title.isNotEmpty()) KipText(title, 25.sp, 700, maxLines = 2, modifier = Modifier.semantics { heading() })
                content()
            }
            if (footer != null) Box(Modifier.padding(start = 18.dp, end = 18.dp, bottom = if (below > 0.dp) 0.dp else 20.dp)) { footer() }
        }
    }
}

@Composable
fun UndoBar(text: String, onUndo: () -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.popped().padding(horizontal = 12.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Kip.Card3)
        .padding(start = 18.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    KipText(text, 16.sp, 600, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
    Pill(stringResource(R.string.undo), onUndo, background = Color.White, size = 16.sp)
}

const val HOLD_MS = 900

/** A key that ignores accidental touches. Fills up while held. A short tap only calls [onTap]. */
@Composable
fun HoldKey(
    label: String, onHeld: () -> Unit, modifier: Modifier, shape: Shape, background: Color, fill: Color, onTap: () -> Unit = {}, content: @Composable BoxScope.() -> Unit,
) {
    val tapped by rememberUpdatedState(onTap)
    val held by rememberUpdatedState(onHeld)
    val scope = rememberCoroutineScope()
    val part = remember { Animatable(0f) }
    Box(
        modifier.clip(shape).background(background)
            // With a screen reader a double tap is enough instead of holding.
            .clearAndSetSemantics { contentDescription = label; role = Role.Button; onClick { held(); true } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    val grow = scope.launch { part.animateTo(1f, tween(HOLD_MS, easing = LinearEasing)) }
                    val done = scope.launch { delay(HOLD_MS.toLong()); held() }
                    val up = waitForUpOrCancellation()
                    if (up != null && !done.isCompleted) tapped()
                    done.cancel()
                    grow.cancel()
                    scope.launch { part.snapTo(0f) }
                }
            }
            .drawBehind { drawRect(fill, size = Size(size.width * part.value, size.height)) },
        Alignment.Center, content = content,
    )
}

/** Settings and list row: title, description, arrow on the right. */
/** Corners of a settings row. In a [Group] the rows lie close together and only the group is round. */
val LocalRowShape = compositionLocalOf<Shape> { RoundedCornerShape(26.dp) }

/** Settings that belong together under one heading. */
@Composable
fun Group(name: String, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
    KipText(name, 16.sp, 700, Kip.OnGround, modifier = Modifier.padding(start = 18.dp).semantics { heading() })
    CompositionLocalProvider(LocalRowShape provides RoundedCornerShape(6.dp)) {
        Column(Modifier.clip(RoundedCornerShape(26.dp)), Arrangement.spacedBy(2.dp), content = content)
    }
}

@Composable
fun LinkRow(title: String, text: String, onClick: () -> Unit, background: Color = Kip.Card2) = Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp).key(null, LocalRowShape.current, background, onClick).padding(horizontal = 18.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        KipText(title, 17.sp, 600, maxLines = 3)
        if (text.isNotEmpty()) KipText(text, 14.sp, color = Kip.Dim, maxLines = 2)
    }
    Glyph(KipIcons.Forward, 24.dp)
}

/** Colours offered for a new album, mood and podcast. */
val ListColors = listOf(0xFF7A59, 0x6E97FF, 0xF2C14E, 0x2FA39A, 0xF28AB2, 0xA98BE8)

fun rgb(value: Int) = Color(0xFF000000.toInt() or value)

@Composable
fun ColorPicker(chosen: Int, onChoose: (Int) -> Unit) {
    val names = androidx.compose.ui.platform.LocalResources.current.getStringArray(R.array.colors)
    val order = listOf(0, 1, 2, 3, 9, 10)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        ListColors.forEachIndexed { i, color -> Swatch(rgb(color), names[order[i]], color == chosen) { onChoose(color) } }
    }
}

@Composable
fun Swatch(color: Color, label: String, on: Boolean, modifier: Modifier = Modifier, ring: Color = Color.White, onClick: () -> Unit) = Box(
    modifier.size(44.dp).clip(CircleShape).clickable(role = Role.RadioButton, onClick = onClick)
        .semantics { contentDescription = label; selected = on }
        .then(if (on) Modifier.border(3.dp, ring, CircleShape) else Modifier),
    Alignment.Center,
) { Box(Modifier.size(34.dp).clip(CircleShape).background(color).border(1.dp, Kip.Edge, CircleShape)) }

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) = KipText(text, 15.sp, color = Kip.Dim, maxLines = 5, modifier = modifier.padding(horizontal = 4.dp))

@Composable
fun BigPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, background: Color = Kip.Accent, height: Dp = 60.dp, icon: ImageVector? = null) =
    Pill(text, onClick, modifier.fillMaxWidth().heightIn(min = height), background, icon, size = 19.sp)

/** Short text aligned to the right. */
@Composable
fun Side(text: String, color: Color = Color.White) = KipText(text, 15.sp, 500, color, align = TextAlign.End)
