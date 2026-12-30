package dev.kipmusic.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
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
                    release != null -> stringResource(R.string.update_ready, release.version)
                    now.stage == UpdateStage.Checking -> stringResource(R.string.update_checking)
                    now.stage == UpdateStage.Current -> stringResource(R.string.update_current)
                    now.stage == UpdateStage.Offline -> stringResource(R.string.update_offline)
                    else -> "kipmusic"
                }, 22.sp, 700, maxLines = 3, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            KipText(stringResource(R.string.update_installed, version), 15.sp, color = Kip.Dim, maxLines = 2)
            if (release != null) {
                fun mb(bytes: Long) = String.format(fmt.locale, "%d", (bytes + 500_000) / 1_000_000)
                if (now.stage == UpdateStage.Loading) Bar(now.loaded / release.bytes.toFloat())
                KipText(
                    when (now.stage) {
                        UpdateStage.Loading -> stringResource(R.string.update_loading, mb(now.loaded), mb(release.bytes))
                        UpdateStage.Installing -> stringResource(R.string.update_installing)
                        UpdateStage.Asking -> stringResource(R.string.update_asking)
                        UpdateStage.Broken -> stringResource(R.string.update_broken)
                        UpdateStage.NoSpace -> stringResource(R.string.update_no_space)
                        UpdateStage.Refused -> stringResource(R.string.update_refused)
                        else -> stringResource(if (busy) R.string.update_busy else R.string.update_closes)
                    }, 16.sp, maxLines = 8, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (!now.stage.working && !busy) BigPill(stringResource(R.string.update_install), onInstall)
            } else if (now.stage != UpdateStage.Checking) BigPill(stringResource(R.string.update_check), onCheck, background = Kip.Card3)
        }
        ToggleRow(stringResource(R.string.update_tell), stringResource(R.string.update_tell_sub), fmt.settings.updates) { on -> change { it.copy(updates = on) } }
        // A phone without a browser cannot open the page. Nothing else depends on it.
        LinkRow(stringResource(R.string.update_page), "github.com/csgn/kipmusic", { runCatching { links.openUri(release?.page ?: RELEASES) } })
    }
}
