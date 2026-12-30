package dev.kipmusic.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.COLLAGE_PHOTOS
import dev.kipmusic.core.CollageShape
import dev.kipmusic.core.CollageStyle
import dev.kipmusic.core.collageCells
import dev.kipmusic.core.cropOf
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Media
import dev.kipmusic.data.Run
import dev.kipmusic.ui.scene.SceneState
import dev.kipmusic.ui.scene.behindSelfie
import dev.kipmusic.ui.scene.portrait
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** What the picture can tell about the run. */
private enum class Told(@StringRes val label: Int) {
    Distance(R.string.distance), Time(R.string.time), Rate(R.string.pace), Calories(R.string.calories), Date(R.string.date), Weather(R.string.weather), Route(R.string.route),
}

private val Papers = listOf(Color.Black, Color.White, Color(0xFF6E97FF), Color(0xFFFF7A59), YellowBright, Color(0xFF1D3B73))

/** Everything the drawing needs, already in the user's language and units. */
private class Poster(
    val shape: CollageShape, val style: CollageStyle, val paper: Color, val title: String, val line: String, val distance: String, val unit: String,
    val stats: List<Pair<String, String>>, val route: List<Pair<Float, Float>>, val photos: List<Long>,
)

private const val EDGE = 48f
private const val GAP = 14f
private const val WIDE = 1080f

/** The size of the photo area at the top of [page], in units of a picture 1080 wide. */
private class Plan(val title: TextLayoutResult?, val line: TextLayoutResult?, val distance: TextLayoutResult?, val unit: TextLayoutResult?, val stats: List<Pair<TextLayoutResult, TextLayoutResult>>, page: Poster) {
    private val stat = stats.maxOfOrNull { it.first.size.height + it.second.size.height } ?: 0
    private val words = listOf(title?.size?.height ?: 0, line?.size?.height ?: 0, distance?.size?.height ?: 0, stat).filter { it > 0 }
    val photos = Rect(EDGE, EDGE, WIDE - EDGE, page.shape.height - EDGE - words.sum() - GAP * words.size - if (words.isEmpty()) 0f else GAP)
}

private fun TextMeasurer.plan(page: Poster): Plan {
    val ink = readableOn(page.paper)
    fun text(text: String, size: Int, weight: Int, width: Float = WIDE - 2 * EDGE) = if (text.isBlank()) null else measure(
        text, TextStyle(ink, size.sp, FontWeight(weight), fontFamily = Geist), TextOverflow.Ellipsis, maxLines = 1,
        // One unit of the drawing is one pixel, whatever the phone's own text size is.
        constraints = Constraints(maxWidth = width.toInt().coerceAtLeast(1)), density = Density(1f), layoutDirection = LayoutDirection.Ltr,
    )
    val each = (WIDE - 2 * EDGE) / page.stats.size.coerceAtLeast(1) - GAP
    return Plan(
        text(page.title, 60, 700), text(page.line, 36, 500), text(page.distance, 168, 700), text(page.unit, 64, 700),
        page.stats.map { (value, name) -> text(value, 58, 700, each)!! to text(name, 32, 500, each)!! }, page,
    )
}

/** Draws [block] in units of a picture 1080 wide, so the preview and the shared picture are the same. */
private inline fun DrawScope.inUnits(height: Int, block: DrawScope.() -> Unit) = scale(size.width / WIDE, Offset.Zero) {
    val real = drawContext.size
    drawContext.size = Size(WIDE, height.toFloat())
    try { block() } finally { drawContext.size = real }
}

