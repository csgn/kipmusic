package dev.kipmusic.ui

import dev.kipmusic.core.Body
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.ui.scene.Worn
import kotlin.math.PI
import androidx.compose.ui.semantics.onClick
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.Stable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animate
import dev.kipmusic.core.DayPart
import dev.kipmusic.core.Dye
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.core.Look
import dev.kipmusic.core.Pick
import dev.kipmusic.core.Place
import dev.kipmusic.core.Stage
import dev.kipmusic.core.Weather
import dev.kipmusic.data.Settings
import dev.kipmusic.core.gaitOf
import dev.kipmusic.ui.scene.BackView
import dev.kipmusic.ui.scene.Part
import dev.kipmusic.ui.scene.SceneState
import dev.kipmusic.ui.scene.SelfieView
import dev.kipmusic.ui.scene.SideView
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlin.math.sqrt

enum class WardrobeMode { Face, Body, Clothes, Extras, Scene, Theme, Speed }

/** What stands on a key: a sign of the design, or something worn on the runner's own body. */
private sealed interface Face {
    class Sign(val id: String) : Face
    class Wear(val pick: Pick, val value: Int) : Face
}

private class Option(val face: Face, val name: String, val on: Boolean, val choose: () -> Unit) {
    constructor(sign: String, name: String, on: Boolean, choose: () -> Unit) : this(Face.Sign(sign), name, on, choose)
}

/** [names] and [colors] are in the same order. */
private class Paint(val colors: List<Int>, val names: List<String>, val now: Int, val choose: (Int) -> Unit)

private class Tool(val name: String, val face: Face, val options: List<Option>, val paint: Paint? = null, val dim: Boolean = false) {
    constructor(name: String, sign: String, options: List<Option>, paint: Paint? = null) : this(name, Face.Sign(sign), options, paint)
}

private val Cloth = listOf(0xFF7A59, 0x6E97FF, 0xFFD23F, 0x2FA39A, 0xFFFFFF, 0x23304F, 0x1A1C21, 0x8E95A3, 0xE5484D, 0xF28AB2, 0x8B5CD6, 0x3FA65A)
private val Metal = listOf(0xF2C14E, 0xDDE3EA, 0xE8A48C, 0x1A1C21, 0x6E97FF, 0xE5484D)
private val Skin = listOf(0xF6D3B8, 0xEDB98F, 0xD79A6C, 0xA8693F, 0x7A4A2E, 0x4E2F20)
private val HairColors = listOf(0x2A1A14, 0x6B3A1E, 0xB5512B, 0xE3B457, 0xA9ADB5, 0xD65CA8)
private val KeyColors = listOf(0xFFFFFF, 0x1A1C21, 0x6E97FF, 0xFF7A59, 0xFFD23F, 0x2FA39A)
private val KeyNames = listOf(4, 6, 1, 0, 2, 3)

private val Names = mapOf(
    Pick.Hair to R.array.o_Hair, Pick.Beard to R.array.o_Beard, Pick.Top to R.array.o_Top,
    Pick.Pattern to R.array.o_Pattern, Pick.Bottom to R.array.o_Bottom, Pick.Shoe to R.array.o_Shoe, Pick.Sock to R.array.o_Sock, Pick.Glove to R.array.o_Glove,
    Pick.Head to R.array.o_Head, Pick.Phone to R.array.o_Phone, Pick.Wire to R.array.o_Wire, Pick.Glass to R.array.o_Glass, Pick.Bag to R.array.o_Bag,
)
private val Dyes = mapOf(
    Pick.Hair to Dye.Hair, Pick.Top to Dye.Top, Pick.Bottom to Dye.Bottom, Pick.Shoe to Dye.Shoe, Pick.Sock to Dye.Sock, Pick.Glove to Dye.Glove,
    Pick.Head to Dye.Head, Pick.Phone to Dye.Phone, Pick.Glass to Dye.Glass, Pick.Bag to Dye.Bag, Pick.Jewel to Dye.Jewel,
)

/** Value of a part that is not worn. It has no colour to choose and its tool is faded. */
private fun Look.empty(pick: Pick) = when (pick) {
    Pick.Hair, Pick.Beard, Pick.Sock, Pick.Glove, Pick.Head, Pick.Glass, Pick.Bag, Pick.Jewel -> this[pick] == 0
    Pick.Phone -> this[pick] == 2
    else -> false
}

