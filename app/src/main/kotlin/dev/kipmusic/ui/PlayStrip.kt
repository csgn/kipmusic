package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.data.Song
import dev.kipmusic.data.online
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.UpdateNow
import dev.kipmusic.device.UpdateStage
import dev.kipmusic.ui.scene.Part

/** What a touch does while no song is known. */
class PlayOffer(val title: String, val text: String, val act: () -> Unit) {
    val label get() = "$title, $text"
}

/** All [songs] in any order. `null` without a song. */
@Composable
fun startOffer(songs: Int, onStart: () -> Unit): PlayOffer? =
    if (songs == 0) null else PlayOffer(stringResource(R.string.start_music), counted(R.plurals.n_shuffled, songs), onStart)

/** A shuffled list begins anywhere, at best with a song that needs no internet. */
fun firstSong(songs: List<Song>): Long? = songs.filter { !it.online }.ifEmpty { songs }.randomOrNull()?.id

/** The player and the step of an [update] on every page, right over the menus. Both share one card. */
@Composable
fun AboveMenus(player: PlayerUi, offer: PlayOffer?, update: UpdateNow?, commands: PlayerCommands, onOpen: () -> Unit, onUpdate: () -> Unit) {
    val song = player.song
    if (song == null && offer == null) {
        if (update != null) UpdateStrip(update, onUpdate)
        return
    }
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp).fillMaxWidth().tip(Tip.Mini).then(if (song != null) Modifier.pulledUp(onOpen) else Modifier).clip(RoundedCornerShape(24.dp)).background(Kip.Card2)) {
        if (update != null) UpdateLine(update, onUpdate)
        val part = if (song == null || player.durationMs <= 0) 0f else (player.positionMs.toFloat() / player.durationMs).coerceIn(0f, 1f)
        val (gone, left) = Kip.Accent to Kip.Card3
        Row(
            Modifier.fillMaxWidth().heightIn(min = 62.dp).drawWithContent {
                drawContent()
                if (song != null) {
                    val line = 3.dp.toPx()
                    val at = Offset(0f, size.height - line)
                    drawRect(left, at, Size(size.width, line))
                    drawRect(gone, at, Size(size.width * part, line))
                }
            }.padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val open = if (song == null) offer!!.act else onOpen
            val label = if (song == null) offer!!.label else stringResource(R.string.open_player, song.title)
            Row(
                Modifier.weight(1f).heightIn(min = 62.dp).clickable(onClick = open).clearAndSetSemantics {
                    contentDescription = label
                    role = Role.Button
                    onClick { open(); true }
                }.padding(horizontal = 9.dp),
                Arrangement.spacedBy(11.dp), Alignment.CenterVertically,
            ) {
                val cover = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                if (song != null) SongCover(song.id, song.coverFile, cover) else Part(LocalScene.current, "app-player", 84f, cover)
                Column(Modifier.weight(1f)) {
                    SongTitle(song?.title ?: offer!!.title, 17.sp)
                    val under = player.under() ?: offer!!.text
                    if (under.isNotEmpty()) KipText(under, 14.sp, color = Kip.Dim)
                }
                if (song == null) Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White), Alignment.Center) { Glyph(KipIcons.Play, 22.dp, Color.Black) }
            }
            if (song != null) {
                IconKey(
                    if (player.playing) KipIcons.Pause else KipIcons.Play, stringResource(if (player.playing) R.string.pause_music else R.string.play_music),
                    commands::toggle, Modifier.size(48.dp), Color.Black, 22.dp, Color.White,
                )
                IconKey(KipIcons.Next, stringResource(R.string.next_song), commands::next, Modifier.size(48.dp), iconSize = 22.dp)
            }
        }
    }
}

/** The step of the update as the first line of the card. Its ground fills up while it loads. */
@Composable
private fun UpdateLine(now: UpdateNow, onOpen: () -> Unit) {
    val loading = now.stage == UpdateStage.Loading
    val (ground, done) = Kip.Card3 to Kip.Accent.copy(alpha = .3f)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onOpen)
            .drawBehind {
                drawRect(ground)
                if (loading) drawRect(done, size = Size(size.width * now.part, size.height))
            }.padding(horizontal = 16.dp, vertical = 6.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        KipText(if (now.stage == UpdateStage.NoSpace) stringResource(R.string.update_no_space) else now.title(), 15.sp, 600, maxLines = 2, modifier = Modifier.weight(1f))
        if (loading) KipText("${(now.part * 100).toInt()}%", 15.sp, 700) else Glyph(KipIcons.Forward, 20.dp)
    }
}
