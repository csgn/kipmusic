package dev.kipmusic.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.Progress
import dev.kipmusic.core.Week
import dev.kipmusic.core.World
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.RunNow
import dev.kipmusic.device.Sky
import dev.kipmusic.ui.scene.AirView
import dev.kipmusic.ui.scene.LocalAir
import dev.kipmusic.ui.scene.barGround
import dev.kipmusic.ui.scene.weathered

private val Tab.icon: ImageVector
    get() = when (this) {
        Tab.Home -> KipIcons.House
        Tab.Music -> KipIcons.Note
        Tab.Run -> KipIcons.Runner
        Tab.Calendar -> KipIcons.Calendar
        Tab.More -> KipIcons.Menu
    }

@get:StringRes
private val Tab.label: Int
    get() = when (this) {
        Tab.Home -> R.string.go_home
        Tab.Music -> R.string.music
        Tab.Run -> R.string.run
        Tab.Calendar -> R.string.calendar
        Tab.More -> R.string.more
    }

/** The app on the whole screen with its menus at the bottom. Without a [tab] the screen gets their room too. With [onBack] there is a back key above it, and [above] stands right over the menus. The page at the [front] shows the whole landscape. */
@Composable
fun ClassicFrame(tab: Tab?, onTab: (Tab) -> Unit, onBack: (() -> Unit)?, front: Boolean = false, above: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) = Sized {
    val scene = LocalScene.current
    val air = scene.air
    val keyboard = keyboard()
    val bottom = bottomBar()
    // Nobody changes the menu while writing.
    val bar = tab.takeIf { keyboard <= bottom }
    LightKeys(bar != null && air.barInk != Color.White)
    AirView(scene, front, topBar())
    Column(Modifier.fillMaxSize().padding(top = topBar()).consumeWindowInsets(WindowInsets.safeDrawing)) {
        if (onBack != null) BackRow(onBack)
        Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = if (bar == null) max(keyboard, bottom) else if (front) 0.dp else 6.dp)) { CompositionLocalProvider(LocalMenus provides true, LocalAir provides air, content = content) }
        if (bar != null) above?.invoke()
        if (bar != null) Row(Modifier.fillMaxWidth().tip(Tip.Menus).barGround(air, front).padding(bottom = bottom).height(68.dp)) {
            for (one in Tab.entries) TabKey(one, one == bar, air.barInk, Modifier.weight(1f)) { onTab(one) }
        }
    }
}

@Composable
private fun TabKey(tab: Tab, on: Boolean, ink: Color, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, role = Role.Tab, onClick = onClick).semantics(true) { selected = on },
    Arrangement.spacedBy(3.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    Box(Modifier.clip(CircleShape).background(if (on) Kip.Accent else Color.Transparent).padding(horizontal = 16.dp, vertical = 3.dp)) {
        Glyph(tab.icon, 24.dp, if (on) readableOn(Kip.Accent) else ink)
    }
    KipText(stringResource(tab.label), 13.sp, if (on) 700 else 500, ink, fit = true)
}

/** How far the open page is pulled down over the one below. */
val LocalPulled = staticCompositionLocalOf<Animatable<Float, AnimationVector1D>?> { null }

/** Screens take each other's place with a short fade and keep where they were scrolled to. The one [below] is seen as far as the open one is pulled away from it. */
@Composable
fun Turned(route: Route, below: Route?, page: @Composable (Route, (Screen, Offset?) -> Unit) -> Unit) {
    val saved = rememberSaveableStateHolder()
    val animated = LocalAnimated.current
    val pulled = remember(route) { Animatable(0f) }
    val uncovered by remember(route) { derivedStateOf { pulled.value > 0f } }
    Box(Modifier.fillMaxSize()) {
        // A page below that becomes the open one stays as it is.
        for (one in if (uncovered) listOfNotNull(below, route) else listOf(route)) key(one) {
            val open = one == route
            val seen = remember { Animatable(if (animated && open) 0f else 1f) }
            LaunchedEffect(Unit) { seen.animateTo(1f, tween(160)) }
            Column(
                Modifier.fillMaxSize().leaving(!open)
                    .drawWithContent { if (open) drawContent() else clipRect(bottom = pulled.value) { this@drawWithContent.drawContent() } }
                    .graphicsLayer { alpha = seen.value },
            ) {
                // The frame has the back key only for the open page.
                if (!open && one.screen in NoBack) BackRow {}
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    CompositionLocalProvider(LocalPulled provides pulled.takeIf { open }) { saved.SaveableStateProvider("${one.screen} ${one.id}") { page(one) { _, _ -> } } }
                }
            }
        }
    }
}

