package dev.kipmusic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.Road
import dev.kipmusic.core.RoadKind
import dev.kipmusic.core.Sample
import dev.kipmusic.core.Special
import dev.kipmusic.core.TaskKind
import dev.kipmusic.core.specialOf
import dev.kipmusic.data.Coupon
import dev.kipmusic.data.Media
import dev.kipmusic.data.MediaType
import dev.kipmusic.data.Roads
import dev.kipmusic.data.Run
import dev.kipmusic.data.Walked
import dev.kipmusic.device.RoadNow
import kotlin.math.floor

internal val RoadGreen = Color(0xFF5CC8A8)
private val RoadPink = Color(0xFFFF5C93)

internal val RoadKind.color: Color get() = when (this) { RoadKind.Single -> Kip.Warm; RoadKind.Ep -> RoadGreen; RoadKind.Album -> YellowBright }

@Composable
internal fun RoadKind.label(): String = when (this) {
    RoadKind.Single -> stringResource(R.string.road_single)
    // It has the same name everywhere.
    RoadKind.Ep -> "EP"
    RoadKind.Album -> stringResource(R.string.road_album)
}

internal val TaskKind.icon: ImageVector get() = when (this) {
    TaskKind.WarmUp -> KipIcons.Flame
    TaskKind.NoStop -> KipIcons.Runner
    TaskKind.NewSound -> KipIcons.Voice
    TaskKind.Lift -> KipIcons.Bolt
    TaskKind.Favorite -> KipIcons.HeartFull
}
internal val TaskKind.label: Int get() = when (this) {
    TaskKind.WarmUp -> R.string.task_warmup
    TaskKind.NoStop -> R.string.task_nostop
    TaskKind.NewSound -> R.string.task_newsound
    TaskKind.Lift -> R.string.task_lift
    TaskKind.Favorite -> R.string.task_favorite
}
internal val TaskKind.text: Int get() = when (this) {
    TaskKind.WarmUp -> R.string.task_warmup_text
    TaskKind.NoStop -> R.string.task_nostop_text
    TaskKind.NewSound -> R.string.task_newsound_text
    TaskKind.Lift -> R.string.task_lift_text
    TaskKind.Favorite -> R.string.task_favorite_text
}

internal val Sample.icon: ImageVector get() = when (this) {
    Sample.Coffee -> KipIcons.Mug
    Sample.SportsDrink -> KipIcons.Can
    Sample.Banana -> KipIcons.Banana
    Sample.Bar -> KipIcons.Bar
    Sample.Meal -> KipIcons.Bowl
    Sample.Breakfast -> KipIcons.Egg
    Sample.Socks -> KipIcons.Sock
    Sample.Bottle -> KipIcons.Bottle
    Sample.Cap -> KipIcons.Cap
    Sample.Shoes -> KipIcons.Shoe
    Sample.Headphones -> KipIcons.Headset
    Sample.Shirt -> KipIcons.Shirt
    Sample.Massage -> KipIcons.Hand
    Sample.Race -> KipIcons.Flag
}
internal val SampleColors = listOf(Color(0xFFFF7A59), Color(0xFF6E97FF), Color(0xFF5CC8A8), Color(0xFFFFD23F), Color(0xFFF28AB2))

/** No two coupons of one record look the same. */
internal val Sample.color: Color get() = SampleColors[Sample.entries.filter { it.road == road }.indexOf(this)]

/** How far the road is run: `6.2 / 18 km`. It is not finished before the last metre, so the number is not rounded up. */
internal fun Fmt.wayText(road: Road): String {
    val step = units.distance.meters / 10
    return "${distance(floor(road.meters / step + 1e-6) * step)} / ${distanceUnit(road.length)}"
}

/** A finished road with the runs on it. [cover] is the picture on its sleeve, without one it is the [place]. */
data class Record(val walked: Walked, val runs: List<Run>, val cover: Media?, val special: Special?, val place: String)

internal fun recordOf(walked: Walked, all: List<Run>, media: List<Media>): Record {
    val mine = all.filter { it.id in walked.runs }.sortedBy { it.startUtc }
    val before = mine.lastOrNull()?.let { last -> all.filter { it.startUtc < last.startUtc && it !in mine } }.orEmpty()
    val photos = media.filter { it.type == MediaType.Photo && it.runId in walked.runs }
    // What the runner put into the memories comes first.
    val cover = (photos.filter { it.inMemory }.ifEmpty { photos }).maxByOrNull { it.takenUtc }
    return Record(walked, mine, cover, specialOf(mine.map { it.facts }, before.map { it.facts }), mine.maxByOrNull { it.distanceM }?.place.orEmpty())
}

