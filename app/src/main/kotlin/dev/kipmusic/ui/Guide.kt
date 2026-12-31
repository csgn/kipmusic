package dev.kipmusic.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import dev.kipmusic.R
import kotlinx.coroutines.delay

/** What the guide says about the parts of each screen, in the order it goes through them. A part that is not on the screen is left out. */
enum class Tip(val screen: Screen, @StringRes val title: Int, @StringRes val text: Int) {
    Face(Screen.Home, R.string.tip_face, R.string.tip_face_text),
    NewRun(Screen.Home, R.string.tip_new_run, R.string.tip_new_run_text),
    Now(Screen.Home, R.string.tip_now, R.string.tip_now_text),
    WeekGoal(Screen.Home, R.string.tip_week, R.string.tip_week_text),
    Menus(Screen.Home, R.string.tip_menus, R.string.tip_menus_text),
    Goal(Screen.Setup, R.string.tip_goal, R.string.tip_goal_text),
    RunMusic(Screen.Setup, R.string.tip_run_music, R.string.tip_run_music_text),
    Start(Screen.Setup, R.string.tip_start, R.string.tip_start_text),
    RunTop(Screen.Run, R.string.tip_run_top, R.string.tip_run_top_text),
    RunSide(Screen.Run, R.string.tip_run_side, R.string.tip_run_side_text),
    RunFold(Screen.Run, R.string.tip_run_fold, R.string.tip_run_fold_text),
    RunPause(Screen.Run, R.string.tip_run_pause, R.string.tip_run_pause_text),
    AddMusic(Screen.Library, R.string.tip_add, R.string.tip_add_text),
    Kinds(Screen.Library, R.string.tip_kinds, R.string.tip_kinds_text),
    Mini(Screen.Library, R.string.tip_mini, R.string.tip_mini_text),
    Swipe(Screen.Player, R.string.tip_swipe, R.string.tip_swipe_text),
    MusicKeys(Screen.Player, R.string.tip_keys, R.string.tip_keys_text),
    Sound(Screen.Player, R.string.tip_sound, R.string.tip_sound_text),
    Headset(Screen.Player, R.string.tip_headset, R.string.tip_headset_text),
    Views(Screen.Calendar, R.string.tip_views, R.string.tip_views_text),
    DayReport(Screen.Calendar, R.string.tip_day, R.string.tip_day_text),
    Others(Screen.More, R.string.tip_more, R.string.tip_more_text),
    Parts(Screen.Wardrobe, R.string.tip_parts, R.string.tip_parts_text),
    Modes(Screen.Wardrobe, R.string.tip_modes, R.string.tip_modes_text),
    Save(Screen.Wardrobe, R.string.tip_shutter, R.string.tip_shutter_text),
    Drink(Screen.Water, R.string.tip_drink, R.string.tip_drink_text),
    Remind(Screen.Water, R.string.tip_remind, R.string.tip_remind_text),
    Map(Screen.Trail, R.string.tip_map, R.string.tip_map_text),
    Hills(Screen.Progress, R.string.tip_hills, R.string.tip_hills_text),
    Road(Screen.Road, R.string.tip_road, R.string.tip_road_text),
    Collage(Screen.Summary, R.string.tip_collage, R.string.tip_collage_text),
    Memory(Screen.Summary, R.string.tip_memory, R.string.tip_memory_text),
    Who(Screen.Profile, R.string.tip_who, R.string.tip_who_text),
    Shoot(Screen.Gallery, R.string.tip_shoot, R.string.tip_shoot_text),
    Shows(Screen.Podcast, R.string.tip_shows, R.string.tip_shows_text),
}

/** Where a part of the screen is, in pixels of the window. */
internal class Target {
    val ask = BringIntoViewRequester()
    var at by mutableStateOf(Rect.Zero)
}

/** Knows which parts are on the screen now. */
@Stable
class Guide {
    internal val targets = mutableStateMapOf<Tip, Target>()

    /** Sheets and questions over the screen. The guide waits until they are gone. */
    internal var popups by mutableIntStateOf(0)

    /** The guide stands over the screen. Nothing below it changes by itself meanwhile. */
    var open by mutableStateOf(false)
        internal set

    internal fun stepsOf(screen: Screen) = Tip.entries.filter { it.screen == screen && it in targets }
}

val LocalGuide = staticCompositionLocalOf { Guide() }

/** The guide points here when it tells the [tip]. */
@Composable
fun Modifier.tip(tip: Tip): Modifier {
    val guide = LocalGuide.current
    val target = remember(tip) { Target() }
    DisposableEffect(guide, tip) {
        guide.targets[tip] = target
        onDispose { if (guide.targets[tip] === target) guide.targets.remove(tip) }
    }
    return bringIntoViewRequester(target.ask).onGloballyPositioned { target.at = Rect(it.positionInRoot(), it.size.toSize()) }
}

