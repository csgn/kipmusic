package dev.kipmusic.ui.scene

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.PathParser
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream

/** Values for the gaps in a drawing: colours, numbers and part names. */
class Vals {
    val colors = HashMap<String, Int>()
    val nums = HashMap<String, Float>()
    val parts = HashMap<String, String>()

    fun color(key: String): Int = colors[key] ?: 0
    fun num(key: String): Float = nums[key] ?: 1f
}

/** Where the moving parts are in one frame. A part not named stays where it was drawn. */
class Pose {
    val moves = HashMap<String, Matrix>()
    val alphas = HashMap<String, Float>()
    val ovals = HashMap<String, RectF>()

    /** Leg lines and feet of the selfie: left, right. */
    var legs: Array<FloatArray>? = null
    var feet: Array<Matrix>? = null

    fun rotate(name: String, degrees: Double) = moves.getOrPut(name, ::Matrix).setRotate(degrees.toFloat())
    fun move(name: String, x: Double, y: Double) = moves.getOrPut(name, ::Matrix).setTranslate(x.toFloat(), y.toFloat())
}

private sealed interface Ink {
    data object None : Ink
    data class Fixed(val color: Int) : Ink
    data class Named(val key: String) : Ink
    data class Gradient(val id: String) : Ink
}

private class Amount(val fixed: Float, val key: String?) {
    fun of(vals: Vals) = if (key == null) fixed else vals.num(key)
}

private class Turn(val kind: String, val args: List<Amount>, val fixed: Matrix?) {
    fun of(vals: Vals): Matrix = fixed ?: build(vals)

    fun build(vals: Vals): Matrix {
        val v = args.map { it.of(vals) }
        fun at(i: Int, other: Float) = v.getOrElse(i) { other }
        return Matrix().apply {
            when (kind) {
                "translate" -> setTranslate(v[0], at(1, 0f))
                "scale" -> setScale(v[0], at(1, v[0]))
                "scaleX" -> setScale(v[0], 1f)
                "rotate" -> setRotate(v[0], at(1, 0f), at(2, 0f))
                "matrix" -> setValues(floatArrayOf(v[0], v[2], v[4], v[1], v[3], v[5], 0f, 0f, 1f))
                else -> error("Unknown transform: $kind")
            }
        }
    }
}

private class Stop(val at: Float, val ink: Ink, val opacity: Float)
private class Fade(val y0: Float, val y1: Float, val fixedSpace: Boolean, val stops: List<Stop>, val round: Boolean = false)

private class Node(val tag: String) {
    val children = ArrayList<Node>()
    var name: String? = null
    var href: List<String>? = null
    var clip: String? = null
    var turns: List<Turn> = emptyList()
    var fill: Ink? = null
    var stroke: Ink? = null
    var width: Amount? = null
    var cap: Paint.Cap? = null
    var join: Paint.Join? = null
    var opacity: Amount? = null
    var fillOpacity = 1f
    var strokeOpacity = 1f
    var shown: String? = null
    var hidden = false
    var dash: FloatArray? = null
    var path: Path? = null
    val bounds = RectF()
    var leg: IntArray? = null
    var foot = -1
    val restyles get() = fill != null || stroke != null || width != null || cap != null || join != null

    /** Overlapping parts of a half transparent group are drawn as one layer. */
    val layered by lazy { tag == "g" && children.any { it.name != "rain" && it.name != "snow" } && !dots() }
    private fun dots(): Boolean = children.all { it.tag == "circle" || it.tag == "ellipse" }
}

private class Style(
    val fill: Ink = Ink.Fixed(0xFF000000.toInt()),
    val stroke: Ink = Ink.None,
    val width: Amount = Amount(1f, null),
    val cap: Paint.Cap = Paint.Cap.BUTT,
    val join: Paint.Join = Paint.Join.MITER,
) {
    fun over(n: Node) = Style(n.fill ?: fill, n.stroke ?: stroke, n.width ?: width, n.cap ?: cap, n.join ?: join)
}

