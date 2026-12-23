package offscript.stage.scene

import offscript.core.Dice
import offscript.stage.body.Build
import offscript.stage.body.Coat
import offscript.stage.body.Joints
import offscript.stage.body.Mane
import offscript.stage.body.Sculpt
import offscript.stage.body.Skeleton
import offscript.stage.gl.Attribute
import offscript.stage.gl.Canvas
import offscript.stage.gl.G
import offscript.stage.gl.Mat4
import offscript.stage.gl.Program
import offscript.stage.gl.Shape
import offscript.stage.gl.SmoothTarget
import offscript.stage.gl.Target
import offscript.stage.gl.Vec3
import offscript.stage.gl.radians
import kotlin.math.atan
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Draws the stage. One picture goes through these steps: shadows, reflection, scene, haze, glow, film. */
class Renderer(private val canvas: Canvas, private val shaders: Map<String, String>) {
    private val gl = canvas.gl
    private val programs = mutableListOf<Program>()
    private val figure = program("figure.vert", "figure.frag")
    private val coat = program("coat.vert", "coat.frag")
    private val mane = program("coat.vert", "mane.frag")
    private val figureDepth = program("figure.vert", "depth.frag")
    private val coatDepth = program("coat.vert", "depth.frag")
    private val figureGhost = program("figure.vert", "ghost.frag")
    private val coatGhost = program("coat.vert", "ghost.frag")
    private val floor = program("world.vert", "floor.frag")
    private val house = program("world.vert", "arena.frag")
    private val strike = program("world.vert", "strike.frag")
    private val crowd = program("crowd.vert", "crowd.frag")
    private val light = program("light.vert", "light.frag")
    private val haze = program("screen.vert", "haze.frag", "STEPS" to 26, "BEAM_STEPS" to 7)
    private val hazeQuick = program("screen.vert", "haze.frag", "STEPS" to 14, "BEAM_STEPS" to 5)
    private val hazeMirror = program("screen.vert", "haze.frag", "STEPS" to 10, "BEAM_STEPS" to 7)
    private val air = program("screen.vert", "air.frag", "WIDE" to 4, "TAPS" to 10)
    private val airQuick = program("screen.vert", "air.frag", "WIDE" to 3, "TAPS" to 5)
    private val blur = program("screen.vert", "blur.frag")
    private val down = program("screen.vert", "down.frag")
    private val up = program("screen.vert", "up.frag")
    private val shafts = program("screen.vert", "shafts.frag")
    private val film = program("screen.vert", "final.frag")

    private val arena = Arena(canvas)
    private val body = figure(Sculpt.Care.FULL)

    /** For the copies in the air, of which there can be thirty, and for the shadows. */
    private val double = figure(Sculpt.Care.COPY)
    private val blurred = figure(Sculpt.Care.BLURRED)

    private fun performer(care: Sculpt.Care) = when (care) {
        Sculpt.Care.FULL -> body
        Sculpt.Care.COPY -> double
        Sculpt.Care.BLURRED -> blurred
    }

    private val noise = canvas.volume(NOISE, cloud())
    private val fullShadow = canvas.shadow(1024)
    private val bodyShadow = canvas.shadow(1024)
    val ribbon = canvas.lettering()
    val words = canvas.lettering()
    val back = canvas.lettering()

    private var size: Sizes? = null
    private var frame = 0

    init {
        // By now the driver has worked on all of them while the figure was being modelled.
        programs.forEach { it.check() }
    }

    private class Sizes(val width: Int, val height: Int, val detail: Detail, c: Canvas) {
        val sharp: SmoothTarget = c.smooth(width, height, detail.samples)
        val scene: Target = c.target(width, height, depth = true)
        val lit: Target = c.target(width, height)
        val haze: Target = c.target(half(width), half(height))
        val mirror: Target = c.target(half(width), half(height), depth = true)
        val mirrorBack: Target = c.target(half(width), half(height))
        val mirrorHaze: Target = c.target(half(half(width)), half(half(height)))
        val shafts: Target = c.target(max(2, width / detail.rays), max(2, height / detail.rays))
        val glow: List<Target> = (1..6).map { c.target(max(2, width shr it), max(2, height shr it)) }

