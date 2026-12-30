package dev.kipmusic.ui

import dev.kipmusic.ui.scene.RunnerView
import kotlin.math.cos
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.sin
import kotlin.math.PI
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import dev.kipmusic.core.Week
import java.time.temporal.ChronoUnit
import java.time.Instant
import dev.kipmusic.device.nextWet
import dev.kipmusic.core.Weather
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.testTag
import dev.kipmusic.core.World
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import java.time.LocalDateTime
import dev.kipmusic.core.DayPart
import dev.kipmusic.device.SkyHour
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.timeText
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.RunNow
import dev.kipmusic.device.Sky
import dev.kipmusic.ui.scene.Part

private enum class App(val screen: Screen, @StringRes val label: Int, val art: String) {
    Run(Screen.Setup, R.string.run, "app-run"),
    Music(Screen.Library, R.string.music, "app-music"),
    Player(Screen.Player, R.string.player, "app-player"),
    Calendar(Screen.Calendar, R.string.calendar, "app-calendar"),
    Gallery(Screen.Gallery, R.string.gallery, "app-gallery"),
    Medals(Screen.Medals, R.string.awards, "app-medals"),
    Podcast(Screen.Podcast, R.string.podcast, "app-podcast"),
    Water(Screen.Water, R.string.water, "app-water"),
    Character(Screen.Wardrobe, R.string.character, "app-character"),
    Settings(Screen.Settings, R.string.settings, "app-settings"),
    About(Screen.About, R.string.about, "app-about"),
    Apps(Screen.Apps, R.string.all_apps, "app-apps"),
}

/** Weather text: `18° Clear`. `null` when unknown. */
@Composable
fun skyText(sky: Sky?): String? = sky?.let { "${LocalFmt.current.units.temperature(it.tempC)} ${LocalFmt.current.weather(it.weather)}" }