/**
 * Drawings carried over from the approved design. The files are a small subset of SVG, their `{{name}}` gaps
 * are filled from [Vals] in every frame. The files are generated from the design sources.
 */
class Drawings(files: List<InputStream>) {
    private val ids = HashMap<String, Node>()
    private val fades = HashMap<String, Fade>()
    private val clips = HashMap<String, Node>()
    private val roots = files.map { file -> file.use(::read) }

    fun has(id: String) = id in ids

    /** Draws the numbered file from start to end. */
    fun drawFile(canvas: Canvas, file: Int, vals: Vals, pose: Pose = Still) {
        val pen = Pen(canvas, vals, pose)
        roots[file].children.forEach { pen.draw(it, Style(), 1f) }
    }

    fun drawPart(canvas: Canvas, id: String, vals: Vals, pose: Pose = Still) {
        ids[id]?.let { Pen(canvas, vals, pose).draw(it, Style(), 1f) }
    }

    private inner class Pen(val canvas: Canvas, val vals: Vals, val pose: Pose) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val area = RectF()

        fun draw(n: Node, above: Style, alphaAbove: Float) {
            if (n.hidden || n.shown?.let { vals.num(it) == 0f } == true) return
            var alpha = alphaAbove * (n.opacity?.of(vals) ?: 1f)
            n.name?.let { name -> pose.alphas[name]?.let { alpha = alphaAbove * it } }
            if (alpha <= 0.003f) return
            val style = if (n.restyles) above.over(n) else above

            val moved = n.name?.let { pose.moves[it] } ?: if (n.foot >= 0) pose.feet?.get(n.foot) else null
            val clip = n.clip?.let { clipPath(it) }
            val saved = if (moved != null || n.turns.isNotEmpty() || clip != null) canvas.save() else -1
            if (moved != null) canvas.concat(moved) else n.turns.forEach { canvas.concat(it.of(vals)) }
            if (clip != null) canvas.clipPath(clip)

            val layer = alpha < 0.997f && n.layered
            val layerSave = if (layer) canvas.saveLayerAlpha(null, (alpha * 255).toInt()) else -1
            val inner = if (layer) 1f else alpha
            when {
                n.href != null -> ids[partName(n.href!!)]?.let { draw(it, style, inner) }
                n.path != null || n.leg != null -> shape(n, style, inner)
                else -> n.children.forEach { draw(it, style, inner) }
            }
            if (layerSave >= 0) canvas.restoreToCount(layerSave)
            if (saved >= 0) canvas.restoreToCount(saved)
        }

        private fun partName(href: List<String>): String {
            if (href.size == 1) return href[0]
            return buildString { href.forEachIndexed { i, s -> append(if (i % 2 == 0) s else vals.parts[s].orEmpty()) } }
        }

        private fun clipPath(id: String): Path? {
            var node = clips[id]?.children?.firstOrNull() ?: return null
            while (true) node = (node.href?.let { ids[partName(it)] } ?: node.children.firstOrNull()) ?: break
            return node.path
        }