/** The screen has come to rest before the guide speaks. */
private const val SETTLE_MS = 700L
private val DIM = Color.Black.copy(alpha = .76f)

/**
 * Explains the parts of the open [screen] one after another. Everything but the part spoken of is dimmed, and nothing below takes a touch.
 * [ready] is `false` where it was told already. [onSeen] gets `true` when no screen shall be explained any more.
 */
@Composable
fun GuideLayer(guide: Guide, screen: Screen, ready: Boolean, onSeen: (Boolean) -> Unit) {
    var steps by remember(screen) { mutableStateOf(emptyList<Tip>()) }
    var at by remember(screen) { mutableIntStateOf(0) }
    val free = ready && guide.popups == 0 && guide.stepsOf(screen).isNotEmpty()
    LaunchedEffect(screen, free) {
        steps = emptyList()
        if (!free) return@LaunchedEffect
        delay(SETTLE_MS)
        at = 0
        steps = guide.stepsOf(screen)
    }
    val tip = steps.getOrNull(at)
    val target = tip?.let(guide.targets::get)
    DisposableEffect(guide, target != null) {
        guide.open = target != null
        onDispose { guide.open = false }
    }
    if (tip == null || target == null) return
    fun end(all: Boolean) { steps = emptyList(); onSeen(all) }
    LaunchedEffect(tip) { target.ask.bringIntoView() }
    BackHandler { end(false) }
    val animated = LocalAnimated.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val seen = remember { Animatable(if (animated) 0f else 1f) }
    LaunchedEffect(Unit) { seen.animateTo(1f, tween(220)) }
    val hole by animateRectAsState(target.at.translate(-origin), if (animated) tween(280) else snap(), label = "guide")
    BoxWithConstraints(
        Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer { alpha = seen.value; compositingStrategy = CompositingStrategy.Offscreen }
            .clickable(remember { MutableInteractionSource() }, null) {}.semantics {}
            .drawBehind {
                drawRect(DIM)
                val around = hole.inflate(6.dp.toPx()).intersect(Rect(0f, 0f, size.width, size.height).deflate(3.dp.toPx()))
                if (around.isEmpty) return@drawBehind
                val corner = CornerRadius(minOf(30.dp.toPx(), around.minDimension / 2))
                drawRoundRect(Color.Black, around.topLeft, around.size, corner, blendMode = BlendMode.Clear)
                drawRoundRect(Color.White, around.topLeft, around.size, corner, style = Stroke(2.5.dp.toPx()))
            },
    ) {
        val density = LocalDensity.current
        val rest = target.at.translate(-origin)
        val (over, under) = with(density) { rest.top.toDp() to maxHeight - rest.bottom.toDp() }
        val edge = 14.dp
        // The card stands where there is more room. Beside a part that fills the screen it lies on its lower end.
        val below = under >= over
        val room = if (maxOf(over, under) < 210.dp) max(edge, bottomBar()) else if (below) maxHeight - under + edge else maxHeight - over + edge
        val low = !below || maxOf(over, under) < 210.dp
        Box(
            Modifier.align(if (low) Alignment.BottomCenter else Alignment.TopCenter).padding(horizontal = edge).padding(top = if (low) topBar() else room, bottom = if (low) room else 0.dp),
        ) { Sized { GuideCard(tip, at, steps.size, { end(false) }, { end(true) }) { if (at < steps.lastIndex) at++ else end(false) } } }
    }
}

@Composable
fun GuideCard(tip: Tip, at: Int, count: Int, onClose: () -> Unit, onNever: () -> Unit, onNext: () -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color.White).clickable(remember { MutableInteractionSource() }, null) {}.semantics {}
        .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 12.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        KipText(stringResource(tip.title), 20.sp, 700, Color.Black, modifier = Modifier.weight(1f).semantics { heading() })
        IconKey(KipIcons.Close, stringResource(R.string.close), onClose, tint = Color.Black, iconSize = 22.dp)
    }
    KipText(stringResource(tip.text), 16.sp, 500, Color.Black, 6, Modifier.padding(end = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), Arrangement.spacedBy(5.dp)) {
            if (count > 1) repeat(count) { Box(Modifier.size(if (it == at) 16.dp else 7.dp, 7.dp).clip(CircleShape).background(if (it == at) Color.Black else Color(0xFFB4B9C4))) }
        }
        TextKey(stringResource(R.string.guide_never), onNever, color = Color(0xFF3B404B))
        Pill(stringResource(if (at < count - 1) R.string.guide_next else R.string.done), onNext, background = Color.Black, size = 16.sp)
    }
}
