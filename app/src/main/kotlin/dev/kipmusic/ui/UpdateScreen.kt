package dev.kipmusic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.data.Settings
import dev.kipmusic.device.RELEASES
import dev.kipmusic.device.UpdateNow
import dev.kipmusic.device.UpdateStage
import dev.kipmusic.device.megabytes

/** The installed version and the next one. While the runner is [busy] nothing is installed. */
@Composable
fun UpdateScreen(version: String, now: UpdateNow, busy: Boolean, change: ((Settings) -> Settings) -> Unit, onCheck: () -> Unit, onInstall: () -> Unit) {
    val fmt = LocalFmt.current
    val links = LocalUriHandler.current
    val release = now.release
    Page {
        Title(stringResource(R.string.update))
        Card(gap = 12.dp) {
            KipText(
                when {
                    release != null -> now.title()
                    now.stage == UpdateStage.Checking -> stringResource(R.string.update_checking)
                    now.stage == UpdateStage.Current -> stringResource(R.string.update_current)
                    now.stage == UpdateStage.Offline -> stringResource(R.string.update_offline)
                    else -> "kipmusic"
                }, 22.sp, 700, maxLines = 3, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            KipText(stringResource(R.string.update_installed, version), 15.sp, color = Kip.Dim, maxLines = 2)
            if (release != null) {
                if (now.stage == UpdateStage.Loading) Bar(now.part)
                KipText(
                    when (now.stage) {
                        UpdateStage.Loading -> stringResource(R.string.update_megabytes, megabytes(now.loaded, fmt.locale), megabytes(release.bytes, fmt.locale))
                        UpdateStage.Installing -> stringResource(R.string.update_installing)
                        UpdateStage.Asking -> stringResource(R.string.update_asking)
                        UpdateStage.Broken -> stringResource(R.string.update_broken)
                        UpdateStage.NoSpace -> stringResource(R.string.update_no_space)
                        UpdateStage.Refused -> stringResource(R.string.update_refused)
                        else -> stringResource(if (busy) R.string.update_busy else R.string.update_closes)
                    }, 16.sp, maxLines = 8, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (now.stage == UpdateStage.Loading) KipText(stringResource(R.string.update_background), 15.sp, color = Kip.Dim, maxLines = 3)
                if (!now.stage.working && !busy) BigPill(stringResource(if (now.stage == UpdateStage.Loaded || now.stage == UpdateStage.Asking) R.string.update_put else R.string.update_install), onInstall)
            } else if (now.stage != UpdateStage.Checking) BigPill(stringResource(R.string.update_check), onCheck, background = Kip.Card3)
        }
        ToggleRow(stringResource(R.string.update_tell), stringResource(R.string.update_tell_sub), fmt.settings.updates) { on -> change { it.copy(updates = on) } }
        // A phone without a browser cannot open the page. Nothing else depends on it.
        LinkRow(stringResource(R.string.update_page), "github.com/csgn/kipmusic", { runCatching { links.openUri(release?.page ?: RELEASES) } })
    }
}

@Composable
internal fun UpdateNow.title(): String {
    val version = release?.version.orEmpty()
    return when (stage) {
        UpdateStage.Loading -> stringResource(R.string.update_coming, version)
        UpdateStage.Loaded, UpdateStage.Asking -> stringResource(R.string.update_loaded, version)
        UpdateStage.Installing -> stringResource(R.string.update_installing)
        UpdateStage.Broken -> stringResource(R.string.update_stopped, version)
        else -> stringResource(R.string.update_ready, version)
    }
}

/** The step of the update on every other page, right above the menus. */
@Composable
fun UpdateStrip(now: UpdateNow, onOpen: () -> Unit) = Column(
    Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp).fillMaxWidth().heightIn(min = 56.dp).key(null, RoundedCornerShape(22.dp), Kip.Card2, onOpen).padding(horizontal = 18.dp, vertical = 9.dp),
    Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
) {
    val loading = now.stage == UpdateStage.Loading
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            KipText(now.title(), 16.sp, 600, maxLines = 2)
            val step = when (now.stage) {
                UpdateStage.Loaded -> R.string.update_loaded_note
                UpdateStage.Asking -> R.string.update_confirm
                UpdateStage.Broken -> R.string.update_stopped_note
                UpdateStage.NoSpace -> R.string.update_no_space
                else -> null
            }
            if (step != null) KipText(stringResource(step), 14.sp, color = Kip.Dim, maxLines = 2)
        }
        if (loading) KipText("${(now.part * 100).toInt()}%", 15.sp, 700) else Glyph(KipIcons.Forward, 24.dp)
    }
    if (loading) Bar(now.part)
}