        fun all() = listOf(scene, lit, haze, mirror, mirrorBack, mirrorHaze, shafts) + glow
    }

    private fun figure(care: Sculpt.Care): Shape = Sculpt.figure(care).let { canvas.shape(it.vertices, it.indices, BODY) }

    /** [numbers] are written into the source, so that the driver can unroll the loops that use them. */
    private fun program(vertex: String, fragment: String, vararg numbers: Pair<String, Int>): Program {
        val constants = "#version 300 es\n" + numbers.joinToString("") { (name, value) -> "#define $name $value\n" }

        fun source(file: String): String {
            val text = shaders.getValue(file)
            if (text.startsWith("#version")) return text.replace("#version 300 es\n", constants)
            val define = if (file.endsWith(".frag")) "$constants#define FRAGMENT\n" else constants
            val performer = if (file in PERFORMER) shaders.getValue("performer.glsl") else ""
            return shaders.getValue("common.glsl").replace("#version 300 es\n", define) + performer + text
        }
        return canvas.program("$vertex + $fragment", source(vertex), source(fragment)).also { programs += it }
    }

    /** Room on the graphics card for a costume that changes with every picture. */
    fun costume(coat: Coat, mane: Mane) = Costume(
        canvas.shape(coat.vertices, coat.indices, COAT, moving = true), canvas.shape(mane.vertices, mane.indices, COAT, moving = true),
    )

    fun strikeShape(corners: FloatArray, order: IntArray): Shape = canvas.shape(corners, order, WORLD, moving = true)

    fun snapshot(joints: Joints, coat: Coat, mane: Mane, x: Double) = Snapshot(Skeleton.matrices(joints), costume(coat, mane), x)

    /** Takes the picture again on the same plate. */
    fun retake(old: Snapshot, joints: Joints, coat: Coat, mane: Mane, x: Double) {
        old.bones = Skeleton.matrices(joints)
        old.costume.coat.update(coat.vertices)
        old.costume.mane.update(mane.vertices)
        old.x = x
    }

    fun release(snapshot: Snapshot) {
        snapshot.costume.coat.free()
        snapshot.costume.mane.free()
    }

    fun draw(look: Look, joints: Joints, dress: Costume, time: Double, detail: Detail) {
        val width = (canvas.element.width * detail.scale).roundToInt().coerceAtLeast(64)
        val height = (canvas.element.height * detail.scale).roundToInt().coerceAtLeast(64)
        val s = size?.takeIf { it.width == width && it.height == height && it.detail === detail } ?: run {
            // The old ones go first: a small graphics card may not hold both.
            size?.let { old ->
                canvas.release(*old.all().toTypedArray())
                canvas.release(old.sharp)
            }
            Sizes(width, height, detail, canvas).also { size = it }
        }
        frame++
        val scene = Scene(look, joints, time, width.toDouble() / height)

        shadows(scene, dress)
        reflection(scene, dress, s)

        canvas.drawTo(s.sharp)
        everything(scene, dress, scene.view, height, mirrored = false, s = s)
        canvas.resolve(s.sharp, s.scene)

        gl.disable(G.DEPTH_TEST)
        gl.disable(G.BLEND)
        canvas.drawTo(s.haze)
        hazeOver(if (detail.fine) haze else hazeQuick, scene, scene.view, look.eye, s.scene, mirrored = false)

        canvas.drawTo(s.lit)
        val air = if (detail.fine) air else airQuick
        air.use()
        air.texture("uScene", 0, s.scene.colour)
        air.texture("uDepth", 1, s.scene.depth!!)
        air.texture("uHaze", 2, s.haze.colour)
        air.set("uBlur", 2.3 / 1080 / scene.aspect, 2.3 / 1080)
        air.set("uHazeSize", s.haze.width.toDouble(), s.haze.height.toDouble())
        canvas.fill()
        strikes(scene)

        glow(s)
        finish(scene, s)
    }