@Composable
internal fun Record.title(): String = when (special) {
    Special.Longest -> stringResource(R.string.record_longest)
    Special.Fastest -> stringResource(R.string.record_fastest)
    Special.LongestTime -> stringResource(R.string.record_time)
    Special.Snow -> stringResource(R.string.title_snow)
    Special.Rain -> stringResource(R.string.title_rain)
    null -> if (place.isEmpty()) walked.road.kind.label() else LocalFmt.current.place(place)
}

/** A black record. [turn] is in degrees. */
internal fun DrawScope.disc(center: Offset, radius: Float, turn: Float, label: Color = YellowBright) {
    drawCircle(Color(0xFF111215), radius, center)
    for (i in 0..5) drawCircle(Color(0xFF2B2D33), radius * (.5f + i * .085f), center, style = Stroke(radius * .012f))
    rotate(turn, center) {
        // The light on the grooves.
        for (at in listOf(-62f, 118f)) drawArc(Color.White.copy(alpha = .13f), at, 24f, true, center - Offset(radius * .96f, radius * .96f), Size(radius, radius) * 1.92f)
        val inner = radius * .38f
        drawCircle(label, inner, center)
        drawArc(if (label == RoadPink) YellowBright else RoadPink, 90f, 180f, true, center - Offset(inner, inner), Size(inner, inner) * 2f)
    }
    drawCircle(Color(0xFF111215), radius * .06f, center)
}

/** The sleeve with the record looking out of it on the right. [show] is how far, in parts of its width. */
@Composable
internal fun Sleeve(size: Dp, modifier: Modifier = Modifier, show: Float = .26f, cover: @Composable () -> Unit) = Box(modifier.size(size * (1 + show), size)) {
    Canvas(Modifier.fillMaxSize()) { this.size.height.let { tall -> disc(Offset(this.size.width - tall * .46f, tall / 2), tall * .46f, 0f) } }
    Box(Modifier.size(size).clip(RoundedCornerShape(size * .1f))) { cover() }
}

/** The front of a record nobody has seen yet. */
@Composable
internal fun Unknown(color: Color, size: Dp) = Box(Modifier.fillMaxSize().background(color), Alignment.Center) {
    // It is a picture and does not grow with the size of the letters.
    Canvas(Modifier.size(size * .6f)) { question() }
}

private fun DrawScope.question() {
    val u = size.width / 24
    val path = Path().apply {
        moveTo(6.5f * u, 8.5f * u)
        cubicTo(6.5f * u, 1.5f * u, 17.5f * u, 1.5f * u, 17.5f * u, 8.2f * u)
        cubicTo(17.5f * u, 12f * u, 12f * u, 11.5f * u, 12f * u, 16f * u)
    }
    drawPath(path, Color.Black, style = Stroke(4.2f * u, cap = androidx.compose.ui.graphics.StrokeCap.Butt))
    drawCircle(Color.Black, 2.5f * u, Offset(12f * u, 21f * u))
}

@Composable
internal fun RecordSleeve(record: Record, size: Dp, modifier: Modifier = Modifier) = Sleeve(size, modifier) {
    if (!record.walked.opened) Unknown(record.walked.road.kind.color, size) else RunThumb(record.runs.maxByOrNull { it.distanceM }, record.cover, Modifier.fillMaxSize())
}

/** How far the hole for tearing is from the left edge. */
private val TEAR = 86.dp

private object TicketShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val round = CornerRadius(20.dp.toPx())
        val whole = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), round)) }
        val holes = Path().apply { for (y in listOf(0f, size.height)) addOval(Rect(Offset(TEAR.toPx(), y), 10.dp.toPx())) }
        Outline.Generic(Path().apply { op(whole, holes, PathOperation.Difference) })
    }
}

/** A coupon to tear off. A used one is grey. */
@Composable
internal fun Ticket(sample: Sample, used: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val ground = if (used) Kip.Card2 else sample.color
    val ink = if (used) Kip.Dim else Color.Black
    Row(
        modifier.fillMaxWidth().heightIn(min = 92.dp).then(if (onClick == null) Modifier.clip(TicketShape).background(ground) else Modifier.key(null, TicketShape, ground, onClick).semantics { selected = used })
            .drawBehind { drawLine(ink.copy(alpha = .45f), Offset(TEAR.toPx(), 14.dp.toPx()), Offset(TEAR.toPx(), size.height - 12.dp.toPx()), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))) }
            .padding(end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(TEAR), Alignment.Center) { Glyph(sample.icon, 38.dp, ink) }
        Column(Modifier.weight(1f).padding(start = 18.dp, end = 8.dp)) {
            KipText(stringArrayResource(R.array.sample_amounts)[sample.ordinal], 20.sp, 700, ink, maxLines = 2)
            KipText(stringArrayResource(R.array.sample_names)[sample.ordinal], 16.sp, 500, ink, maxLines = 2)
        }
        KipText(stringResource(R.string.coupon_sample), 14.sp, 600, ink)
    }
}

