package offscript.stage.scene

import offscript.core.Dice
import offscript.stage.gl.Attribute
import offscript.stage.gl.Canvas
import offscript.stage.gl.Shape
import offscript.stage.gl.Swarm
import offscript.stage.gl.Vec3
import offscript.stage.gl.radians
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Everything that does not move: the stage, the balconies, the roof, and where people sit. */
class Arena(canvas: Canvas) {
    val floor: Shape
    val house: Shape
    val crowd: Swarm
    val phones: Swarm
    val dust: Swarm
    val puff: Swarm
    private val dice = Dice(9)

    init {
        val stage = Builder()
        stage.quad(Vec3(-WIDE, 0.0, 9.0), Vec3(WIDE, 0.0, 9.0), Vec3(WIDE, 0.0, EDGE), Vec3(-WIDE, 0.0, EDGE), 0.0)
        floor = stage.shape(canvas)

        val b = Builder()
        b.quad(Vec3(-16.0, 0.0, EDGE), Vec3(16.0, 0.0, EDGE), Vec3(16.0, -1.4, EDGE), Vec3(-16.0, -1.4, EDGE), 2.0)
        b.arc(26.0, 3.75, 4.65, 0.0)
        b.arc(29.5, RIBBON_LOW, RIBBON_HIGH, 1.0)
        b.arc(29.7, RIBBON_LOW - .5, RIBBON_LOW - .06, 0.0)
        b.arc(29.7, RIBBON_HIGH + .06, RIBBON_HIGH + .45, 0.0)
        b.arc(34.0, 9.9, 10.7, 0.0)
        for ((z, y, reach) in listOf(Triple(-8.0, 7.45, 13.0), Triple(-15.0, 9.75, 17.0), Triple(-23.0, 12.3, 22.0))) b.truss(z, y, reach)
        for (lamp in LAMPS) b.lamp(lamp)
        house = b.shape(canvas)

        val seats = mutableListOf<Float>()
        val lights = mutableListOf<Float>()

        fun sit(radius: Double, angle: Double, y: Double) {
            val p = Vec3(sin(angle) * radius, y, CENTRE - cos(angle) * radius)
            val self = dice.nextDouble()
            val keen = dice.nextDouble()
            seats += listOf(p.x, p.y, p.z, .52 + .08 * dice.nextDouble(), self, keen).map { it.toFloat() }
            if (keen > .42) {
                val hand = if (self > .5) .22 else -.22
                lights += listOf(p.x + hand, p.y + .34 + .22 * dice.nextDouble(), p.z + .05, 0.0, dice.nextDouble(), keen).map { it.toFloat() }
            }
        }

        fun rows(from: Double, to: Double, low: Double, high: Double, gap: Double, wide: Double) {
            val count = ((to - from) / gap).toInt()
            for (row in 0..count) {
                val radius = from + row * gap
                val people = floor(2 * wide * radius / .64).toInt()
                for (i in 0 until people) {
                    if (dice.nextDouble() < .07) continue
                    val angle = -wide + (i + .5 * (row % 2) + .35 * dice.nextDouble()) * .64 / radius
                    sit(radius, angle, low + (high - low) * row / count + .10 * dice.nextDouble())
                }
            }
        }
        rows(9.2, 14.0, .12, .20, .85, .95)
        rows(15.0, 25.0, .75, 3.2, .95, 1.05)
        rows(27.4, 29.0, 4.95, 5.75, .85, 1.02)
        rows(35.0, 41.0, 11.0, 14.8, 1.0, .95)
        crowd = canvas.swarm(seats.toFloatArray(), listOf(Attribute(0, 4), Attribute(1, 2)))
        phones = canvas.swarm(lights.toFloatArray(), listOf(Attribute(0, 4), Attribute(1, 2)))
        val motes = FloatArray(1500 * 6) { dice.nextDouble().toFloat() }
        dust = canvas.swarm(motes, listOf(Attribute(0, 4), Attribute(1, 2)))
        puff = canvas.swarm(FloatArray(110 * 6) { dice.nextDouble().toFloat() }, listOf(Attribute(0, 4), Attribute(1, 2)))
    }

    /** Collects corners with their kind and their place along and up the surface. */
    private class Builder {
        private val data = mutableListOf<Float>()
        private val order = mutableListOf<Int>()

        fun quad(
            a: Vec3, b: Vec3, c: Vec3, d: Vec3, kind: Double,
            u0: Double = 0.0, u1: Double = 1.0, v0: Double = 0.0, v1: Double = 1.0,
        ) {
            val base = data.size / 6
            for ((p, uv) in listOf(a to (u0 to v0), b to (u1 to v0), c to (u1 to v1), d to (u0 to v1))) {
                data += listOf(p.x, p.y, p.z, kind, uv.first, uv.second).map { it.toFloat() }
            }
            order += listOf(0, 1, 2, 0, 2, 3).map { it + base }
        }

        /** A band that curves round the house. */
        fun arc(radius: Double, low: Double, high: Double, kind: Double) {
            val pieces = 72

            fun at(i: Int, y: Double): Vec3 {
                val angle = radians(-62.0 + 124.0 * i / pieces)
                return Vec3(sin(angle) * radius, y, CENTRE - cos(angle) * radius)
            }
            for (i in 0 until pieces) {
                quad(at(i, low), at(i + 1, low), at(i + 1, high), at(i, high), kind, i / 72.0, (i + 1) / 72.0)
            }
        }

        private fun bar(a: Vec3, b: Vec3, thick: Double, light: Double) {
            val side = ((b - a) cross Vec3(0.0, 0.0, 1.0)).normalized() * (thick / 2)
            quad(a - side, b - side, b + side, a + side, 2.0, light, light)
        }

        fun truss(z: Double, y: Double, reach: Double) {
            val tall = .55
            bar(Vec3(-reach, y, z), Vec3(reach, y, z), .07, .7)
            bar(Vec3(-reach, y + tall, z), Vec3(reach, y + tall, z), .07, .35)
            var x = -reach
            var up = true
            while (x < reach) {
                bar(Vec3(x, if (up) y else y + tall, z), Vec3(x + .5, if (up) y + tall else y, z), .035, .4)
                x += .5
                up = !up
            }
        }

        fun lamp(p: Vec3) {
            val z = p.z - .02
            quad(Vec3(p.x - .16, p.y - .16, z), Vec3(p.x + .16, p.y - .16, z), Vec3(p.x + .13, p.y + .24, z), Vec3(p.x - .13, p.y + .24, z), 2.0, .5, .5)
            bar(Vec3(p.x, p.y + .2, z), Vec3(p.x, p.y + .62, z), .05, .4)
        }

        fun shape(canvas: Canvas) = canvas.shape(data.toFloatArray(), order.toIntArray(), listOf(Attribute(0, 3), Attribute(1, 3)))
    }

    companion object {
        private const val CENTRE = 4.0

        /** The stage: half its width, and where it ends towards the house. */
        const val WIDE = 16.0
        const val EDGE = -3.6
        private const val RIBBON_LOW = 6.75
        private const val RIBBON_HIGH = 8.35

        /** The cool lights hang here. */
        val LAMPS = listOf(
            Vec3(-7.2, 6.9, -8.0), Vec3(-4.2, 6.9, -8.0), Vec3(-1.5, 9.2, -15.0),
            Vec3(1.5, 9.2, -15.0), Vec3(4.2, 6.9, -8.0), Vec3(7.2, 6.9, -8.0),
        )

        /** The follow spot stands at the very back. */
        val SPOT = Vec3(0.0, 13.0, -34.0)
    }
}