    /** The red pencil goes over the haze, so that its colour stays pure. */
    private fun strikes(scene: Scene) {
        if (scene.look.strikes.isEmpty()) return
        gl.enable(G.BLEND)
        gl.blendFunc(G.ONE, G.ONE_MINUS_SRC_ALPHA)
        strike.lit(scene)
        strike.matrix("uView", scene.view)
        for (stroke in scene.look.strikes) {
            strike["uDrawn"] = stroke.drawn
            strike["uFade"] = stroke.fade
            stroke.shape.draw()
        }
        gl.disable(G.BLEND)
    }

    /** What stays the same through all the steps of one picture. */
    private class Scene(val look: Look, joints: Joints, val time: Double, val aspect: Double) {
        val bones = Skeleton.matrices(joints)
        private val up = Vec3(sin(look.roll), 1.0, 0.0)
        private val lens = Mat4.perspective(radians(look.lens), aspect, NEAR, FAR)
        val view = Mat4.times(lens, Mat4.lookAt(look.eye, look.target, up))
        val lensX = lens[0].toDouble()
        val lensY = lens[5].toDouble()
        val mirrored = Mat4.times(view, Mat4.identity().also { it[5] = -1f })
        val spotDir = (look.spotAim - Arena.SPOT).normalized()
        val spotView = Mat4.times(
            Mat4.perspective(2 * atan(look.spotSpread * 1.2), 1.0, 26.0, 46.0),
            Mat4.lookAt(Arena.SPOT, Arena.SPOT + spotDir, Vec3.UP),
        )
        val spotColour = Vec3(1.0, .89, .73) * (look.spotPower * 11)
        val glow = Vec3(1.0, .89, .73) * (look.spotPower * .9)
        val cool = Vec3(.34, .52, .92) * (look.cool * .24)

        /** The share of the picture, from the bottom, that the floor reaches. Only there can a reflection be seen. */
        val floorTop: Double = run {
            val (left, right) = listOf(-1, 1).map { Mat4.project(view, Vec3(it * Arena.WIDE, 0.0, Arena.EDGE)) }
            if (left.z <= NEAR || right.z <= NEAR || right.x - left.x < 1e-6) return@run 1.0

            fun at(x: Double) = left.y + (right.y - left.y) * (x - left.x) / (right.x - left.x)
            (maxOf(at(-1.0), at(1.0)) * .5 + .5).coerceIn(.02, 1.0)
        }
        val beamFrom = FloatArray(BEAMS * 4)
        val beamDir = FloatArray(BEAMS * 4)

        init {
            look.beams.forEachIndexed { i, beam ->
                val from = Arena.LAMPS[i]
                val dir = (beam.aim - from).normalized()
                listOf(from.x, from.y, from.z, beam.spread).forEachIndexed { k, v -> beamFrom[i * 4 + k] = v.toFloat() }
                listOf(dir.x, dir.y, dir.z, beam.power).forEachIndexed { k, v -> beamDir[i * 4 + k] = v.toFloat() }
            }
        }
    }

    /** Gives a program the lights, the camera and the shadows. */
    private fun Program.lit(scene: Scene, eye: Vec3 = scene.look.eye): Program = apply {
        use()
        set("uEye", eye)
        set("uTime", scene.time)
        set("uSpotFrom", Arena.SPOT)
        set("uSpotDir", scene.spotDir)
        set("uSpotSpread", scene.look.spotSpread)
        set("uSpotColour", scene.spotColour)
        matrix("uSpotView", scene.spotView)
        vectors("uBeamFrom", scene.beamFrom)
        vectors("uBeamDir", scene.beamDir)
        set("uBeamColour", BEAM_COLOUR)
        set("uCool", scene.cool)
        set("uAura", scene.look.aura)
        set("uFront", scene.look.front)
        set("uKick", look(scene).x, .35, .55, scene.look.spotPower)
        texture("uShadow", 6, fullShadow.colour)
        texture("uBody", 7, bodyShadow.colour)
    }

    /** Where the light meets the floor. */
    private fun look(scene: Scene) = scene.look.spotAim