/** Editing screen that works like a camera. Choices show in the scene at once, only the shutter saves them. */
@Composable
fun WardrobeScreen(first: WardrobeMode, skyUnknown: Boolean, onSave: () -> Unit, onCancel: () -> Unit) {
    val scene = LocalScene.current
    var mode by rememberSaveable { mutableStateOf(first) }
    var tool by rememberSaveable(mode) { mutableIntStateOf(0) }
    val tools = toolsOf(mode, scene)
    val now = tools.getOrNull(tool.coerceIn(0, (tools.size - 1).coerceAtLeast(0)))
    val animated = LocalAnimated.current
    val flash = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val turntable = rememberTurntable()
    fun save() {
        if (flash.isRunning) return
        if (!animated) return onSave()
        // Flashes like a camera, then saves.
        scope.launch {
            flash.snapTo(1f)
            flash.animateTo(0f, tween(420))
            onSave()
        }
    }
    fun go(by: Int) { mode = WardrobeMode.entries[(mode.ordinal + by).coerceIn(0, WardrobeMode.entries.lastIndex)] }
    val swipe by rememberUpdatedState(::go)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight * .42f
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(38.dp)).background(Kip.Card).then(
                    // The character is turned by the finger, the other pictures lead to the next page.
                    if (mode < WardrobeMode.Scene) Modifier.turning(turntable) else Modifier.pointerInput(Unit) {
                        var moved = 0f
                        detectHorizontalDragGestures({ moved = 0f }, { if (moved < -44.dp.toPx()) swipe(1) else if (moved > 44.dp.toPx()) swipe(-1) }) { _, by -> moved += by }
                    },
                ),
            ) {
                View(mode, scene, turntable)
                if (mode < WardrobeMode.Scene) TurnHint(turntable, Modifier.align(Alignment.BottomCenter))
                if (mode == WardrobeMode.Speed) Note(stringResource(R.string.speed_note), Modifier.padding(12.dp), Kip.Card2)
                else if (tools.isNotEmpty()) ToolRow(tools, tool, scene) { tool = it }
                if (mode == WardrobeMode.Scene && skyUnknown && scene.stage.weather == null) Note(stringResource(R.string.no_weather), Modifier.padding(start = 12.dp, end = 12.dp, top = 72.dp), Kip.Accent)
                if (mode == WardrobeMode.Theme) SampleKeys(Modifier.align(Alignment.BottomCenter))
                Box(Modifier.fillMaxSize().drawBehind { if (flash.value > 0f) drawRect(Color.White, alpha = flash.value) })
            }
            // All measures are seen at once. A low screen keeps room for the character and scrolls them.
            if (mode == WardrobeMode.Body) Column(Modifier.fillMaxWidth().heightIn(max = low).verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 6.dp)) {
                Measures(scene.body, LocalFmt.current.settings.pound) { scene.body = it; scene.look = scene.look.of(it.sex) }
            // Room for a title and two lines of names, whatever the size of the text, so the colours are not pressed flat.
            } else Column(Modifier.fillMaxWidth().height(116.dp + with(LocalDensity.current) { 62.sp.toDp() }), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                if (mode == WardrobeMode.Speed) SpeedPanel(scene) else if (now != null) {
                    KipText(now.title(), 16.sp, 600, modifier = Modifier.padding(top = 9.dp))
                    if (now.options.isNotEmpty()) Options(now, scene)
                    if (now.paint != null && !now.dim) Colors(now.paint)
                    if (mode == WardrobeMode.Scene) KipText(stringResource(if (tool > 0) R.string.automatic_note else R.string.automatic_place), 13.sp, color = Kip.Dim, maxLines = 2, align = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
            Box(Modifier.tip(Tip.Modes)) { ModeRow(mode) { mode = it } }
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 22.dp, bottom = 16.dp, top = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Box(Modifier.width(110.dp)) { TextKey(stringResource(R.string.cancel), onCancel, color = Color.White) }
                Box(Modifier.tip(Tip.Save)) { Shutter(stringResource(R.string.save_look), Color.White, onClick = ::save) }
                Box(Modifier.width(102.dp), Alignment.CenterEnd) {
                    if (mode < WardrobeMode.Theme) IconKey(
                        KipIcons.Flip, stringResource(R.string.flip_camera), { mode = if (mode == WardrobeMode.Scene) WardrobeMode.Face else WardrobeMode.Scene }, Modifier.size(52.dp), background = Kip.Card2,
                    )
                }
            }
        }
    }
}