        private fun shape(n: Node, style: Style, alpha: Float) {
            val oval = n.name?.let { pose.ovals[it] }
            val leg = n.leg?.let { part -> pose.legs?.get(part[0])?.let { legPath(it, part[1], part[2]) } }
            val path = leg ?: n.path ?: return
            val width = if (style.stroke == Ink.None) 0f else style.width.of(vals)
            if (oval == null && leg == null) {
                area.set(n.bounds)
                area.inset(-width / 2 - 1, -width / 2 - 1)
                @Suppress("DEPRECATION")
                if (canvas.quickReject(area, Canvas.EdgeType.AA)) return
            }
            if (style.fill != Ink.None && ink(style.fill, alpha * n.fillOpacity, n)) {
                paint.style = Paint.Style.FILL
                if (oval != null) canvas.drawOval(oval, paint) else canvas.drawPath(path, paint)
            }
            if (width > 0f && ink(style.stroke, alpha * n.strokeOpacity, n)) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = width
                paint.strokeCap = style.cap
                paint.strokeJoin = style.join
                paint.pathEffect = n.dash?.let { DashPathEffect(it, 0f) }
                if (oval != null) canvas.drawOval(oval, paint) else canvas.drawPath(path, paint)
                paint.pathEffect = null
            }
            paint.shader = null
        }

        private fun ink(ink: Ink, alpha: Float, n: Node): Boolean {
            paint.shader = null
            val color = when (ink) {
                Ink.None -> return false
                is Ink.Fixed -> ink.color
                is Ink.Named -> vals.color(ink.key)
                is Ink.Gradient -> {
                    val f = fades[ink.id] ?: return false
                    val top = if (f.fixedSpace) f.y0 else n.bounds.top + f.y0 * n.bounds.height()
                    val bottom = if (f.fixedSpace) f.y1 else n.bounds.top + f.y1 * n.bounds.height()
                    val colors = IntArray(f.stops.size) { i ->
                        val stop = f.stops[i]
                        val c = if (stop.ink is Ink.Named) vals.color(stop.ink.key) else (stop.ink as Ink.Fixed).color
                        faded(c, stop.opacity)
                    }
                    val at = FloatArray(colors.size) { f.stops[it].at }
                    paint.shader = if (f.round) oval(n.bounds, colors, at) else LinearGradient(0f, top, 0f, bottom, colors, at, Shader.TileMode.CLAMP)
                    0xFF000000.toInt()
                }
            }
            paint.color = faded(color, alpha)
            return true
        }
    }

    private fun read(input: InputStream): Node {
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(input, "UTF-8") }
        val open = ArrayDeque<Node>()
        var root: Node? = null
        var stops: ArrayList<Stop>? = null
        while (true) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    val attrs = attributes(parser)
                    when (val tag = parser.name) {
                        "linearGradient" -> {
                            stops = ArrayList()
                            fades[attrs.getValue("id")] = Fade(
                                attrs["y1"]!!.toFloat(), attrs["y2"]!!.toFloat(), attrs["gradientUnits"] == "userSpaceOnUse", stops,
                            )
                        }
                        "radialGradient" -> {
                            stops = ArrayList()
                            fades[attrs.getValue("id")] = Fade(0f, 1f, false, stops, round = true)
                        }
                        "stop" -> stops!!.add(Stop(attrs["offset"]!!.toFloat(), ink(attrs["stop-color"]!!), attrs["stop-opacity"]?.toFloat() ?: 1f))
                        else -> {
                            val node = node(tag, attrs)
                            if (tag == "clipPath") clips[attrs.getValue("id")] = node
                            else open.lastOrNull()?.takeIf { it.tag != "defs" }?.children?.add(node)
                            open.addLast(node)
                            if (root == null) root = node
                        }
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name != "stop" && parser.name != "linearGradient" && parser.name != "radialGradient") open.removeLast()
                XmlPullParser.END_DOCUMENT -> return root!!
            }
        }
    }

    private fun attributes(parser: XmlPullParser): Map<String, String> {
        val out = HashMap<String, String>()
        for (i in 0 until parser.attributeCount) out[parser.getAttributeName(i)] = parser.getAttributeValue(i)
        out.remove("style")?.split(';')?.forEach { rule ->
            val key = rule.substringBefore(':').trim()
            // A transform in the style replaces the one in the attribute.
            if (key.isNotEmpty()) out[key] = rule.substringAfter(':').trim()
        }
        return out
    }

    private fun node(tag: String, a: Map<String, String>) = Node(tag).apply {
        a["id"]?.let { ids[it] = this }
        name = a["data-n"] ?: a["data-sr"]?.let { "sr-$it" }
        href = a["href"]?.removePrefix("#")?.let(::template)
        clip = a["clip-path"]?.removeSurrounding("url(#", ")")
        turns = a["transform"]?.let(::turns).orEmpty()
        fill = a["fill"]?.let(::ink)
        stroke = a["stroke"]?.let(::ink)
        width = a["stroke-width"]?.let(::amount)
        cap = a["stroke-linecap"]?.let { if (it == "round") Paint.Cap.ROUND else Paint.Cap.BUTT }
        join = a["stroke-linejoin"]?.let { if (it == "round") Paint.Join.ROUND else Paint.Join.MITER }
        opacity = a["opacity"]?.let(::amount)
        fillOpacity = a["fill-opacity"]?.toFloat() ?: 1f
        strokeOpacity = a["stroke-opacity"]?.toFloat() ?: 1f
        a["display"]?.let { if (it.startsWith("{{")) shown = it.trim('{', '}') else hidden = it == "none" }
        dash = a["stroke-dasharray"]?.trim()?.split(' ', ',')?.map(String::toFloat)?.toFloatArray()
        leg = a["data-lg"]?.split(' ')?.map(String::toInt)?.toIntArray()
        foot = a["data-fk"]?.toInt() ?: -1
        path = outline(tag, a)?.also {
            if (a["fill-rule"] == "evenodd") it.fillType = Path.FillType.EVEN_ODD
            @Suppress("DEPRECATION")
            it.computeBounds(bounds, true)
        }
    }

    private fun outline(tag: String, a: Map<String, String>): Path? {
        fun n(key: String) = a[key]?.toFloat() ?: 0f
        return when (tag) {
            "path" -> PathParser.createPathFromPathData(a.getValue("d"))
            "circle" -> Path().apply { addCircle(n("cx"), n("cy"), n("r"), Path.Direction.CW) }
            "ellipse" -> Path().apply { addOval(n("cx") - n("rx"), n("cy") - n("ry"), n("cx") + n("rx"), n("cy") + n("ry"), Path.Direction.CW) }
            "rect" -> Path().apply {
                val rx = a["rx"]?.toFloat() ?: n("ry")
                addRoundRect(n("x"), n("y"), n("x") + n("width"), n("y") + n("height"), rx, a["ry"]?.toFloat() ?: rx, Path.Direction.CW)
            }
            else -> null
        }
    }

    companion object {
        val Still = Pose()

        private fun template(text: String): List<String> = text.split("{{", "}}").let { if (it.size > 1 && it.last().isEmpty()) it.dropLast(1) else it }

        private fun amount(text: String): Amount =
            if (text.startsWith("{{")) Amount(0f, text.substring(2, text.indexOf("}}"))) else Amount(text.removeSuffix("px").toFloat(), null)

        private fun ink(text: String): Ink = when {
            text == "none" -> Ink.None
            text.startsWith("{{") -> Ink.Named(text.trim('{', '}'))
            text.startsWith("url(#") -> Ink.Gradient(text.removeSurrounding("url(#", ")"))
            text.length == 4 -> Ink.Fixed(0xFF000000.toInt() or text.drop(1).map { "$it$it" }.joinToString("").toInt(16))
            text.startsWith("#") -> Ink.Fixed(0xFF000000.toInt() or text.drop(1).toInt(16))
            else -> error("Unknown colour: $text")
        }

        private val Call = Regex("""(\w+)\(([^)]*)\)""")

        private fun turns(text: String): List<Turn> = Call.findAll(text).map { call ->
            val args = call.groupValues[2].trim().split(Regex("[\\s,]+")).map(::amount)
            val turn = Turn(call.groupValues[1], args, null)
            if (args.any { it.key != null }) turn else Turn(turn.kind, args, turn.build(Vals()))
        }.toList()

        private fun legPath(points: FloatArray, from: Int, to: Int) = Path().apply {
            moveTo(points[from * 2], points[from * 2 + 1])
            for (i in from + 1..to) lineTo(points[i * 2], points[i * 2 + 1])
        }
    }
}

/** Colours from the middle of [box] to its edge. */
fun oval(box: RectF, colors: IntArray, at: FloatArray): Shader =
    RadialGradient(0f, 0f, 1f, colors, at, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(Matrix().apply { setScale(box.width() / 2, box.height() / 2); postTranslate(box.centerX(), box.centerY()) })
    }

fun faded(color: Int, alpha: Float): Int {
    val a = ((color ushr 24) * alpha.coerceIn(0f, 1f) + .5f).toInt()
    return (a shl 24) or (color and 0xFFFFFF)
}
