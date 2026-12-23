package offscript.stage.body

import offscript.stage.gl.Frame
import offscript.stage.gl.Vec3
import offscript.stage.gl.mix
import offscript.stage.gl.smooth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The ponytail: a chain of points that hangs from the tie at the back of the head, drawn as a soft tapering tube. */
class Mane {
    private val now = Array(LINKS) { Vec3.ZERO }
    private val last = Array(LINKS) { Vec3.ZERO }
    private var settled = false
    private var lastStep = 1.0 / 240

    val vertices = FloatArray(RINGS * SIDES * Coat.STRIDE)
    val indices: IntArray = triangles()

    fun reset() {
        settled = false
    }

    fun step(joints: Joints, seconds: Double, seen: Boolean = true) {
        if (settled && seconds < Coat.SHORTEST) return
        val head = joints.frames[Bone.HEAD.ordinal]
        val chest = joints.frames[Bone.CHEST.ordinal]
        if (!settled) {
            for (i in 0 until LINKS) {
                now[i] = head.point(TIE) + head.direction(Vec3(0.0, -.8, .6)).normalized() * (i * GAP)
                last[i] = now[i]
            }
            settled = true
        }
        val steps = (seconds * 240).toInt().coerceIn(1, 12)
        repeat(steps) { move(head, chest, seconds / steps) }
        if (now.any { !it.length.isFinite() || it.length > 20.0 }) {
            settled = false
            return step(joints, 0.0)
        }
        if (seen) draw(head)
    }

    private fun move(head: Frame, chest: Frame, dt: Double) {
        val keep = (1 - DRAG * dt) * (dt / lastStep).coerceIn(.5, 2.0)
        lastStep = dt
        for (i in 2 until LINKS) {
            val p = now[i]
            now[i] = p + (p - last[i]) * keep + Vec3(0.0, -9.8 * dt * dt, 0.0)
            last[i] = p
        }
        // The first two points are held by the tie, so the hair leaves the head upwards and back.
        now[0] = head.point(TIE)
        now[1] = now[0] + head.direction(Vec3(0.0, -.10, 1.0)).normalized() * GAP
        repeat(PASSES) {
            for (i in 1 until LINKS) {
                val along = now[i] - now[i - 1]
                val pull = along * ((along.length - GAP) / along.length)
                if (i > 1) now[i] = now[i] - pull * (if (i == 2) 1.0 else .5)
                if (i > 2) now[i - 1] = now[i - 1] + pull * .5
            }
        }
        // A little stiffness near the tie keeps it from folding on itself.
        for (i in 2 until 6) now[i] = mix(now[i], now[i - 1] * 2.0 - now[i - 2], .030 / i)
        val skull = head.point(Vec3(0.0, .125, .010))
        for (i in 2 until LINKS) {
            val fromHead = now[i] - skull
            if (fromHead.length < .118) now[i] = skull + fromHead.normalized() * .118
            // The back and shoulders.
            val local = now[i] - chest.origin
            val up = (local dot chest.up).coerceIn(-.25, .19)
            val away = local - chest.up * up
            val across = (away dot chest.right) / .165
            val deep = (away dot chest.back) / .118
            val inside = across * across + deep * deep
            if (inside < 1 && (local dot chest.up) < .23) now[i] = now[i] + away * (1 / sqrt(maxOf(inside, 1e-6)) - 1)
        }
    }

    private fun draw(head: Frame) {
        var side = head.right
        for (r in 0 until RINGS) {
            val along = r / (RINGS - 1.0)
            val at = along * (LINKS - 1)
            val i = at.toInt().coerceAtMost(LINKS - 2)
            val t = at - i
            val p0 = now[maxOf(i - 1, 0)]
            val p1 = now[i]
            val p2 = now[i + 1]
            val p3 = now[minOf(i + 2, LINKS - 1)]
            val point = (p1 * 2.0 + (p2 - p0) * t + (p0 * 2.0 - p1 * 5.0 + p2 * 4.0 - p3) * (t * t) + (p1 * 3.0 - p0 - p2 * 3.0 + p3) * (t * t * t)) * .5
            val direction = (p2 - p1).normalized()
            side = (side - direction * (side dot direction)).normalized()
            val other = direction cross side
            val radius = .0165 + .0150 * smooth(along * 2.4) - .0125 * smooth((along - .55) / .45)
            // It hangs in a loose wave.
            val wave = side * (sin(along * 8.5) * .010 * along) + other * (sin(along * 6.0 + 1) * .008 * along)
            val middle = point + wave
            for (s in 0 until SIDES) {
                val angle = 2 * PI * s / SIDES
                val c = cos(angle)
                val d = sin(angle)
                // Locks: the outline is not quite round.
                val lock = 1 + (.10 + .16 * along) * sin(angle * 3 + along * 5) + .08 * sin(angle * 5 - along * 9)
                val out = maxOf(radius, .0012) * lock
                val a = c * 1.12 * out
                val b = d * .92 * out
                val o = (r * SIDES + s) * Coat.STRIDE
                vertices[o] = (middle.x + side.x * a + other.x * b).toFloat()
                vertices[o + 1] = (middle.y + side.y * a + other.y * b).toFloat()
                vertices[o + 2] = (middle.z + side.z * a + other.z * b).toFloat()
                vertices[o + 3] = (side.x * c + other.x * d).toFloat()
                vertices[o + 4] = (side.y * c + other.y * d).toFloat()
                vertices[o + 5] = (side.z * c + other.z * d).toFloat()
                vertices[o + 6] = along.toFloat()
                vertices[o + 7] = (s.toFloat() / SIDES)
            }
        }
    }

    private fun triangles(): IntArray {
        val out = mutableListOf<Int>()
        for (r in 0 until RINGS - 1) {
            for (s in 0 until SIDES) {
                val a = r * SIDES + s
                val b = r * SIDES + (s + 1) % SIDES
                out += listOf(a, a + SIDES, b, b, a + SIDES, b + SIDES)
            }
        }
        return out.toIntArray()
    }

    private companion object {
        const val LINKS = 11
        const val GAP = .037
        const val RINGS = 30
        const val SIDES = 14
        const val PASSES = 8
        const val DRAG = 3.0

        /** Where the hair is tied, from the top of the neck. */
        val TIE = Vec3(0.0, .200, .112)
    }
}