/** The part of the wardrobe that dresses the runner, for a page with keys of its own. [between] stands under the picture. */
@Composable
internal fun DressingRoom(mode: WardrobeMode, modifier: Modifier, between: @Composable () -> Unit) {
    val scene = LocalScene.current
    var tool by rememberSaveable(mode) { mutableIntStateOf(0) }
    val tools = toolsOf(mode, scene)
    val now = tools[tool.coerceIn(tools.indices)]
    val turntable = rememberTurntable()
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(30.dp)).background(Kip.Card)) {
            val tall = maxHeight / maxWidth * 342f
            val near = if (mode == WardrobeMode.Face) 1.9f else (tall / 250f).coerceIn(.7f, 1.5f)
            SelfieView(scene, near, 171f - 170f * near, tall / 2 - (if (mode == WardrobeMode.Face) 112f else 162f) * near, Modifier.fillMaxSize().turning(turntable)) { turntable.at }
            TurnHint(turntable, Modifier.align(Alignment.BottomCenter))
        }
        between()
        ToolRow(tools, tool, scene, 0.dp) { tool = it }
        Column(Modifier.fillMaxWidth().height(100.dp + with(LocalDensity.current) { 56.sp.toDp() }), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
            KipText(now.title(), 16.sp, 600)
            if (now.options.isNotEmpty()) Options(now, scene)
            if (now.paint != null && !now.dim) Colors(now.paint)
        }
    }
}

/** Another whole outfit. The skin and the sex stay, they are not a matter of taste. */
internal fun surprise(look: Look, random: kotlin.random.Random = kotlin.random.Random): Look {
    fun change(part: Int) = random.nextInt(100) < part
    var next = look
    fun wear(pick: Pick, chance: Int) {
        val some = pick.options.filter { it != 0 && !(pick == Pick.Phone && it == 2) || pick !in Bare }
        next = next.with(pick, if (change(chance)) some.random(random) else if (pick == Pick.Phone) 2 else 0)
    }
    do {
        next = look
        wear(Pick.Hair, 96)
        next = next.with(Pick.Beard, if (look[Pick.Sex] == 1 && change(40)) listOf(1, 2, 3).random(random) else 0)
        for (pick in listOf(Pick.Top, Pick.Bottom, Pick.Shoe, Pick.Sock)) next = next.with(pick, pick.options.random(random))
        next = next.with(Pick.Pattern, if (next.allows(Pick.Pattern)) Pick.Pattern.options.random(random) else Pick.Pattern.default)
        wear(Pick.Glove, 12)
        wear(Pick.Head, 60)
        wear(Pick.Phone, 75)
        next = next.with(Pick.Wire, 0)
        wear(Pick.Glass, 35)
        wear(Pick.Bag, 25)
        next = next.with(Pick.Jewel, if (change(35)) 1 shl random.nextInt(4) else 0)
        for (dye in Dye.entries) when (dye) {
            Dye.Skin -> Unit
            Dye.Hair -> next = next.with(dye, HairColors.random(random))
            Dye.Jewel -> next = next.with(dye, Metal.random(random))
            else -> next = next.with(dye, Cloth.random(random))
        }
    } while (next == look)
    return next
}

/** Parts that can be left off. */
private val Bare = setOf(Pick.Hair, Pick.Glove, Pick.Head, Pick.Phone, Pick.Glass, Pick.Bag)

@Composable
private fun Tool.title(): String = if (options.isNotEmpty() || paint == null) name
else "$name: ${paint.colors.indexOf(paint.now).let { if (it < 0) stringResource(R.string.other_color).lowercase(LocalFmt.current.locale) else paint.names[it] }}"