    private fun shadows(scene: Scene, dress: Costume) {
        gl.enable(G.DEPTH_TEST)
        gl.disable(G.BLEND)
        gl.depthMask(true)
        for ((target, withCoat) in listOf(bodyShadow to false, fullShadow to true)) {
            canvas.drawTo(target)
            gl.clear(G.DEPTH_BUFFER_BIT)
            if (!scene.look.dancer || scene.look.spotPower <= 0) continue
            figureDepth.use()
            figureDepth.matrix("uView", scene.spotView)
            figureDepth.matrix("uBones", scene.bones)
            figureDepth["uOffset"] = Vec3.ZERO
            double.draw()
            if (withCoat) {
                coatDepth.use()
                coatDepth.matrix("uView", scene.spotView)
                coatDepth["uOffset"] = Vec3.ZERO
                dress.coat.draw()
                dress.mane.draw()
            }
        }
    }

    private fun reflection(scene: Scene, dress: Costume, s: Sizes) {
        if (s.detail.bare) {
            gl.clearColor(0f, 0f, 0f, 0f)
            for (target in listOf(s.mirror, s.mirrorHaze)) {
                canvas.drawTo(target)
                gl.clear(G.COLOR_BUFFER_BIT)
            }
            return
        }

        // The blur reaches a little further than the floor.
        fun Target.floorOnly() = canvas.only(width, height, scene.floorTop + .02 + BLUR_REACH / height)
        canvas.drawTo(s.mirror)
        s.mirror.floorOnly()
        everything(scene, dress, scene.mirrored, s.mirror.height, mirrored = true, s = s)
        gl.disable(G.DEPTH_TEST)
        gl.disable(G.BLEND)
        blur.use()
        repeat(2) { round ->
            for ((from, to, x, y) in listOf(Pass(s.mirror, s.mirrorBack, .8, 0.0), Pass(s.mirrorBack, s.mirror, 0.0, 2.2))) {
                canvas.drawTo(to)
                blur.texture("uImage", 0, from.colour)
                blur.set("uStep", x * (1 + round) / s.mirror.width, y * (1 + round) / s.mirror.height)
                canvas.fill()
            }
        }
        canvas.drawTo(s.mirrorHaze)
        s.mirrorHaze.floorOnly()
        val eye = scene.look.eye
        hazeOver(hazeMirror, scene, scene.mirrored, Vec3(eye.x, -eye.y, eye.z), s.scene, mirrored = true)
        canvas.everywhere()
    }

    private class Pass(val from: Target, val to: Target, val x: Double, val y: Double) {
        operator fun component1() = from

        operator fun component2() = to

        operator fun component3() = x

        operator fun component4() = y
    }

