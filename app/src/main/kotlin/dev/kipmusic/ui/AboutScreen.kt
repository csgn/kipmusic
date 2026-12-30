package dev.kipmusic.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R

/** A part made by others: what it does here, its licence and its page. */
private enum class OpenPart(val title: String, @StringRes val use: Int, val licence: String, val page: String) {
    Kotlin("Kotlin", R.string.use_language, "Apache 2.0", "https://github.com/JetBrains/kotlin"),
    Compose("Jetpack Compose", R.string.use_screens, "Apache 2.0", "https://github.com/androidx/androidx"),
    Media3("Media3 ExoPlayer", R.string.use_player, "Apache 2.0", "https://github.com/androidx/media"),
    Filament("Filament", R.string.use_figure, "Apache 2.0", "https://github.com/google/filament"),
    CameraX("CameraX", R.string.use_camera, "Apache 2.0", "https://github.com/androidx/androidx"),
    Room("Room, DataStore", R.string.use_records, "Apache 2.0", "https://github.com/androidx/androidx"),
    Coil("Coil", R.string.use_pictures, "Apache 2.0", "https://github.com/coil-kt/coil"),
    Downloader("youtubedl-android", R.string.use_download, "GPL 3.0", "https://github.com/JunkFood02/youtubedl-android"),
    YtDlp("yt-dlp", R.string.use_download, "Unlicense", "https://github.com/yt-dlp/yt-dlp"),
    Python("Python", R.string.use_download, "PSF", "https://github.com/python/cpython"),
    QuickJs("QuickJS", R.string.use_download, "MIT", "https://github.com/bellard/quickjs"),
    Geist("Geist", R.string.use_font, "SIL OFL 1.1", "https://github.com/vercel/geist-font"),
    MapLibre("MapLibre Native", R.string.use_map, "BSD 2-Clause", "https://github.com/maplibre/maplibre-native"),
    OpenFreeMap("OpenFreeMap, OpenMapTiles, OpenStreetMap", R.string.use_map_data, "ODbL, CC BY 4.0", "https://openfreemap.org"),
    Streets("OSRM, FOSSGIS", R.string.use_streets, "BSD 2-Clause, ODbL", "https://routing.openstreetmap.de/about.html"),
    FixMap("OpenStreetMap", R.string.use_mistake, "ODbL", "https://www.openstreetmap.org/fixthemap"),
    OpenMeteo("Open-Meteo", R.string.use_weather, "CC BY 4.0", "https://open-meteo.com"),
}

private val Steps = listOf(
    R.string.music to R.string.about_how_music, R.string.run to R.string.about_how_run, R.string.headset_keys to R.string.about_how_headset,
    R.string.water to R.string.about_how_water, R.string.character to R.string.about_how_character, R.string.backup to R.string.about_how_backup,
)

/** What the app is for, how it is used, who made it and what it is made of. */
@Composable
fun AboutScreen() {
    val links = LocalUriHandler.current
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    // A phone without a browser cannot open the page. Nothing else depends on it.
    fun open(page: String) { runCatching { links.openUri(page) } }
    Page {
        Title(stringResource(R.string.about))
        Heading(stringResource(R.string.about_what))
        Block { KipText(stringResource(R.string.about_what_text), 16.sp, maxLines = 12) }
        Heading(stringResource(R.string.about_how), Modifier.padding(top = 12.dp))
        for ((title, text) in Steps) Block {
            KipText(stringResource(title), 17.sp, 600)
            KipText(stringResource(text), 15.sp, color = Kip.Dim, maxLines = 8)
        }
        Heading(stringResource(R.string.about_developer), Modifier.padding(top = 12.dp))
        LinkRow("csgn", "github.com/csgn", { open("https://github.com/csgn") })
        Heading(stringResource(R.string.about_open), Modifier.padding(top = 12.dp))
        for (tool in OpenPart.entries) LinkRow(tool.title, "${stringResource(tool.use)}, ${tool.licence}", { open(tool.page) })
        Hint("kipmusic, ${stringResource(R.string.about_version, version)}", Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Block(content: @Composable () -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Kip.Card2).padding(horizontal = 18.dp, vertical = 14.dp),
    Arrangement.spacedBy(4.dp),
) { content() }
