package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.playlistLink
import dev.kipmusic.core.timeText
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.Found
import dev.kipmusic.data.FoundList
import dev.kipmusic.device.Finding

/** What a link holds. The songs wanted are chosen here, a podcast is taken as a whole. */
@Composable
fun FoundScreen(now: Finding, onAgain: () -> Unit, onSongs: (Finding.Ready, List<Found>, download: Boolean) -> Unit, onPodcast: (FoundList) -> Unit, onBack: () -> Unit, podcast: Boolean = false) {
    when (now) {
        is Finding.Ready -> Ready(now, onSongs, onPodcast, onBack, podcast)
        is Finding.Failed -> Told(stringResource(R.string.list_failed), stringResource(reasonText(now.reason)), onBack, onAgain)
        else -> Told(stringResource(R.string.list_looking), stringResource(R.string.list_looking_text), onBack)
    }
}

private fun reasonText(reason: DownloadError) = when (reason) {
    DownloadError.Connection -> R.string.list_connection
    DownloadError.Gone -> R.string.list_gone
    DownloadError.Outdated -> R.string.list_outdated
    else -> R.string.list_none
}

@Composable
private fun Told(title: String, text: String, onBack: () -> Unit, onAgain: (() -> Unit)? = null) = Column(Modifier.fillMaxSize().ground().padding(horizontal = 14.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp)) {
    Title(title, onBack, 28.sp)
    KipText(text, 17.sp, maxLines = 6, color = Kip.OnGround, modifier = Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite })
    if (onAgain != null) BigPill(stringResource(R.string.try_again), onAgain)
}

@Composable
private fun Ready(now: Finding.Ready, onSongs: (Finding.Ready, List<Found>, Boolean) -> Unit, onPodcast: (FoundList) -> Unit, onBack: () -> Unit, podcast: Boolean) {
    val list = now.list
    val video = playlistLink(list.url) != null
    // A playlist can hold songs or talks, only the user knows.
    var asPodcast by rememberSaveable { mutableStateOf(!video || podcast) }
    var left by remember(list) { mutableStateOf(emptySet<String>()) }
    val chosen = list.entries.filter { it.url !in left }
    val fmt = LocalFmt.current
    Column(Modifier.fillMaxSize().ground().padding(top = 12.dp)) {
        Column(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(10.dp)) {
            Title(list.title, onBack, 26.sp)
            val count = if (list.entries.isEmpty()) "" else if (now.album != null) counted(R.plurals.list_new_songs, list.entries.size) else counted(if (asPodcast) R.plurals.n_episodes else R.plurals.n_songs, list.entries.size)
            val picked = if (asPodcast || list.entries.isEmpty()) "" else counted(R.plurals.n_selected, chosen.size)
            KipText(listOf(list.author, count, picked).filter { it.isNotEmpty() }.joinToString(), 15.sp, color = Kip.OnGround, maxLines = 2, modifier = Modifier.padding(horizontal = 4.dp))
            if (video && now.album == null) Segments(listOf(false to stringResource(R.string.music), true to stringResource(R.string.podcast)), asPodcast, { asPodcast = it })
        }
        if (list.entries.isEmpty()) Hint(stringResource(R.string.list_nothing_new), Modifier.padding(14.dp).weight(1f))
        else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)) {
            if (!asPodcast && list.entries.size > 1) item {
                TextKey(stringResource(if (left.isEmpty()) R.string.select_none else R.string.select_all), { left = if (left.isEmpty()) list.entries.mapTo(HashSet()) { it.url } else emptySet() }, Modifier.padding(start = 4.dp))
            }
            items(list.entries) { one ->
                val on = one.url !in left
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(RoundedCornerShape(18.dp))
                        .then(if (asPodcast) Modifier else Modifier.clickable(role = Role.Checkbox) { left = if (on) left + one.url else left - one.url }.semantics { toggleableState = ToggleableState(on) })
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                ) {
                    if (!asPodcast) Box(Modifier.size(28.dp).clip(CircleShape).background(if (on) Kip.Accent else Kip.Card3), Alignment.Center) {
                        if (on) Glyph(KipIcons.Check, 18.dp, readableOn(Kip.Accent))
                    }
                    Column(Modifier.weight(1f)) {
                        KipText(one.title, 17.sp, 600, if (asPodcast || on) Color.White else Kip.Dim, maxLines = if (asPodcast) 2 else 1)
                        val under = if (one.published != null) fmt.dayAt(one.published) else one.artist.takeIf { it != list.author }.orEmpty()
                        if (under.isNotEmpty()) KipText(under, 14.sp, color = Kip.Dim)
                    }
                    if (one.durationSec > 0) KipText(timeText(one.durationSec), 14.sp)
                }
            }
        }
        if (list.entries.isNotEmpty()) Column(Modifier.padding(horizontal = 14.dp).padding(top = 8.dp, bottom = 10.dp), Arrangement.spacedBy(8.dp)) {
            if (asPodcast) BigPill(stringResource(R.string.add_podcast), { onPodcast(list) }, icon = KipIcons.Plus)
            else {
                val any = chosen.isNotEmpty()
                Heading(stringResource(R.string.add_how))
                WayKey(KipIcons.Save, stringResource(R.string.to_phone), stringResource(R.string.to_phone_text), if (any) Kip.Accent else Kip.Off) { if (any) onSongs(now, chosen, true) }
                WayKey(KipIcons.Cloud, stringResource(R.string.add_stream), stringResource(R.string.add_stream_text), Kip.Card2) { if (any) onSongs(now, chosen, false) }
            }
        }
    }
}

/** A big key that says what comes of it. */
@Composable
private fun WayKey(icon: ImageVector, title: String, text: String, background: Color, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(26.dp)).background(background).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 9.dp),
    Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
) {
    val ink = readableOn(background)
    Glyph(icon, 26.dp, ink)
    Column(Modifier.weight(1f)) {
        KipText(title, 18.sp, 700, ink)
        KipText(text, 14.sp, 500, ink, maxLines = 2)
    }
}