    private fun everything(scene: Scene, dress: Costume, view: FloatArray, height: Int, mirrored: Boolean, s: Sizes) {
        val look = scene.look
        gl.enable(G.DEPTH_TEST)
        gl.depthFunc(G.LEQUAL)
        gl.depthMask(true)
        gl.disable(G.BLEND)
        gl.clearColor(.0030f, .0052f, .0100f, 1f)
        gl.clear(G.COLOR_BUFFER_BIT or G.DEPTH_BUFFER_BIT)

        // From front to back, so that nothing is worked out behind something that hides it.
        if (look.dancer) {
            figure.lit(scene)
            figure.matrix("uView", view)
            figure.matrix("uBones", scene.bones)
            figure["uOffset"] = Vec3.ZERO
            figure.texture("uBack", 0, back)
            performer(if (mirrored) Sculpt.Care.BLURRED else s.detail.body).draw()
            for ((cloth, shape) in listOf(coat to dress.coat, mane to dress.mane)) {
                cloth.lit(scene)
                cloth.matrix("uView", view)
                cloth["uOffset"] = Vec3.ZERO
                shape.draw()
            }
        }
        if (!mirrored) {
            floor.lit(scene)
            floor.matrix("uView", view)
            floor.set("uScreen", s.width.toDouble(), s.height.toDouble())
            floor.texture("uMirror", 0, s.mirror.colour)
            floor.texture("uMirrorHaze", 1, s.mirrorHaze.colour)
            floor["uTape"] = Vec3(look.tape[0], look.tape[1], look.tape[2])
            val (left, right) = look.feet
            floor.set("uFeet", left.x, left.z, right.x, right.z)
            floor.set("uLift", (left.y - Build.ANKLE).coerceAtLeast(0.0), (right.y - Build.ANKLE).coerceAtLeast(0.0))
            floor.set("uRing", look.ringX, look.ringRadius, look.ringPower, 0.0)
            arena.floor.draw()
        }
        crowd.lit(scene)
        crowd.matrix("uView", view)
        crowd["uCheer"] = look.cheer
        crowd["uGlow"] = scene.glow
        arena.crowd.draw()
        house.lit(scene)
        house.matrix("uView", view)
        house.texture("uRibbon", 0, ribbon)
        house["uRibbonLight"] = look.ribbon
        arena.house.draw()

        gl.enable(G.BLEND)
        gl.blendFunc(G.ONE, G.ONE)
        gl.depthMask(false)
        light.lit(scene)
        light.matrix("uView", view)
        light["uPixels"] = height.toDouble()
        light.set("uLens", scene.lensX, scene.lensY)
        light["uWind"] = look.wind
        light["uKind"] = 0
        light["uOn"] = look.phones
        light["uTint"] = Vec3(1.0, .93, .80) * 7.0
        arena.phones.draw()

        // The reflection of a stage full of copies is faint, and the first thing a slow computer can do without.
        val copies = if (mirrored && !s.detail.fine && look.ghosts.size > CROWD) emptyList() else look.ghosts
        for (ghost in copies) {
            if (ghost.power < .004) continue
            val at = Vec3(ghost.x - ghost.body.x, ghost.y, ghost.z)
            for (program in listOf(figureGhost, coatGhost)) {
                program.lit(scene)
                program.matrix("uView", view)
                program["uOffset"] = at
                program.set("uGhost", ghost.tint.x, ghost.tint.y, ghost.tint.z, ghost.power)
                program["uGone"] = ghost.gone
            }
            // First only the depth, so that a copy hides its own far side, then the chalk.
            for (chalk in if (ghost.solid && !s.detail.bare) listOf(false, true) else listOf(true)) {
                gl.colorMask(chalk, chalk, chalk, chalk)
                gl.depthMask(!chalk)
                figureGhost.use()
                figureGhost.matrix("uBones", ghost.body.bones)
                (if (mirrored || !s.detail.fine) blurred else double).draw()
                coatGhost.use()
                ghost.body.costume.coat.draw()
                ghost.body.costume.mane.draw()
            }
        }
        if (!mirrored) {
            light.use()
            light["uKind"] = 1
            light["uTint"] = Vec3(1.0, .94, .86)
            if (!s.detail.bare) arena.dust.draw()
            if (look.puffAge < 1) {
                light["uKind"] = 2
                light["uTint"] = Vec3(.80, .88, 1.0)
                light.set("uPuff", look.puffX, .05, look.puffAge, look.puffPower)
                arena.puff.draw()
            }
        }
        gl.depthMask(true)
        gl.disable(G.BLEND)
    }

    private fun hazeOver(haze: Program, scene: Scene, view: FloatArray, eye: Vec3, depth: Target, mirrored: Boolean) {
        haze.lit(scene, eye)
        haze.matrix("uInverse", Mat4.inverse(view))
        haze.texture("uDepth", 0, depth.depth!!)
        haze.texture("uNoise", 1, noise, G.TEXTURE_3D)
        haze["uMirrored"] = if (mirrored) 1.0 else 0.0
        haze["uFrame"] = (frame % 32).toDouble()
        haze["uGlow"] = scene.glow
        haze["uVeil"] = scene.look.veil
        canvas.fill()
    }

