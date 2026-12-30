package dev.kipmusic.ui.scene

import android.content.Context
import android.util.Log
import android.view.Surface
import com.google.android.filament.Box
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndexBuffer
import com.google.android.filament.LightManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.SwapChainFlags
import com.google.android.filament.ToneMapper
import com.google.android.filament.VertexBuffer
import com.google.android.filament.View
import com.google.android.filament.Viewport
import dev.kipmusic.core.Look
import dev.kipmusic.core.figure.BONES
import dev.kipmusic.core.figure.Figure
import dev.kipmusic.core.figure.PAINTS
import dev.kipmusic.core.figure.Part
import dev.kipmusic.core.figure.SHADOW_REACH
import dev.kipmusic.core.figure.bones
import dev.kipmusic.core.figure.contacts
import dev.kipmusic.core.figure.dress
import dev.kipmusic.core.figure.palette
import java.io.File
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Remembers whether the engine survived its start. A driver that crashes takes the whole app with it, so after
 * two starts without a picture this version of the app does not try again.
 */
internal class FilmGuard(private val file: File, private val version: String) {
    fun enter(): Boolean {
        val (known, count) = runCatching { file.readText().split(' ').let { it[0] to it[1].toInt() } }.getOrDefault(version to 0)
        val failed = if (known == version) count else 0
        if (failed >= 2) return false
        return runCatching { file.writeText("$version ${failed + 1}") }.isSuccess
    }

    fun steady() { file.delete() }
}

/** The graphics engine with the model of the runner. There is one, it lives as long as the app and is used by the main thread only. */
internal class Studio private constructor(private val engine: Engine, private val figure: Figure, private val guard: FilmGuard, read: (String) -> ByteBuffer) {
    private val body = material(read("figure"))
    private val ground = material(read("ground"))
    private val contact = material(read("contact"))
    private val plain = ColorGrading.Builder().toneMapper(ToneMapper.Linear()).build(engine)
    private val shapes = HashMap<String, Shape>()
    private val floor = floor()
    private var steady = false

    private class Shape(val points: VertexBuffer, val faces: IndexBuffer)

    fun film(surface: Surface): Film = Film(surface)

    private fun material(from: ByteBuffer) = Material.Builder().payload(from, from.remaining()).build(engine)
    private fun shape(name: String) = shapes.getOrPut(name) { upload(figure.parts.getValue(name)) }

