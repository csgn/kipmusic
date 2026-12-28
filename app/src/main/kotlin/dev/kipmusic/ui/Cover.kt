package dev.kipmusic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.hypot
import kotlin.math.sin

const val COVERS_DIR = "covers"

/** Cover from the file. Without one, or if it cannot be opened, the drawing below shows. */
@Composable
fun SongCover(songId: Long, coverFile: String?, modifier: Modifier = Modifier) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize().clipToBounds()) { drawCover(songId) }
        if (coverFile != null) {
            AsyncImage(
                model = File(File(LocalContext.current.filesDir, COVERS_DIR), coverFile),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

private val CoverColors = listOf(
    Color(0xFF1D3B73) to Color(0xFFFFD9C2),
    Color(0xFF8C3F2B) to Color(0xFFFFD98A),
    Color(0xFF472A75) to Color(0xFFFFB3A7),
    Color(0xFF175C55) to Color(0xFFF4E7A1),
    Color(0xFF6B2146) to Color(0xFFFFC46B),
)
private val CoverDark = Color(0xFF10131A)

/** Any [id] works: a song of another app has a negative one. */
private fun DrawScope.drawCover(id: Long) {
    val (base, disc) = CoverColors[id.mod(5)]
    val turn = id.mod(9)
    val angle = Math.toRadians(turn * 40.0)
    val direction = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
    val half = (abs(size.width * direction.x) + abs(size.height * direction.y)) / 2
    drawRect(
        Brush.linearGradient(
            0f to base, 0.62f to base, 0.62f to CoverDark, 1f to CoverDark,
            start = center - direction * half,
            end = center + direction * half,
        ),
    )
    val at = Offset(size.width * (22 + id * 37 % 56) / 100f, size.height * (26 + id * 23 % 44) / 100f)
    val farthest = hypot(max(at.x, size.width - at.x), max(at.y, size.height - at.y))
    drawCircle(disc, farthest * 0.245f, at)
}