@Composable
private fun BackRow(onBack: () -> Unit) = Box(Modifier.padding(start = 6.dp, top = 6.dp)) { IconKey(KipIcons.Back, stringResource(R.string.back), onBack) }

/** The first page of the classic style: what is going on now and how the week goes. */
@Composable
fun ClassicHome(
    streak: Int, sky: Sky?, world: World, run: RunNow?, recap: Week?, player: PlayerUi, week: Week, onOpen: (Screen) -> Unit, onToggle: () -> Unit, onSong: (() -> Unit)? = null, dayKcal: Int? = null, update: String? = null, offer: PlayOffer? = null, progress: Progress? = null,
) = Page(Modifier.testTag("home"), 12.dp) {
    val fmt = LocalFmt.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        FaceKey { onOpen(Screen.Profile) }
        KipText(fmt.longDay(fmt.today), 21.sp, 700, maxLines = 2, modifier = Modifier.weight(1f).semantics { heading() })
        StreakKey(streak) { onOpen(Screen.Medals) }
    }
    SkyHead(sky) { onOpen(Screen.Time) }
    when {
        run != null -> RunBanner(run, 170.dp) { onOpen(Screen.Run) }
        recap != null -> RecapBanner(recap) { onOpen(Screen.WeekStory) }
        dayKcal != null -> DayBanner(dayKcal) { onOpen(Screen.Day) }
    }
    // Nobody updates in the middle of a run.
    if (run == null && update != null) LinkRow(stringResource(R.string.update_ready, update), stringResource(R.string.update_ready_note), { onOpen(Screen.Update) })
    if (run == null) BigPill(stringResource(R.string.new_run), { onOpen(Screen.Setup) }, Modifier.tip(Tip.NewRun), icon = KipIcons.Runner)
    NowCard(player, onSong ?: { onOpen(if (player.song == null) Screen.Library else Screen.Player) }, onToggle, Modifier.tip(Tip.Now).weathered(LocalAir.current), offer)
    Card(Modifier.tip(Tip.WeekGoal).weathered(LocalAir.current), gap = 14.dp) {
        Heading(stringResource(R.string.this_week_goals)) { TextKey(stringResource(R.string.change), { onOpen(Screen.Goals) }, color = Kip.Accent) }
        WeekGoals(week)
    }
    if (progress != null) ProgressCard(progress, Modifier.weathered(LocalAir.current)) { onOpen(Screen.Progress) }
    HoursCard(sky, world, Modifier.weathered(LocalAir.current)) { onOpen(Screen.Time) }
}

/** Everything that has no menu of its own. */
@Composable
fun MoreScreen(onOpen: (Screen) -> Unit) = Page {
    Title(stringResource(R.string.more))
    Column(Modifier.tip(Tip.Others).clip(RoundedCornerShape(26.dp)), Arrangement.spacedBy(2.dp)) {
        for ((screen, name, icon) in Others) Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).background(Kip.Card2).clickable(role = Role.Button) { onOpen(screen) }.padding(horizontal = 18.dp),
            Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
        ) {
            Glyph(icon, 24.dp, Kip.Accent)
            KipText(stringResource(name), 17.sp, 600, modifier = Modifier.weight(1f))
            Glyph(KipIcons.Forward, 22.dp, Kip.Dim)
        }
    }
}

private val Others = listOf(
    Triple(Screen.Profile, R.string.profile, KipIcons.Person),
    Triple(Screen.Progress, R.string.progress, KipIcons.Hills),
    Triple(Screen.Player, R.string.player, KipIcons.Play),
    Triple(Screen.Gallery, R.string.gallery, KipIcons.Camera),
    Triple(Screen.Medals, R.string.awards, KipIcons.Medal),
    Triple(Screen.Podcast, R.string.podcast, KipIcons.Mic),
    Triple(Screen.Water, R.string.water, KipIcons.Glass),
    Triple(Screen.Wardrobe, R.string.character, KipIcons.Shirt),
    Triple(Screen.Settings, R.string.settings, KipIcons.Sliders),
    Triple(Screen.About, R.string.about, KipIcons.Info),
)