    private fun upload(part: Part): Shape {
        val each = Part.POINT
        val points = VertexBuffer.Builder().vertexCount(part.count).bufferCount(1)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.SHORT4, 0, each).normalized(VertexBuffer.VertexAttribute.POSITION)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.SHORT4, 8, each).normalized(VertexBuffer.VertexAttribute.TANGENTS)
            .attribute(VertexBuffer.VertexAttribute.COLOR, 0, VertexBuffer.AttributeType.UBYTE4, 16, each).normalized(VertexBuffer.VertexAttribute.COLOR)
            .attribute(VertexBuffer.VertexAttribute.BONE_INDICES, 0, VertexBuffer.AttributeType.UBYTE4, 20, each)
            .attribute(VertexBuffer.VertexAttribute.BONE_WEIGHTS, 0, VertexBuffer.AttributeType.UBYTE4, 24, each).normalized(VertexBuffer.VertexAttribute.BONE_WEIGHTS)
            .build(engine)
        points.setBufferAt(engine, 0, part.points)
        return Shape(points, faces(part.faces.remaining() / 2, part.faces))
    }

    private fun faces(corners: Int, from: Buffer) =
        IndexBuffer.Builder().indexCount(corners).bufferType(IndexBuffer.Builder.IndexType.USHORT).build(engine).also { it.setBuffer(engine, from) }

    private fun floor(): Shape {
        val far = 6f
        val corners = direct(4 * 12).apply { for (v in floatArrayOf(-far, 0f, -far, -far, 0f, far, far, 0f, far, far, 0f, -far)) putFloat(v) }.flip()
        // The turn that takes z to the way up.
        val turns = direct(4 * 8).apply { repeat(4) { putShort(-23170); putShort(0); putShort(0); putShort(23170) } }.flip()
        val points = VertexBuffer.Builder().vertexCount(4).bufferCount(2)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 1, VertexBuffer.AttributeType.SHORT4).normalized(VertexBuffer.VertexAttribute.TANGENTS)
            .build(engine)
        points.setBufferAt(engine, 0, corners)
        points.setBufferAt(engine, 1, turns)
        return Shape(points, faces(6, direct(12).apply { for (i in shortArrayOf(0, 1, 2, 0, 2, 3)) putShort(i) }.flip()))
    }

    /** The picture on one surface. */
    inner class Film(surface: Surface) {
        private val chain = engine.createSwapChain(surface, SwapChainFlags.CONFIG_TRANSPARENT)
        private val renderer = engine.createRenderer()
        private val scene = engine.createScene()
        private val view = engine.createView()
        private val eye = EntityManager.get().create()
        private val camera = engine.createCamera(eye)
        private val lamp = EntityManager.get().create()
        private val skin = body.createInstance()
        private val shade = ground.createInstance()
        private val spots = contact.createInstance()
        private val worn = HashMap<String, Int>()
        private val floors: List<Int>
        private var shown = emptyList<String>()
        private var look: Look? = null
        private var open = true

        init {
            renderer.clearOptions = renderer.clearOptions.apply { clear = true }
            val shadow = LightManager.ShadowOptions().apply { mapSize = 2048; shadowFar = 0f; constantBias = .002f; normalBias = .6f; stable = false }
            LightManager.Builder(LightManager.Type.DIRECTIONAL).direction(0f, -1f, 0f).color(1f, 1f, 1f).intensity(100_000f).castShadows(true).shadowOptions(shadow).build(engine, lamp)
            scene.addEntity(lamp)
            floors = listOf(spots, shade).mapIndexed { i, paint ->
                renderable(floor, paint, Box(0f, 0f, 0f, 6f, .01f, 6f)) { castShadows(false).receiveShadows(true).priority(6 + i) }.also(scene::addEntity)
            }
            view.scene = scene
            view.camera = camera
            view.blendMode = View.BlendMode.TRANSLUCENT
            view.colorGrading = plain
            view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply { enabled = true; sampleCount = 4 }
            view.antiAliasing = View.AntiAliasing.NONE
            view.dithering = View.Dithering.NONE
            view.setShadowType(View.ShadowType.PCF)
        }

        private inline fun renderable(shape: Shape, paint: MaterialInstance, box: Box, more: RenderableManager.Builder.() -> Unit): Int {
            val entity = EntityManager.get().create()
            RenderableManager.Builder(1).geometry(0, RenderableManager.PrimitiveType.TRIANGLES, shape.points, shape.faces).material(0, paint).boundingBox(box).apply(more).build(engine, entity)
            return entity
        }

        private fun part(name: String) = worn.getOrPut(name) {
            renderable(shape(name), skin, Box(0f, 1.5f, 0f, 3f, 2f, 3f)) { culling(false).castShadows(true).receiveShadows(true).skinning(BONES) }
        }

        /** Draws one frame. False when the screen has no room for it yet. */
        fun draw(take: Take): Boolean {
            if (!open) return true
            val shot = take.shot
            val names = dress(take.look, take.hand, shot.gaze)
            if (names != shown) {
                shown.forEach { scene.remove(part(it)) }
                names.forEach { scene.addEntity(part(it)) }
                shown = names
            }
            if (look != take.look) {
                look = take.look
                skin.setParameter("palette", MaterialInstance.FloatElement.FLOAT4, palette(take.look), 0, PAINTS)
            }
            val bones = bones(take.pose, take.body)
            // The points are stored as parts of the span.
            for (b in 0 until BONES) for (i in 0 until 12) if (i % 4 != 3) bones[b * 16 + i] *= Part.SPAN
            val all = engine.renderableManager
            for (name in names) all.setBonesAsMatrices(all.getInstance(part(name)), bones, BONES)

            val tall = take.body.tall.toFloat()
            shade.setParameter("strength", take.glow.shadow)
            shade.setParameter("middle", take.pose.hip.x, take.pose.hip.z, SHADOW_REACH * tall)
            // The ground is not enlarged with a tall body, the feet are farther apart on it.
            val feet = contacts(take.pose)
            for (i in feet.indices) if (i % 4 < 2) feet[i] *= tall
            spots.setParameter("feet", MaterialInstance.FloatElement.FLOAT4, feet, 0, 2)
            skin.setParameter("side", shot.edge.x, shot.edge.y, shot.edge.z)
            skin.setParameter("tone", take.glow.tone.x, take.glow.tone.y, take.glow.tone.z)
            engine.lightManager.setDirection(engine.lightManager.getInstance(lamp), -shot.light.x, -shot.light.y, -shot.light.z)

            fun d(x: Float) = x.toDouble()
            camera.lookAt(d(shot.eye.x), d(shot.eye.y), d(shot.eye.z), d(shot.target.x), d(shot.target.y), d(shot.target.z), 0.0, 1.0, 0.0)
            val unit = NEAR / (shot.scale * shot.far)
            camera.setProjection(Camera.Projection.PERSPECTIVE, -shot.x * unit, (shot.width - shot.x) * unit, -(shot.height - shot.y) * unit, shot.y * unit, NEAR, 20.0)
            view.viewport = Viewport(0, 0, shot.width, shot.height)
            if (!renderer.beginFrame(chain)) return false
            renderer.render(view)
            renderer.endFrame()
            // The first picture counts once the graphics chip has finished it. A runner who stands still has no second one.
            if (!steady) settle()
            return true
        }

        /** Must be called before the surface is gone. */
        fun close() {
            if (!open) return
            open = false
            for (entity in worn.values + floors + lamp) {
                scene.remove(entity)
                engine.destroyEntity(entity)
                EntityManager.get().destroy(entity)
            }
            engine.destroyView(view)
            engine.destroyScene(scene)
            engine.destroyCameraComponent(eye)
            EntityManager.get().destroy(eye)
            for (paint in listOf(skin, shade, spots)) engine.destroyMaterialInstance(paint)
            engine.destroyRenderer(renderer)
            engine.destroySwapChain(chain)
            settle()
        }
    }

    /** Waits for the graphics chip. A driver that would crash has done so by now. */
    private fun settle() {
        engine.flushAndWait()
        if (!steady) guard.steady()
        steady = true
    }

    companion object {
        private const val NEAR = .3

        /** Null where the engine cannot run. The runner is then painted without it. */
        fun open(context: Context, figure: Figure): Studio? {
            val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            val guard = FilmGuard(File(context.noBackupFilesDir, "film"), version)
            if (!guard.enter()) return null
            return try {
                Filament.init()
                Studio(Engine.Builder().backend(Engine.Backend.OPENGL).build(), figure, guard) { name -> direct(context.assets.open("scene/$name.filamat").use { it.readBytes() }) }
            } catch (e: Exception) {
                Log.w("Studio", "No engine", e)
                null
            } catch (e: LinkageError) {
                Log.w("Studio", "No engine", e)
                null
            }
        }
    }
}

private fun direct(bytes: Int): ByteBuffer = ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN)

/** The engine reads only memory outside of the app's own heap. */
internal fun direct(bytes: ByteArray): ByteBuffer = direct(bytes.size).apply { put(bytes) }.also { it.flip() }