@Composable
private fun Note(text: String, modifier: Modifier, color: Color) = Box(
    modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(color).padding(horizontal = 16.dp, vertical = 11.dp),
) { KipText(text, 15.sp, 600, readableOn(color), 3, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }

/** How far the character is turned, in radians. */
@Stable
private class Turntable(first: Float) {
    var at by mutableFloatStateOf(first)
}

@Composable
private fun rememberTurntable() = rememberSaveable(saver = Saver({ it.at }, ::Turntable)) { Turntable(0f) }

/** The finger turns the character, half a turn for two thirds of the picture. An action does it by a quarter. */
@Composable
private fun Modifier.turning(table: Turntable): Modifier {
    val scope = rememberCoroutineScope()
    val animated = LocalAnimated.current
    val name = stringResource(R.string.turn_character)
    return pointerInput(table) {
        detectHorizontalDragGestures { change, by ->
            change.consume()
            table.at -= by / size.width * 1.5f * PI.toFloat()
        }
    }.semantics {
        contentDescription = name
        onClick {
            val to = table.at - PI.toFloat() / 2
            if (animated) scope.launch { animate(table.at, to, animationSpec = tween(420)) { value, _ -> table.at = value } } else table.at = to
            true
        }
    }
}

/** Two arrows tell that the character can be turned. They go away once it was. */
@Composable
private fun TurnHint(table: Turntable, modifier: Modifier) {
    val clear by animateFloatAsState(if (table.at == 0f) 1f else 0f, tween(if (LocalAnimated.current) 260 else 0), label = "")
    if (clear > 0f) Box(modifier.padding(bottom = 10.dp).alpha(clear).clip(CircleShape).background(Color.Black.copy(alpha = .45f)).padding(horizontal = 14.dp, vertical = 5.dp)) { Glyph(KipIcons.Turn, 24.dp) }
}

/** The picture turns sideways and blurs when the camera flips. */
@Composable
private fun View(mode: WardrobeMode, scene: SceneState, turntable: Turntable) {
    val side = when (mode) { WardrobeMode.Theme, WardrobeMode.Speed -> 2; WardrobeMode.Scene -> 1; else -> 0 }
    var shown by remember { mutableIntStateOf(side) }
    val turn = remember { Animatable(1f) }
    val animated = LocalAnimated.current
    LaunchedEffect(side) {
        if (shown == side) return@LaunchedEffect
        if (animated) turn.animateTo(0f, tween(200))
        shown = side
        if (animated) turn.animateTo(1f, tween(360)) else turn.snapTo(1f)
    }
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer {
        scaleX = turn.value.coerceAtLeast(.02f)
        // Sharp only once it stands still. Android 11 and older have no blur and only turn.
        val blur = sqrt(1 - turn.value) * 26.dp.toPx()
        renderEffect = if (blur > .5f) BlurEffect(blur, blur, TileMode.Clamp) else null
        clip = true
    }) {
        val fill = Modifier.fillMaxSize()
        // Height for the drawing's width of 342 units.
        val tall = maxHeight / maxWidth * 342f
        when (shown) {
            0 -> SelfieView(scene, 1.45f, -76f, -5f + (tall - 408f) * .5f, fill) { turntable.at }
            1 -> BackView(scene, tall / 2 - 66f, fill)
            // The runner stands right above the keys.
            else -> SideView(scene, tall * 390f / 342f - 401f, fill)
        }
        if (shown < 2) Box(
            fill.drawBehind {
                val line = Color.White.copy(alpha = .3f)
                for (i in 1..2) {
                    drawLine(line, Offset(size.width * i / 3, 0f), Offset(size.width * i / 3, size.height), 1.dp.toPx())
                    drawLine(line, Offset(0f, size.height * i / 3), Offset(size.width, size.height * i / 3), 1.dp.toPx())
                }
            },
        )
    }
}

/** What is worn, places and times of day are whole pictures and fill their key, the others are signs with room around them. */
private fun Face.isPicture() = when (this) {
    is Face.Wear -> true
    is Face.Sign -> id.startsWith("i-place-") || id.startsWith("i-time-") && id != "i-time-auto"
}

@Composable
private fun Drawn(scene: SceneState, face: Face, modifier: Modifier) = when (face) {
    is Face.Sign -> Part(scene, face.id, ICON_BOX, modifier)
    is Face.Wear -> Worn(scene, face.pick, face.value, modifier)
}