private fun DrawScope.collage(page: Poster, plan: Plan, images: Map<Long, ImageBitmap>, pans: Map<Long, Offset>, scene: SceneState, portrait: ImageBitmap?) = inUnits(page.shape.height) {
    val ink = readableOn(page.paper)
    drawRect(page.paper)
    val area = plan.photos
    fun frame(at: Rect, draw: DrawScope.() -> Unit) {
        val hole = Path().apply { addRoundRect(RoundRect(at, CornerRadius(36f))) }
        clipPath(hole) { inset(at.left, at.top, WIDE - at.right, size.height - at.bottom) { draw() } }
    }
    if (page.photos.isEmpty()) frame(area) {
        behindSelfie(scene, 1.12f, -30f, -52f)
        if (portrait != null) drawImage(portrait, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
    }
    page.photos.zip(collageCells(page.photos.size, page.style)).forEach { (id, cell) ->
        val at = cell.on(area)
        val image = images[id]
        if (image == null) frame(at) { drawRect(ink.copy(alpha = .15f)) } else frame(at) {
            val pan = pans[id] ?: Offset.Zero
            val crop = cropOf(image.width, image.height, at.width / at.height, pan.x, pan.y)
            drawImage(
                image, IntOffset((crop.x * image.width).toInt(), (crop.y * image.height).toInt()), IntSize((crop.w * image.width).toInt().coerceAtLeast(1), (crop.h * image.height).toInt().coerceAtLeast(1)),
                IntOffset.Zero, IntSize(at.width.toInt() + 1, at.height.toInt() + 1),
            )
        }
    }
    var y = area.bottom + GAP
    fun put(text: TextLayoutResult?) { if (text != null) { drawText(text, topLeft = Offset(EDGE, y)); y += text.size.height + GAP } }
    put(plan.title)
    put(plan.line)
    val above = y
    plan.distance?.let { number ->
        drawText(number, topLeft = Offset(EDGE, y))
        plan.unit?.let { drawText(it, topLeft = Offset(EDGE + number.size.width + 18f, y + number.firstBaseline - it.firstBaseline)) }
        y += number.size.height + GAP
    }
    plan.stats.forEachIndexed { i, (value, name) ->
        val x = EDGE + i * (WIDE - 2 * EDGE) / plan.stats.size
        drawText(value, topLeft = Offset(x, y))
        drawText(name, topLeft = Offset(x, y + value.size.height), alpha = .7f)
    }
    if (page.route.isNotEmpty()) {
        // Beside the distance, or in the corner of the photos when there is none.
        val box = if (plan.distance != null) Rect(Offset(WIDE - EDGE - 190f, above + 8f), Size(190f, 190f)) else Rect(Offset(area.right - 230f, area.bottom - 230f), Size(190f, 190f))
        val line = Path()
        page.route.forEachIndexed { i, (x, y) -> Offset(box.left + x * box.width, box.top + y * box.height).let { if (i == 0) line.moveTo(it.x, it.y) else line.lineTo(it.x, it.y) } }
        drawPath(line, if (plan.distance != null) ink else Color.White, style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun dev.kipmusic.core.Cell.on(area: Rect): Rect {
    val left = area.left + x * area.width + if (x > 0) GAP / 2 else 0f
    val top = area.top + y * area.height + if (y > 0) GAP / 2 else 0f
    val right = area.left + (x + w) * area.width - if (x + w < .999f) GAP / 2 else 0f
    val bottom = area.top + (y + h) * area.height - if (y + h < .999f) GAP / 2 else 0f
    return Rect(left, top, right, bottom)
}

/** A photo upright and small enough for the collage. `null` when the file cannot be read. */
private suspend fun photo(file: File): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize((minOf(info.size.width, info.size.height) / 1080).coerceAtLeast(1))
        }.asImageBitmap()
    }.getOrNull()
}

/** The user builds a picture of the run from its photos and measures, then shares it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollageScreen(run: Run, photos: List<Media>, route: List<Pair<Float, Float>>, onShare: (Bitmap) -> Unit, onBack: () -> Unit) {
    val fmt = LocalFmt.current
    val scene = LocalScene.current
    val dir = File(LocalContext.current.filesDir, "media")
    var shape by rememberSaveable { mutableStateOf(CollageShape.Post) }
    var style by rememberSaveable { mutableStateOf(CollageStyle.Lead) }
    var paper by rememberSaveable { mutableIntStateOf(0) }
    val name = runTitle(run)
    var title by rememberSaveable { mutableStateOf(name) }
    var place by rememberSaveable { mutableStateOf(run.zoneId.substringAfterLast('/').replace('_', ' ')) }
    // The line of the run can show where someone lives, so it is only drawn when asked for.
    var told by rememberSaveable { mutableStateOf(Told.entries.filter { it != Told.Route && it != Told.Calories }.map { it.ordinal }) }
    var chosen by rememberSaveable { mutableStateOf(photos.sortedByDescending { it.inMemory }.take(COLLAGE_PHOTOS).sortedBy { it.takenUtc }.map { it.id }) }
    val pans = remember { mutableStateMapOf<Long, Offset>() }
    val images = remember { mutableStateMapOf<Long, ImageBitmap>() }
    LaunchedEffect(chosen) {
        for (id in chosen) if (id !in images) photos.find { it.id == id }?.let { photo(File(dir, it.file)) }?.let { images[id] = it }
    }
    fun has(it: Told) = it.ordinal in told

    val sky = listOfNotNull(fmt.weather(run.weather), run.tempC?.let(fmt.units::temperature)).joinToString(" ")
    val rate = stringResource(if (fmt.settings.speed) R.string.speed else R.string.pace)
    val page = Poster(
        shape, style, Papers[paper], title,
        listOfNotNull(place.ifBlank { null }, if (has(Told.Date)) "${fmt.dayYear(run.day)} ${fmt.clock(run.local)}" else null, sky.takeIf { has(Told.Weather) && it.isNotBlank() }).joinToString(),
        if (has(Told.Distance)) fmt.units.distance(run.distanceM) else "", if (has(Told.Distance)) fmt.units.distanceName else "",
        listOfNotNull(
            if (has(Told.Time)) timeText(run.activeSec) to stringResource(R.string.time) else null,
            if (has(Told.Rate)) fmt.units.rate(run.distanceM, run.activeSec) to "$rate ${fmt.rateName}" else null,
            if (has(Told.Calories)) fmt.whole(run.kcal) to stringResource(R.string.calories) else null,
        ),
        if (has(Told.Route)) route else emptyList(), chosen,
    )
    val measurer = rememberTextMeasurer()
    val plan = remember(page.title, page.line, page.distance, page.unit, page.stats, shape, paper) { measurer.plan(page) }
    val nowPage by rememberUpdatedState(page)
    val nowPlan by rememberUpdatedState(plan)

    // Without photos the runner poses. The picture is ready before it is asked for.
    val room = plan.photos.size.let { IntSize(it.width.roundToInt(), it.height.roundToInt()) }
    var portrait by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(scene.kit, scene.look, scene.body, room, chosen.isEmpty()) {
        val kit = scene.kit
        portrait = if (chosen.isEmpty() && kit != null && room.width > 0 && room.height > 0) withContext(kit.hand) { scene.portrait(room.width, room.height, 1.12f, -30f, -52f) } else null
    }

    fun picture(): Bitmap {
        val bitmap = Bitmap.createBitmap(shape.width, shape.height, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(bitmap.asImageBitmap()), Size(shape.width.toFloat(), shape.height.toFloat())) {
            collage(page, plan, images, pans, scene, portrait)
        }
        return bitmap
    }

    Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 8.dp), Arrangement.spacedBy(10.dp)) {
        Title(stringResource(R.string.collage), onBack, 28.sp)
        val preview = stringResource(R.string.collage_preview)
        Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) {
            Canvas(
                Modifier.aspectRatio(shape.width / shape.height.toFloat()).fillMaxSize().clip(RoundedCornerShape(14.dp)).border(1.dp, Kip.Edge, RoundedCornerShape(14.dp)).semantics { contentDescription = preview }.pointerInput(Unit) {
                    var held: Long? = null
                    var cell = Rect.Zero
                    detectDragGestures({ at ->
                        val unit = WIDE / size.width
                        val found = nowPage.photos.zip(collageCells(nowPage.photos.size, nowPage.style)).firstOrNull { (_, c) -> c.on(nowPlan.photos).contains(at * unit) }
                        held = found?.first
                        cell = found?.second?.on(nowPlan.photos) ?: Rect.Zero
                    }) { change, by ->
                        val id = held ?: return@detectDragGestures
                        val image = images[id] ?: return@detectDragGestures
                        change.consume()
                        val crop = cropOf(image.width, image.height, cell.width / cell.height, 0f, 0f)
                        val unit = WIDE / size.width
                        // The photo follows the finger. A side without spare room does not move.
                        fun step(moved: Float, side: Float, part: Float) = if (part > .999f) 0f else -2 * moved * unit / side * part / (1 - part)
                        val old = pans[id] ?: Offset.Zero
                        pans[id] = Offset(
                            (old.x + step(by.x, cell.width, crop.w)).coerceIn(-1f, 1f), (old.y + step(by.y, cell.height, crop.h)).coerceIn(-1f, 1f),
                        )
                    }
                },
            ) { collage(page, plan, images, pans, scene, portrait) }
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).weight(.9f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
            Segments(
                listOf(CollageShape.Post to stringResource(R.string.shape_post), CollageShape.Story to stringResource(R.string.shape_story), CollageShape.Square to stringResource(R.string.shape_square)),
                shape, { shape = it }, Modifier.fillMaxWidth(),
            )
            if (photos.isEmpty()) Hint(stringResource(R.string.collage_no_photos)) else {
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    for (one in photos.sortedBy { it.takenUtc }) {
                        val order = chosen.indexOf(one.id)
                        Box(
                            Modifier.size(68.dp).key(stringResource(R.string.photo_at, fmt.clock(dev.kipmusic.core.localOf(one.takenUtc, one.zoneId))), RoundedCornerShape(16.dp), Kip.Card3) {
                                chosen = if (order >= 0) chosen - one.id else if (chosen.size < COLLAGE_PHOTOS) chosen + one.id else chosen
                            }.then(if (order >= 0) Modifier.border(3.dp, Kip.Accent, RoundedCornerShape(16.dp)) else Modifier),
                        ) {
                            MediaImage(one, if (order < 0) Modifier.fillMaxSize().photoEdge(RoundedCornerShape(16.dp)) else Modifier.fillMaxSize())
                            if (order >= 0) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).clip(CircleShape).background(Kip.Accent), Alignment.Center) {
                                KipText("${order + 1}", 14.sp, 700, readableOn(Kip.Accent))
                            }
                        }
                    }
                }
                if (chosen.size > 1) Segments(
                    listOf(CollageStyle.Lead to stringResource(R.string.style_lead), CollageStyle.Even to stringResource(R.string.style_even)), style, { style = it }, Modifier.fillMaxWidth(),
                )
                if (chosen.isNotEmpty()) Hint(stringResource(R.string.collage_drag))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (it in Told.entries) if (it != Told.Route || route.isNotEmpty()) {
                    val on = has(it)
                    Pill(
                        if (it == Told.Rate) rate else stringResource(it.label), { told = if (on) told - it.ordinal else told + it.ordinal }, Modifier.heightIn(min = 44.dp),
                        if (on) Kip.Accent else Kip.Card2, selected = on, size = 15.sp,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Papers.forEachIndexed { i, color ->
                    Box(
                        Modifier.size(44.dp).key(stringResource(R.string.background_n, i + 1), CircleShape, color) { paper = i }
                            .border(if (i == paper) 3.dp else 1.dp, if (i == paper) Kip.Accent else Kip.Edge, CircleShape),
                    )
                }
            }
            Field(title, { title = it }, stringResource(R.string.collage_title), Modifier.fillMaxWidth(), stringResource(R.string.collage_title))
            Field(place, { place = it }, stringResource(R.string.collage_place), Modifier.fillMaxWidth(), stringResource(R.string.collage_place))
        }
        BigPill(stringResource(R.string.share), { onShare(picture()) }, icon = KipIcons.Share, height = 56.dp)
    }
}