/** [onOpen] gets the screen to open and the point it grows from. */
@Composable
fun HomeScreen(
    streak: Int, sky: Sky?, world: World, run: RunNow?, recap: Week?, player: PlayerUi, onOpen: (Screen, Offset?) -> Unit, onToggle: () -> Unit, onSong: (() -> Unit)? = null, dayKcal: Int? = null, isHome: Boolean = false, offer: PlayOffer? = null,
) {
    val fmt = LocalFmt.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The run gets the room that is left, so the icons stay whole. On a tight screen the hours of the weather give way.
        val spare = maxHeight - HOME_REST
        val tall = spare.coerceIn(124.dp, maxOf(124.dp, maxWidth * .5f))
        Column(
            Modifier.testTag("home").fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    val clock = fmt.clock(fmt.now)
                    KipText(clock, if (clock.length > 5) 46.sp else 66.sp, 700, modifier = Modifier.weight(1f, false))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FaceKey { onOpen(Screen.Profile, null) }
                        StreakKey(streak) { onOpen(Screen.Medals, null) }
                    }
                }
                KipText(fmt.longDay(fmt.today), 17.sp, 500, maxLines = 2)
            }
            when {
                run != null -> RunBanner(run, tall) { onOpen(Screen.Run, null) }
                recap != null -> RecapBanner(recap) { onOpen(Screen.WeekStory, null) }
                dayKcal != null -> DayBanner(dayKcal) { onOpen(Screen.Day, null) }
            }
            SkyCard(sky, world, run == null || spare >= tall + HOURS) { onOpen(Screen.Time, null) }
            NowCard(player, onSong ?: { onOpen(if (player.song == null) Screen.Library else Screen.Player, null) }, onToggle, offer = offer)
            // The return key takes room during a run, the icons move up to stay whole.
            Column(Modifier.padding(top = if (run != null) 4.dp else 12.dp), Arrangement.spacedBy(10.dp)) {
                // The other apps are opened from here only while there is no other home screen.
                App.entries.filter { isHome || it != App.Apps }.chunked(4).forEach { line ->
                    Row(Modifier.fillMaxWidth()) {
                        line.forEach { app -> AppIcon(app, Modifier.weight(1f)) { onOpen(app.screen, it) } }
                        repeat(4 - line.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

val YellowBright = Color(0xFFFFD23F)

@Composable
internal fun StreakKey(streak: Int, onClick: () -> Unit) = Row(
    Modifier.heightIn(min = 44.dp).key("${stringResource(R.string.awards)}: ${stringResource(R.string.streak_n, streak)}", background = Kip.Card2, onClick = onClick).padding(horizontal = 14.dp),
    Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
) {
    Glyph(KipIcons.Bolt, 18.dp, YellowBright)
    KipText(streak.toString(), 20.sp, 700)
}

@Composable
fun MedalRow(text: String, color: Color, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).key(background = Kip.Card2, onClick = onClick).padding(start = 12.dp, end = 16.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Box(Modifier.size(34.dp).clip(CircleShape).background(color), Alignment.Center) { Glyph(KipIcons.Medal, 22.dp, Color.Black) }
    KipText(text, 17.sp, 700, maxLines = 2, modifier = Modifier.weight(1f))
    Glyph(KipIcons.Forward, 24.dp)
}

/** Height of everything on Home but the run in progress, and of the weather in the coming hours. */
private val HOME_REST = 636.dp
private val HOURS = 96.dp

/** The run in progress: the runner in the real scenery, the numbers and a light going round the edge. */
@Composable
internal fun RunBanner(run: RunNow, tall: Dp, onOpen: () -> Unit) {
    val fmt = LocalFmt.current
    val shape = RoundedCornerShape(30.dp)
    val moving = LocalAnimated.current && !run.paused
    val time = if (!moving) null else rememberInfiniteTransition("run").animateFloat(0f, 1f, infiniteRepeatable(tween(3_000, easing = LinearEasing)), "run")
    val glow = listOf(Kip.Warm, YellowBright, Kip.Accent, Kip.Warm)
    Box(Modifier.fillMaxWidth().clip(shape).clickable(role = Role.Button, onClick = onOpen).semantics(true) {}) {
        RunnerView(LocalScene.current, Modifier.matchParentSize())
        // The numbers are read on a dark side, the runner stays bright.
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to Color.Black, .1f to Color.Black, .32f to Color.Black.copy(alpha = .58f), .54f to Color.Transparent)))
        Column(Modifier.fillMaxWidth(.5f).heightIn(min = tall).padding(start = 18.dp, top = 6.dp, bottom = 10.dp), Arrangement.spacedBy(1.dp, Alignment.CenterVertically)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).graphicsLayer { alpha = .65f + .35f * cos((time?.value ?: 0f) * 4 * PI).toFloat() }.clip(CircleShape).background(if (run.paused) YellowBright else LiveRed))
                KipText(if (run.paused) stringResource(R.string.time_paused) else timeText(run.activeSec), 19.sp, 700, fit = true)
            }
            KipText("${fmt.units.distance(run.meters)} ${fmt.units.distanceName}", 36.sp, 700, fit = true)
            Row(
                Modifier.padding(top = 5.dp).clip(CircleShape).background(Kip.Accent).padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
            ) {
                val ink = readableOn(Kip.Accent)
                KipText(stringResource(R.string.back_to_run), 16.sp, 700, ink, modifier = Modifier.weight(1f, false), fit = true)
                Glyph(KipIcons.Forward, 20.dp, ink)
            }
        }
        Box(
            Modifier.matchParentSize().drawBehind {
                val line = 3.dp.toPx()
                val round = CornerRadius(30.dp.toPx() - line / 2)
                val at = Offset(line / 2, line / 2)
                val area = Size(size.width - line, size.height - line)
                val turn = (time?.value ?: 0f) * 2 * PI.toFloat()
                val reach = Offset(cos(turn) * size.width / 2, sin(turn) * size.width / 2)
                drawRoundRect(Brush.linearGradient(glow, center - reach, center + reach), at, area, round, style = Stroke(line))
                // How much of the goal is done.
                run.percent?.let { drawLine(YellowBright, Offset(0f, size.height - 4.dp.toPx()), Offset(size.width * it.coerceIn(0, 100) / 100f, size.height - 4.dp.toPx()), 8.dp.toPx()) }
            },
        )
    }
}