    private fun glow(s: Sizes) {
        down.use()
        var from = s.lit
        s.glow.forEachIndexed { i, to ->
            canvas.drawTo(to)
            down.texture("uImage", 0, from.colour)
            down.set("uTexel", 1.0 / from.width, 1.0 / from.height)
            down["uFirst"] = if (i == 0) 1.0 else 0.0
            canvas.fill()
            from = to
        }
        gl.enable(G.BLEND)
        gl.blendFunc(G.ONE, G.ONE)
        up.use()
        for (i in s.glow.size - 1 downTo 1) {
            canvas.drawTo(s.glow[i - 1])
            up.texture("uImage", 0, s.glow[i].colour)
            up.set("uTexel", 1.0 / s.glow[i].width, 1.0 / s.glow[i].height)
            up["uPower"] = .95
            canvas.fill()
        }
        gl.disable(G.BLEND)
    }

    private fun finish(scene: Scene, s: Sizes) {
        val look = scene.look
        val lamp = Mat4.project(scene.view, Arena.SPOT)
        canvas.drawTo(s.shafts)
        if (look.words > .002) {
            shafts.use()
            shafts.texture("uWords", 0, words)
            shafts.set("uLamp", lamp.x * .5 + .5, lamp.y * .5 + .5)
            shafts["uReach"] = look.wordReach
            canvas.fill()
        } else {
            gl.clearColor(0f, 0f, 0f, 0f)
            gl.clear(G.COLOR_BUFFER_BIT)
        }
        canvas.drawTo(null)
        film.use()
        film.texture("uScene", 0, s.lit.colour)
        film.texture("uBloom", 1, s.glow[0].colour)
        film.texture("uWords", 2, words)
        film.texture("uShafts", 3, s.shafts.colour)
        film.set("uScreen", canvas.element.width.toDouble(), canvas.element.height.toDouble())
        film["uTime"] = scene.time % 97
        film["uExposure"] = look.exposure
        film["uWordLight"] = look.words
        film["uWordTint"] = look.wordTint
        film["uFlash"] = look.flash
        canvas.fill()
    }

    private companion object {
        const val BEAMS = 6
        val PERFORMER = setOf("figure.frag", "coat.frag", "mane.frag")
        const val NOISE = 48

        /** More copies than there are during play. */
        const val CROWD = 9

        /** Pixels over which the reflection is blurred, upwards. */
        const val BLUR_REACH = 24.0
        const val NEAR = .3
        const val FAR = 80.0
        val BEAM_COLOUR = Vec3(.42, .62, 1.0)
        val BODY = listOf(Attribute(0, 3), Attribute(1, 3), Attribute(2, 4))
        val COAT = listOf(Attribute(0, 3), Attribute(1, 3), Attribute(2, 2))
        val WORLD = listOf(Attribute(0, 3), Attribute(1, 3))

        fun half(n: Int) = max(2, (n + 1) / 2)

        /** Repeating noise in three sizes, for the haze. */
        fun cloud(): ByteArray {
            val dice = Dice(41)
            val layers = listOf(6, 12, 24).map { cells -> cells to DoubleArray(cells * cells * cells) { dice.nextDouble() } }

            fun sample(cells: Int, grid: DoubleArray, x: Double, y: Double, z: Double): Double {
                fun ease(t: Double) = t * t * (3 - 2 * t)
                val x0 = floor(x).toInt()
                val y0 = floor(y).toInt()
                val z0 = floor(z).toInt()
                val fx = ease(x - x0)
                val fy = ease(y - y0)
                val fz = ease(z - z0)
                var sum = 0.0
                for (k in 0..1) {
                    for (j in 0..1) {
                        for (i in 0..1) {
                            val w = (if (i == 0) 1 - fx else fx) * (if (j == 0) 1 - fy else fy) * (if (k == 0) 1 - fz else fz)
                            sum += w * grid[((z0 + k) % cells * cells + (y0 + j) % cells) * cells + (x0 + i) % cells]
                        }
                    }
                }
                return sum
            }
            return ByteArray(NOISE * NOISE * NOISE) {
                val x = it % NOISE
                val y = it / NOISE % NOISE
                val z = it / NOISE / NOISE
                var sum = 0.0
                var weight = .56
                for ((cells, grid) in layers) {
                    val f = cells.toDouble() / NOISE
                    sum += weight * sample(cells, grid, x * f, y * f, z * f)
                    weight *= .5
                }
                (sum / .98 * 255).toInt().coerceIn(0, 255).toByte()
            }
        }
    }
}