/** The way from the first page to the map. */
@Composable
fun RoadCard(roads: Roads, modifier: Modifier, onOpen: () -> Unit) {
    val fmt = LocalFmt.current
    val waiting = roads.waiting
    val taken = roads.taken
    val kind = (waiting ?: taken)?.road?.kind
    Row(
        modifier.fillMaxWidth().key(null, RoundedCornerShape(26.dp), Kip.Card2, onOpen).padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Sleeve(54.dp) { Unknown(kind?.color ?: Kip.Accent, 54.dp) }
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            KipText(stringResource(R.string.record_road), 18.sp, 700)
            KipText(
                when {
                    waiting != null -> stringResource(R.string.road_done, waiting.road.kind.label())
                    taken != null -> "${taken.road.kind.label()}, ${fmt.wayText(taken.road)}"
                    else -> stringResource(R.string.choose_road)
                },
                15.sp, color = Kip.Dim, maxLines = 2,
            )
            if (waiting == null && taken != null) RoadBar(taken.road, Modifier.padding(top = 4.dp), Kip.Accent, Kip.Card3, sleeve = false)
        }
        Glyph(KipIcons.Forward, 24.dp)
    }
}

/** The end of the run was the end of a road. */
@Composable
internal fun RecordRow(won: Walked, onOpen: () -> Unit) = Row(
    Modifier.fillMaxWidth().key(null, RoundedCornerShape(26.dp), won.road.kind.color, onOpen).padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Canvas(Modifier.size(50.dp)) { disc(center, size.width / 2, 0f, if (won.road.kind == RoadKind.Album) RoadPink else YellowBright) }
    Column(Modifier.weight(1f)) {
        KipText(stringResource(R.string.road_done, won.road.kind.label()), 19.sp, 700, Color.Black, maxLines = 2)
        KipText(stringResource(R.string.open_record), 16.sp, 600, Color.Black)
    }
    Glyph(KipIcons.Forward, 24.dp, Color.Black)
}

/** The parts of the road, with the record at its end. The bar is no taller than the one of a goal. */
@Composable
internal fun RoadBar(road: Road, modifier: Modifier = Modifier, color: Color, back: Color, sleeve: Boolean = true) =
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
        for (part in road.parts) Bar(part, Modifier.weight(1f), color = color, back = back)
        if (sleeve) Box(Modifier.padding(start = 4.dp).size(32.dp, 8.dp), Alignment.CenterStart) { Sleeve(24.dp, Modifier.requiredSize(30.24.dp, 24.dp)) { Unknown(road.kind.color, 24.dp) } }
    }

/** What is to be done with the music now, and for a moment what has just been done. [full] keeps it to the news. */
@Composable
internal fun TaskPill(now: RoadNow?, modifier: Modifier = Modifier, full: Boolean = false) {
    if (now == null) return
    val task = now.road.active?.takeIf { !full && !(now.late && it.kind == TaskKind.WarmUp) }
    val kind = now.told ?: task?.kind
    if (kind == null && !now.road.finished) return
    val news = now.told != null || now.road.finished
    val ground = if (news) RoadGreen else Kip.Side
    val ink = readableOn(ground)
    Row(
        modifier.clip(Kip.KeyShape).background(ground).padding(start = 8.dp, end = 18.dp, top = 6.dp, bottom = 6.dp).semantics { if (news) liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(if (news) Color.Black else Kip.Accent), Alignment.Center) {
            if (now.told == null && now.road.finished) Canvas(Modifier.size(28.dp)) { disc(center, size.width / 2, 0f) }
            else Glyph(if (news) KipIcons.Check else kind!!.icon, 20.dp, if (news) RoadGreen else readableOn(Kip.Accent))
        }
        Column {
            when {
                now.told != null -> {
                    KipText(stringResource(R.string.task_done), 16.sp, 700, ink)
                    KipText(stringResource(now.told.label), 14.sp, 500, ink)
                }
                now.road.finished -> KipText(stringResource(R.string.road_done, now.road.kind.label()), 16.sp, 700, ink)
                else -> {
                    KipText(stringResource(kind!!.label), 16.sp, 700, ink)
                    KipText(stringResource(R.string.task_song, task!!.count + 1, kind.songs), 14.sp, 500, ink)
                }
            }
        }
    }
}