private val LiveRed = Color(0xFFFF5A4F)

private val Confetti = listOf(Color.White, Color(0xFF6E97FF), Color(0xFF8B5CD6), Color(0xFFFFD23F), Color(0xFF2FA39A))

/** Last week waiting to be looked at: a bright banner with falling confetti, a passing gleam and the days of the week. */
@Composable
internal fun RecapBanner(week: Week, onOpen: () -> Unit) {
    val fmt = LocalFmt.current
    val shape = RoundedCornerShape(26.dp)
    val time = if (!LocalAnimated.current) null else rememberInfiniteTransition("recap").animateFloat(0f, 1f, infiniteRepeatable(tween(4_000, easing = LinearEasing)), "recap")
    val ink = Color.Black
    Row(
        Modifier.fillMaxWidth().clip(shape).drawBehind {
            // Only the drawing reads the clock, the banner is not rebuilt.
            val t = time?.value ?: .3f
            drawRect(Brush.linearGradient(listOf(Kip.Warm, YellowBright), Offset.Zero, Offset(size.width, size.height)))
            for (i in 0 until 22) {
                val x = (i * 47 % 101) / 101f * size.width
                val fall = (t + (i * 29 % 23) / 23f) % 1f
                val piece = Size(4.dp.toPx(), 9.dp.toPx())
                val at = Offset(x, fall * (size.height + 2 * piece.height) - piece.height)
                rotate(360f * fall + i * 40f, at) { drawRoundRect(Confetti[i % Confetti.size], at - Offset(piece.width / 2, piece.height / 2), piece, CornerRadius(2.dp.toPx()), alpha = .75f) }
            }
            val gleam = (t * 1.6f - .3f) * size.width
            val wide = 60.dp.toPx()
            drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .45f), Color.Transparent), Offset(gleam - wide, 0f), Offset(gleam + wide, wide)))
        }.clickable(role = Role.Button, onClick = onOpen).padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(54.dp).graphicsLayer {
                val beat = time?.value?.let { sin(it * 4 * PI).toFloat() } ?: 0f
                scaleX = 1 + .07f * beat
                scaleY = scaleX
                rotationZ = 6f * beat
            }.clip(CircleShape).background(ink),
            Alignment.Center,
        ) { Glyph(KipIcons.Medal, 34.dp, YellowBright) }
        Column(Modifier.weight(1f)) {
            KipText(stringResource(R.string.recap_ready), 20.sp, 700, ink, maxLines = 2, fit = true)
            KipText("${fmt.distanceUnit(week.meters)}, ${fmt.duration(week.seconds)}", 15.sp, 600, ink)
        }
        val most = week.days.max().coerceAtLeast(1.0)
        Row(Modifier.height(44.dp), Arrangement.spacedBy(4.dp), Alignment.Bottom) {
            for (meters in week.days) Box(Modifier.size(6.dp, (6 + meters / most * 38).dp).clip(CircleShape).background(ink.copy(alpha = if (meters > 0) 1f else .35f)))
        }
    }
}

/** Hours shown ahead. */
private const val AHEAD = 24