@Composable
private fun ToolRow(tools: List<Tool>, chosen: Int, scene: SceneState, above: androidx.compose.ui.unit.Dp = 12.dp, onChoose: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().padding(top = above).tip(Tip.Parts).horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp), Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
) {
    tools.forEachIndexed { i, tool ->
        Box(
            Modifier.size(50.dp).clip(CircleShape).background(Color(0xFF4A4F5B)).border(3.dp, if (i == chosen) Kip.Accent else Color.Transparent, CircleShape)
                .clickable(role = Role.Tab) { onChoose(i) }.semantics { contentDescription = tool.name; selected = i == chosen },
            Alignment.Center,
        ) { Drawn(scene, tool.face, Modifier.size(if (tool.face.isPicture()) 50.dp else 40.dp).alpha(if (tool.dim) .55f else 1f)) }
    }
}

@Composable
private fun Options(tool: Tool, scene: SceneState) {
    val width = if (tool.options.size <= 4) 86.dp else 78.dp
    val list = rememberLazyListState()
    val at = tool.options.indexOfFirst { it.on }.coerceAtLeast(0)
    LaunchedEffect(tool.name) { list.scrollToItem((at - 1).coerceAtLeast(0)) }
    LazyRow(state = list, contentPadding = PaddingValues(horizontal = 8.dp)) {
        itemsIndexed(tool.options) { _, option ->
            Column(
                Modifier.width(width).clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 4.dp)).clickable(role = Role.RadioButton, onClick = option.choose).semantics(true) { selected = option.on },
                Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(56.dp).then(if (option.on) Modifier.border(3.dp, Kip.Accent, RoundedCornerShape(17.dp)) else Modifier), Alignment.Center) {
                    Drawn(scene, option.face, Modifier.size(if (option.face is Face.Wear) 50.dp else 46.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF4A4F5B)))
                }
                KipText(option.name, 13.sp, 600, if (option.on) Kip.OnGround else Color.White, maxLines = 2, align = TextAlign.Center, fit = true)
            }
        }
    }
}

@Composable
private fun Colors(paint: Paint) {
    var mixing by remember { mutableStateOf(false) }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        paint.colors.forEachIndexed { i, color -> Swatch(rgb(color), paint.names[i], color == paint.now) { paint.choose(color) } }
        val own = paint.now !in paint.colors
        Box(
            Modifier.size(44.dp).key(stringResource(R.string.other_color)) { mixing = true }.then(if (own) Modifier.border(3.dp, Color.White, CircleShape) else Modifier),
            Alignment.Center,
        ) { Box(Modifier.size(34.dp).clip(CircleShape).background(if (own) rgb(paint.now) else Color(0xFF4A4F5B)), Alignment.Center) { Glyph(KipIcons.Plus, 18.dp, if (own) readableOn(rgb(paint.now)) else Color.White) } }
    }
    Popup(mixing) { androidx.compose.ui.window.Dialog({ mixing = false }) { Box(Modifier.popped(90f)) { Mixer(paint.now, paint.choose) { mixing = false } } } }
}

/** Mixing one's own colour. */
@Composable
private fun Mixer(first: Int, onColor: (Int) -> Unit, onClose: () -> Unit) {
    var hsv by remember { mutableStateOf(FloatArray(3).also { android.graphics.Color.colorToHSV(0xFF000000.toInt() or first, it) }) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Kip.Card2).padding(18.dp), Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(20.dp)).background(Color(android.graphics.Color.HSVToColor(hsv))))
        listOf(R.string.hue to 360f, R.string.saturation to 1f, R.string.brightness to 1f).forEachIndexed { i, (name, most) ->
            fun set(part: Float) {
                hsv = hsv.copyOf().also { it[i] = part * most * if (i == 0) .999f else 1f }
                onColor(android.graphics.Color.HSVToColor(hsv) and 0xFFFFFF)
            }
            val part = hsv[i] / most
            KipText(stringResource(name), 15.sp, 600)
            Slider(part, stringResource(name), stringResource(R.string.percent, (part * 100).roundToInt()), { if (it != null) set(it) }, ::set)
        }
        BigPill(stringResource(R.string.done), onClose)
    }
}

@Composable
private fun ModeRow(mode: WardrobeMode, onMode: (WardrobeMode) -> Unit) {
    val cell = 82.dp
    val x by animateDpAsState(cell * -mode.ordinal, tween(if (LocalAnimated.current) 220 else 0), label = "")
    val names = LocalResources.current.getStringArray(R.array.modes)
    BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp).clipToBounds()) {
        Row(Modifier.requiredWidth(cell * names.size).offset(x = (maxWidth - cell) / 2 + x + (cell * names.size - maxWidth) / 2)) {
            WardrobeMode.entries.forEach { value ->
                val on = value == mode
                Box(Modifier.width(cell).height(44.dp).clickable(role = Role.Tab) { onMode(value) }.semantics { selected = on }, Alignment.Center) {
                    KipText(names[value.ordinal], 14.sp, if (on) 700 else 500, if (on) Kip.OnGround else Color.White)
                }
            }
        }
    }
}

