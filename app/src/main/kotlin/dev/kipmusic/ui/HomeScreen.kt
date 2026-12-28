package dev.kipmusic.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import dev.kipmusic.ui.scene.SelfieView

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
}

/** Weather text: `18° Clear`. `null` when unknown. */
@Composable
fun skyText(sky: Sky?): String? = sky?.let { "${LocalFmt.current.units.temperature(it.tempC)} ${LocalFmt.current.weather(it.weather)}" }

/** [onOpen] gets the screen to open and the point it grows from. */
@Composable
fun HomeScreen(
    streak: Int, sky: Sky?, run: RunNow?, weekReady: Boolean, player: PlayerUi, onOpen: (Screen, Offset?) -> Unit, onToggle: () -> Unit,
) {
    val fmt = LocalFmt.current
    val scene = LocalScene.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.padding(horizontal = 4.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val clock = fmt.clock(fmt.now)
                KipText(clock, if (clock.length > 5) 46.sp else 66.sp, 700, modifier = Modifier.weight(1f, false))
                val label = "${stringResource(R.string.awards)}: ${stringResource(R.string.streak_n, streak)}"
                Row(
                    Modifier.heightIn(min = 44.dp).key(label, background = Kip.Card2) { onOpen(Screen.Medals, null) }.padding(horizontal = 14.dp),
                    Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
                ) {
                    Glyph(KipIcons.Bolt, 18.dp, YellowBright)
                    KipText(streak.toString(), 20.sp, 700)
                }
            }
            KipText(listOfNotNull(fmt.longDay(fmt.today), skyText(sky)).joinToString(), 17.sp, 500, maxLines = 2)
        }
        when {
            run != null -> Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).key(background = Kip.Accent) { onOpen(Screen.Run, null) }.padding(horizontal = 20.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
            ) {
                val ink = readableOn(Kip.Accent)
                KipText(stringResource(R.string.back_to_run), 19.sp, 700, ink, modifier = Modifier.weight(1f))
                KipText("${fmt.units.distance(run.meters)} ${fmt.units.distanceName}", 19.sp, 700, ink)
                KipText(timeText(run.activeSec), 19.sp, 700, ink)
            }
            weekReady -> MedalRow(stringResource(R.string.recap_ready), YellowBright) { onOpen(Screen.WeekStory, null) }
        }
        Row(Modifier.fillMaxWidth().height(132.dp), Arrangement.spacedBy(12.dp)) {
            val character = stringResource(R.string.character)
            SelfieView(
                scene, .84f, -66f, -22f, 151f,
                Modifier.weight(1f).fillMaxSize().cached().key(character, RoundedCornerShape(26.dp)) { onOpen(Screen.Wardrobe, null) },
            )
            NowCard(player, Modifier.weight(1f).fillMaxSize(), { onOpen(if (player.song == null) Screen.Library else Screen.Player, null) }, onToggle)
        }
        // The return key takes room during a run, the icons move up to stay whole.
        Column(Modifier.padding(top = if (run != null) 4.dp else 36.dp), Arrangement.spacedBy(10.dp)) {
            App.entries.chunked(4).forEach { line ->
                Row(Modifier.fillMaxWidth()) {
                    line.forEach { app -> AppIcon(app, Modifier.weight(1f)) { onOpen(app.screen, it) } }
                    repeat(4 - line.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

val YellowBright = Color(0xFFFFD23F)

@Composable
fun MedalRow(text: String, color: Color, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).key(background = Kip.Card2, onClick = onClick).padding(start = 12.dp, end = 16.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Box(Modifier.size(34.dp).clip(CircleShape).background(color), Alignment.Center) { Glyph(KipIcons.Medal, 22.dp, Color.Black) }
    KipText(text, 17.sp, 700, maxLines = 2, modifier = Modifier.weight(1f))
    Glyph(KipIcons.Forward, 24.dp)
}

@Composable
private fun NowCard(player: PlayerUi, modifier: Modifier, onOpen: () -> Unit, onToggle: () -> Unit) {
    val song = player.song
    val label = if (song == null) stringResource(R.string.add_music) else stringResource(R.string.open_player, song.title)
    Box(modifier.clip(RoundedCornerShape(26.dp)).background(Kip.Card2)) {
        Column(
            Modifier.fillMaxSize().clickable(onClick = onOpen).clearAndSetSemantics {
                contentDescription = label; role = Role.Button; onClick { onOpen(); true }
            },
        ) {
            if (song != null) SongCover(song.id, song.coverFile, Modifier.fillMaxWidth().weight(1f))
            else Part(LocalScene.current, "app-player", 84f, Modifier.fillMaxWidth().weight(1f))
            Column(Modifier.height(58.dp).padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.Center) {
                KipText(song?.title ?: stringResource(R.string.no_music), 16.sp, 700)
                KipText(song?.artist ?: stringResource(R.string.add_music), 13.sp, color = Kip.Dim)
            }
        }
        if (song != null) IconKey(
            if (player.playing) KipIcons.Pause else KipIcons.Play,
            stringResource(if (player.playing) R.string.pause_music else R.string.play_music), onToggle,
            Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = 22.dp).size(46.dp), readableOn(Kip.Accent), 22.dp, Kip.Accent,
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
    "app-character" to Color(0xFFF28AB2), "app-settings" to Color(0xFF5B616C),
)