/** The place, its weather now and in the coming hours, on the colours of the scene's sky. */
@Composable
internal fun SkyCard(sky: Sky?, world: World, ahead: Boolean, onOpen: () -> Unit) {
    val fmt = LocalFmt.current
    val scene = LocalScene.current
    val ink = Color(scene.skyInk)
    val now = fmt.now.truncatedTo(ChronoUnit.HOURS)
    val hours = remember(sky, world, now) { sky.ahead(world, now) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).drawBehind {
            val vals = scene.vals
            drawRect(if (vals == null) SolidColor(Kip.PlainCard2) else Brush.verticalGradient(listOf(Color(vals.color("sky")), Color(vals.color("sky2")))))
        }.clickable(role = Role.Button, onClick = onOpen).padding(vertical = 14.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                KipText(worldName(world, fmt.settings), 15.sp, 600, ink)
                KipText(skyText(sky) ?: stringResource(R.string.weather_unknown), 24.sp, 700, ink, fit = true)
                if (hours.isNotEmpty()) KipText(outlook(hours, world), 14.sp, 500, ink, maxLines = 2)
            }
            if (sky != null) SkyIcon(sky.weather, 54.dp)
        }
        if (ahead && hours.isNotEmpty()) Hours(hours, world, ink)
    }
}

private fun Sky?.ahead(world: World, now: LocalDateTime) = this?.hours.orEmpty().filter { world.time(Instant.ofEpochSecond(it.at)) >= now }.take(AHEAD)

/** When it will be wet next, or that it stays dry. */
@Composable
private fun outlook(hours: List<SkyHour>, world: World): String {
    val fmt = LocalFmt.current
    fun clock(at: Long) = fmt.clock(world.time(Instant.ofEpochSecond(at)))
    val wet = hours.nextWet() ?: return stringResource(R.string.dry_day)
    return stringResource(R.string.wet_from_to, fmt.weather(wet.weather), clock(wet.from), clock(wet.to))
}

@Composable
private fun Hours(hours: List<SkyHour>, world: World, ink: Color) = Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
    val fmt = LocalFmt.current
    for (hour in hours) Column(Modifier.widthIn(min = 52.dp).padding(horizontal = 4.dp), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
        KipText(fmt.clock(world.time(Instant.ofEpochSecond(hour.at))), 12.sp, 500, ink)
        SkyIcon(hour.weather, 32.dp)
        KipText(fmt.units.temperature(hour.tempC), 14.sp, 700, ink)
    }
}

/** The weather now, written right on the sky it colours. The clouds and the sun are to its right. */
@Composable
internal fun SkyHead(sky: Sky?, onOpen: () -> Unit) = Column(
    Modifier.fillMaxWidth(.62f).clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button, onClick = onOpen).heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 4.dp),
    Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
) {
    val fmt = LocalFmt.current
    if (sky == null) KipText(stringResource(R.string.weather_unknown).replaceFirstChar { it.titlecase() }, 19.sp, 600, maxLines = 2)
    else {
        KipText(fmt.units.temperature(sky.tempC), 54.sp, 700, fit = true)
        KipText(fmt.weather(sky.weather), 20.sp, 600, fit = true)
        KipText(stringResource(tip(sky.weather, LocalScene.current.air.part)), 15.sp, maxLines = 4)
    }
}

private fun tip(weather: Weather, part: DayPart) = when (weather) {
    Weather.Clear -> if (part == DayPart.Night) R.string.tip_night else R.string.tip_clear
    Weather.Cloud -> R.string.tip_cloud
    Weather.Rain -> R.string.tip_rain
    Weather.Storm -> R.string.tip_storm
    Weather.Snow -> R.string.tip_snow
    Weather.Fog -> R.string.tip_fog
}

/** The place and its coming hours. Without a forecast there is nothing to show. */
@Composable
internal fun HoursCard(sky: Sky?, world: World, modifier: Modifier, onOpen: () -> Unit) {
    val fmt = LocalFmt.current
    val now = fmt.now.truncatedTo(ChronoUnit.HOURS)
    val hours = remember(sky, world, now) { sky.ahead(world, now) }
    if (hours.isNotEmpty()) Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Kip.Card2).clickable(role = Role.Button, onClick = onOpen).padding(vertical = 16.dp), Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            KipText(worldName(world, fmt.settings), 16.sp, 700)
            KipText(outlook(hours, world), 14.sp, color = Kip.Dim, maxLines = 2)
        }
        Hours(hours, world, Color.White)
    }
}