/** How the theme will look on the run keys. */
@Composable
private fun SampleKeys(modifier: Modifier) = Row(modifier.padding(horizontal = 14.dp, vertical = 10.dp).clearAndSetSemantics {}, Arrangement.spacedBy(8.dp)) {
    val shape = RoundedCornerShape(Kip.BigCorner)
    @Composable
    fun side(icon: androidx.compose.ui.graphics.vector.ImageVector, m: Modifier) =
        Box(m.height(62.dp).clip(shape).background(Kip.Side), Alignment.Center) { Glyph(icon, 32.dp, readableOn(Kip.Side)) }
    side(KipIcons.Previous, Modifier.weight(1f))
    Row(Modifier.weight(1.7f).height(62.dp).clip(shape).background(Kip.Main).padding(horizontal = 6.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Glyph(KipIcons.Pause, 28.dp, readableOn(Kip.Main))
        KipText(stringResource(R.string.pause), 18.sp, 700, readableOn(Kip.Main), modifier = Modifier.weight(1f, false))
    }
    side(KipIcons.Next, Modifier.weight(1f))
}

@Composable
private fun SpeedPanel(scene: SceneState) {
    val fmt = LocalFmt.current
    val names = LocalResources.current.getStringArray(R.array.gaits)
    val gait = gaitOf(scene.speed).ordinal
    KipText(names[gait], 16.sp, 600, modifier = Modifier.padding(top = 9.dp))
    Options(Tool("speed", "", listOf(0.0, 4.8, 10.6, 16.5).mapIndexed { i, kmh -> Option("i-gait-$i", names[i], i == gait) { scene.speed = kmh } }), scene)
    val shown = String.format(Locale.ROOT, "%.1f", scene.speed).toDouble()
    val text = "${fmt.units.copy(speed = true).rateOf(shown)} ${fmt.units.copy(speed = true).rateName}"
    Box(Modifier.padding(horizontal = 20.dp)) { Slider((scene.speed / 18).toFloat(), stringResource(R.string.speed), text, { if (it != null) scene.speed = it * 18.0 }) { scene.speed = it * 18.0 } }
}

@Composable
private fun toolsOf(mode: WardrobeMode, scene: SceneState): List<Tool> {
    val res = LocalResources.current
    val cloth = res.getStringArray(R.array.colors).toList()
    val look = scene.look
    val stage = scene.stage
    val theme = scene.theme
    val titles = res.getStringArray(R.array.tools)

    fun pick(pick: Pick): Tool? {
        if (!look.allows(pick)) return null
        val options = if (pick == Pick.Jewel) res.getStringArray(R.array.o_Jewel).mapIndexed { i, name ->
            val bit = if (i == 0) 0 else 1 shl (i - 1)
            Option(Face.Wear(pick, bit), name, if (i == 0) look[pick] == 0 else look[pick] and bit != 0) { scene.look = scene.look.with(pick, if (i == 0) 0 else scene.look[pick] xor bit) }
        } else res.getStringArray(Names.getValue(pick)).mapIndexed { i, name ->
            val value = pick.options[i]
            Option(Face.Wear(pick, value), name, look[pick] == value) { scene.look = scene.look.with(pick, value) }
        }
        val dye = Dyes[pick]
        val (colors, names) = when (pick) {
            Pick.Hair -> HairColors to res.getStringArray(R.array.hair_colors).toList()
            Pick.Jewel -> Metal to res.getStringArray(R.array.metal_colors).toList()
            else -> Cloth to cloth
        }
        val empty = look.empty(pick)
        // The tool of an empty part shows its first real option, faded.
        val shown = if (empty) pick.options.first { it != look[pick] } else if (pick == Pick.Jewel) look[pick].takeLowestOneBit() else look[pick]
        return Tool(titles[pick.ordinal], Face.Wear(pick, shown), options, dye?.let { d -> Paint(colors, names, look[d]) { scene.look = scene.look.with(d, it) } }, empty)
    }

    val places = res.getStringArray(R.array.place_weather_time)
    return when (mode) {
        WardrobeMode.Face -> listOfNotNull(
            Tool(res.getStringArray(R.array.skin)[0], Face.Wear(Pick.Sex, look[Pick.Sex]), emptyList(), Paint(Skin, res.getStringArray(R.array.skin_colors).toList(), look[Dye.Skin]) { scene.look = scene.look.with(Dye.Skin, it) }),
            pick(Pick.Hair), pick(Pick.Beard),
        )
        WardrobeMode.Clothes -> listOf(Pick.Top, Pick.Pattern, Pick.Bottom, Pick.Shoe, Pick.Sock, Pick.Glove).mapNotNull(::pick)
        WardrobeMode.Extras -> listOf(Pick.Head, Pick.Phone, Pick.Wire, Pick.Glass, Pick.Bag, Pick.Jewel).mapNotNull(::pick)
        WardrobeMode.Scene -> {
            val skies = listOf<Weather?>(null) + Weather.entries
            val skyNames = listOf(stringResource(R.string.automatic)) + res.getStringArray(R.array.weathers)
            val parts = listOf<DayPart?>(null) + DayPart.entries
            listOf(
                Tool(places[0], if (stage.auto) "i-wx-auto" else "i-place-${stage.place.ordinal}", listOf(Option("i-wx-auto", skyNames[0], stage.auto) { scene.stage = scene.stage.copy(auto = true) }) + res.getStringArray(R.array.places).mapIndexed { i, name ->
                    Option("i-place-$i", name, !stage.auto && stage.place.ordinal == i) { scene.stage = scene.stage.copy(place = Place.entries[i], auto = false) }
                }),
                Tool(places[1], "i-wx-${key(stage.weather)}", skies.mapIndexed { i, it -> Option("i-wx-${key(it)}", skyNames[i], stage.weather == it) { scene.stage = scene.stage.copy(weather = it) } }),
                Tool(places[2], "i-time-${key(stage.part)}", res.getStringArray(R.array.day_parts).mapIndexed { i, name ->
                    Option("i-time-${key(parts[i])}", name, stage.part == parts[i]) { scene.stage = scene.stage.copy(part = parts[i]) }
                }),
            )
        }
        WardrobeMode.Theme -> {
            fun paint(now: Int, set: (KeyTheme, Int) -> KeyTheme) = Paint(KeyColors, KeyNames.map(cloth::get), now) { scene.theme = set(scene.theme, it) }
            listOf(
                Tool(stringResource(R.string.main_key), "i-main-0", emptyList(), paint(theme.main) { t, c -> t.copy(main = c) }),
                Tool(stringResource(R.string.side_keys), "i-side-0", emptyList(), paint(theme.side) { t, c -> t.copy(side = c) }),
                Tool(stringResource(R.string.accent), "i-acc-0", emptyList(), paint(theme.accent) { t, c -> t.copy(accent = c) }),
                Tool(stringResource(R.string.corners), "i-r-${theme.corner}", res.getStringArray(R.array.corner_names).mapIndexed { i, name ->
                    Option("i-r-$i", name, theme.corner == i) { scene.theme = scene.theme.copy(corner = i) }
                }),
            )
        }
        WardrobeMode.Body, WardrobeMode.Speed -> emptyList()
    }
}

private fun key(value: Enum<*>?) = value?.name?.lowercase() ?: "auto"

/** Puts the choices back into the scene. */
fun SceneState.restore(look: Look, theme: KeyTheme, stage: Stage, body: Body) {
    this.look = look
    this.theme = theme
    this.stage = stage
    this.body = body
}

/** Takes over what has changed in the settings. Another setting changed while editing the character does not undo what is being tried. */
fun SceneState.follow(old: Settings?, new: Settings) {
    val moved = old != null && old.stage.auto && old.stage != new.stage && old.stage.copy(place = new.stage.place) == new.stage
    if (old == null || old.look != new.look || old.theme != new.theme || old.stage != new.stage && !moved || old.body != new.body) restore(new.look, new.theme, new.stage, new.body)
    // The map found another place. What is being tried stays then too.
    else if (moved && stage.auto) stage = stage.copy(place = new.stage.place)
}
