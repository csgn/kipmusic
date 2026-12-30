package dev.kipmusic.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.playlistLink
import dev.kipmusic.core.webLink
import dev.kipmusic.core.youtubeLink

/** What a link is asked for. The words between two stars of [step] name a key of the other app. */
enum class LinkKind(
    @StringRes val title: Int, @StringRes val text: Int, @StringRes val step: Int, val hint: String, @StringRes val open: Int, @StringRes val shorter: Int, @StringRes val wrong: Int,
) {
    List(R.string.playlist, R.string.playlist_sub, R.string.step_list, "https://music.youtube.com/…", R.string.open_list, R.string.shorter_list, R.string.no_list_link),
    Song(R.string.one_song, R.string.one_song_sub, R.string.step_song, "https://youtu.be/…", R.string.download, R.string.shorter_song, R.string.no_song_link),
    Podcast(R.string.podcast, R.string.add_feed_sub, R.string.step_podcast, "https://…", R.string.open_podcast, R.string.shorter_podcast, R.string.no_list_link),
}

/** Tells how to get a link and takes it. [shared] came from another app, [copied] gives what the phone holds. */
@Composable
fun LinkScreen(kind: LinkKind, shared: String, copied: () -> String?, onDownload: (String) -> Unit, onFind: (String) -> Unit, onBack: () -> Unit) {
    val song = kind == LinkKind.Song
    fun read(text: String) = if (song) youtubeLink(text) else playlistLink(text) ?: webLink(text)
    var link by rememberSaveable(shared) { mutableStateOf(shared) }
    var said by rememberSaveable(shared) { mutableStateOf(kind.wrong.takeIf { shared.isNotBlank() && read(shared) == null }) }
    fun open() {
        val url = read(link)
        said = kind.wrong.takeIf { url == null && link.isNotBlank() }
        if (url != null) if (song) onDownload(url) else onFind(url)
    }
    Page(gap = 12.dp) {
        Title(stringResource(kind.title), onBack, 32.sp)
        KipText(stringResource(kind.text), 15.sp, color = Kip.OnGround, maxLines = 2, modifier = Modifier.padding(horizontal = 4.dp))
        Card(gap = 12.dp) {
            listOf(kind.step, R.string.step_copy, R.string.step_paste).forEachIndexed { i, step -> Step(i + 1, stringResource(step)) }
        }
        Field(link, { link = it; said = null }, stringResource(R.string.youtube_link), Modifier.fillMaxWidth(), kind.hint, onDone = ::open)
        said?.let { KipText(stringResource(it), 15.sp, 600, Kip.Error, 3, Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }) }
        BigPill(stringResource(R.string.paste_link), {
            val text = copied()?.trim().orEmpty()
            if (text.isNotEmpty()) link = text
            said = if (text.isEmpty()) R.string.nothing_copied else kind.wrong.takeIf { read(text) == null }
        }, background = Kip.Card2, height = 54.dp, icon = KipIcons.Copy)
        BigPill(stringResource(kind.open), ::open, background = if (link.isBlank()) Kip.Off else Kip.Accent)
        // The link of a song inside a playlist names both.
        val whole = playlistLink(link)
        if (song && whole != null) BigPill(stringResource(R.string.whole_list), { onFind(whole) }, background = Kip.Card2, height = 54.dp, icon = KipIcons.Playlist)
        Card {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Glyph(KipIcons.Share, 24.dp, Kip.Accent)
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                    KipText(stringResource(R.string.shorter_way), 16.sp, 700, maxLines = 2)
                    KipText(stringResource(kind.shorter), 15.sp, maxLines = 5)
                }
            }
        }
        if (kind == LinkKind.List) KipText(stringResource(R.string.list_private), 14.sp, color = Kip.OnGround, maxLines = 4, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun Step(number: Int, text: String) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Box(Modifier.size(32.dp).clip(CircleShape).background(Kip.Accent), Alignment.Center) { KipText("$number", 16.sp, 700, readableOn(Kip.Accent)) }
    val styled = buildAnnotatedString {
        text.split('*').forEachIndexed { i, part -> if (i % 2 == 0) append(part) else withStyle(SpanStyle(fontWeight = FontWeight(700))) { append(part) } }
    }
    BasicText(styled, Modifier.weight(1f), TextStyle(Color.White, 16.sp, FontWeight(400), fontFamily = Geist))
}