/** A weather picture on a dark disc, so a white cloud stays visible on a bright sky. */
@Composable
private fun SkyIcon(weather: Weather, size: Dp) = Box(Modifier.size(size).clip(CircleShape).background(Color(0xFF4A4F5B)), Alignment.Center) {
    Part(LocalScene.current, "i-wx-${weather.name.lowercase()}", ICON_BOX, Modifier.size(size * .86f))
}

@Composable
internal fun NowCard(player: PlayerUi, onOpen: () -> Unit, onToggle: () -> Unit, modifier: Modifier = Modifier, offer: PlayOffer? = null) {
    val song = player.song
    val label = if (song != null) stringResource(R.string.open_player, song.title) else offer?.label ?: stringResource(R.string.add_music)
    val open = if (song == null && offer != null) offer.act else onOpen
    Row(modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(26.dp)).background(Kip.Card2), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).fillMaxHeight().clickable(onClick = open).clearAndSetSemantics {
                contentDescription = label; role = Role.Button; onClick { open(); true }
            }.padding(start = 10.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            val cover = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
            if (song != null) SongCover(song.id, song.coverFile, cover) else Part(LocalScene.current, "app-player", 84f, cover)
            Column(Modifier.weight(1f)) {
                SongTitle(song?.title ?: offer?.title ?: stringResource(R.string.no_music), 16.sp)
                // Not every file names its artist. An empty line would push the title up.
                (player.under() ?: offer?.text ?: stringResource(R.string.add_music)).let { if (it.isNotEmpty()) KipText(it, 13.sp, color = Kip.Dim) }
            }
            // The whole card starts the music, the sign only shows it.
            if (song == null && offer != null) Box(Modifier.padding(horizontal = 10.dp).size(46.dp).clip(CircleShape).background(Kip.Accent), Alignment.Center) { Glyph(KipIcons.Play, 22.dp, readableOn(Kip.Accent)) }
        }
        if (song != null) IconKey(
            if (player.playing) KipIcons.Pause else KipIcons.Play,
            stringResource(if (player.playing) R.string.pause_music else R.string.play_music), onToggle,
            Modifier.padding(horizontal = 10.dp).size(46.dp), readableOn(Kip.Accent), 22.dp, Kip.Accent,
        )
    }
}

@Composable
private fun AppIcon(app: App, modifier: Modifier, onOpen: (Offset) -> Unit) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button) { onOpen(bounds.center) }.semantics(true) {}.padding(vertical = 4.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(62.dp).onGloballyPositioned { bounds = it.boundsInRoot() }.clip(RoundedCornerShape(17.dp)).background(AppColors.getValue(app.art))) {
            Part(LocalScene.current, app.art, 84f, Modifier.fillMaxSize())
            if (app == App.Calendar) KipText(
                LocalFmt.current.today.dayOfMonth.toString(), 34.sp, 700, Color.Black,
                modifier = Modifier.align(Alignment.BottomCenter).offset(y = 3.dp).clearAndSetSemantics {},
            )
        }
        KipText(stringResource(app.label), 13.sp, 600, fit = true)
    }
}

/** Background of the app pictures. */
private val AppColors = mapOf(
    "app-run" to Color(0xFFFF7A59), "app-music" to Color(0xFF8B5CD6), "app-player" to Color(0xFF1D3B73), "app-calendar" to Color.White,
    "app-gallery" to Color(0xFF2FA39A), "app-medals" to YellowBright, "app-podcast" to Color(0xFFE5484D), "app-water" to Color(0xFF9FD5F5),
    "app-character" to Color(0xFFF28AB2), "app-settings" to Color(0xFF5B616C), "app-about" to Color(0xFF3E63DD), "app-apps" to Color(0xFF343B4A),
)
