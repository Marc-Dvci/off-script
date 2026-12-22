package offscript.stage.gl

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** A point or direction. x is stage right as the camera sees it, y is up, and the house is towards negative z. */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)

    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)

    operator fun times(s: Double) = Vec3(x * s, y * s, z * s)

    operator fun unaryMinus() = Vec3(-x, -y, -z)

    infix fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z

    infix fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)

    val length get() = sqrt(this dot this)

    /** Turned by [angle] round an [axis] of length one. */
    fun around(axis: Vec3, angle: Double) =
        this * cos(angle) + (axis cross this) * sin(angle) + axis * ((axis dot this) * (1 - cos(angle)))

    fun normalized(): Vec3 = length.let { if (it < 1e-9) Vec3(0.0, 1.0, 0.0) else this * (1 / it) }

    companion object {
        val ZERO = Vec3(0.0, 0.0, 0.0)
        val UP = Vec3(0.0, 1.0, 0.0)
        val FORWARD = Vec3(0.0, 0.0, -1.0)
    }
}

fun mix(a: Vec3, b: Vec3, t: Double) = a + (b - a) * t

fun mix(a: Double, b: Double, t: Double) = a + (b - a) * t

fun clamp01(x: Double) = x.coerceIn(0.0, 1.0)

fun smooth(x: Double): Double = clamp01(x).let { it * it * (3 - 2 * it) }

fun radians(degrees: Double) = degrees * PI / 180

/** The share of the way to go in [dt] seconds when a value closes in on its target at [speed] per second. */
fun approach(speed: Double, dt: Double) = 1 - exp(-speed * dt)

/** A position and three axes, for a bone or a body part. */
class Frame(val origin: Vec3, val right: Vec3, val up: Vec3, val back: Vec3) {
    fun point(v: Vec3) = origin + right * v.x + up * v.y + back * v.z

    fun direction(v: Vec3) = right * v.x + up * v.y + back * v.z

    fun at(origin: Vec3) = Frame(origin, right, up, back)

    /** Turned by yaw, then pitch (positive bends forward), then roll (positive leans to stage right). */
    fun turned(yaw: Double, pitch: Double, roll: Double): Frame {
        val cy = cos(yaw)
        val sy = sin(yaw)
        val r1 = right * cy - back * sy
        val b1 = right * sy + back * cy
        val cp = cos(pitch)
        val sp = sin(pitch)
        val u2 = up * cp - b1 * sp
        val b2 = up * sp + b1 * cp
        val cr = cos(roll)
        val sr = sin(roll)
        return Frame(origin, r1 * cr - u2 * sr, r1 * sr + u2 * cr, b2)
    }

    companion object {
        val WORLD = Frame(Vec3.ZERO, Vec3(1.0, 0.0, 0.0), Vec3.UP, Vec3(0.0, 0.0, 1.0))

        /** A bone from [a] to [b], with its front turned as near to [front] as it can be. */
        fun bone(a: Vec3, b: Vec3, front: Vec3): Frame {
            val up = (b - a).normalized()
            val f = (front - up * (front dot up)).normalized()
            val back = -f
            return Frame(a, up cross back, up, back)
        }
    }
}

/** 4 by 4 matrices in WebGL's column order. */
object Mat4 {
    fun identity() = FloatArray(16).also { for (i in 0..3) it[i * 5] = 1f }

    fun perspective(fovY: Double, aspect: Double, near: Double, far: Double): FloatArray {
        val f = 1 / tan(fovY / 2)
        return FloatArray(16).also {
            it[0] = (f / aspect).toFloat()
            it[5] = f.toFloat()
            it[10] = ((far + near) / (near - far)).toFloat()
            it[11] = -1f
            it[14] = (2 * far * near / (near - far)).toFloat()
        }
    }

    fun lookAt(eye: Vec3, target: Vec3, up: Vec3): FloatArray {
        val z = (eye - target).normalized()
        val x = (up cross z).normalized()
        val y = z cross x
        return floatArrayOf(
            x.x.toFloat(), y.x.toFloat(), z.x.toFloat(), 0f,
            x.y.toFloat(), y.y.toFloat(), z.y.toFloat(), 0f,
            x.z.toFloat(), y.z.toFloat(), z.z.toFloat(), 0f,
            (-(x dot eye)).toFloat(), (-(y dot eye)).toFloat(), (-(z dot eye)).toFloat(), 1f,
        )
    }

    fun times(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (c in 0..3) {
            for (r in 0..3) {
                var sum = 0f
                for (k in 0..3) sum += a[k * 4 + r] * b[c * 4 + k]
                out[c * 4 + r] = sum
            }
        }
        return out
    }

    /** Writes into [out] the matrix that carries [bind] onto [pose]; both are rigid. */
    fun skin(bind: Frame, pose: Frame, out: FloatArray, offset: Int) {
        val a = arrayOf(bind.right, bind.up, bind.back)
        val b = arrayOf(pose.right, pose.up, pose.back)

        fun row(pick: (Vec3) -> Double): DoubleArray {
            val r = DoubleArray(4)
            for (i in 0..2) {
                val w = pick(b[i])
                r[0] += w * a[i].x
                r[1] += w * a[i].y
                r[2] += w * a[i].z
            }
            r[3] = pick(pose.origin) - (r[0] * bind.origin.x + r[1] * bind.origin.y + r[2] * bind.origin.z)
            return r
        }
        val rows = arrayOf(row { it.x }, row { it.y }, row { it.z }, doubleArrayOf(0.0, 0.0, 0.0, 1.0))
        for (c in 0..3) for (r in 0..3) out[offset + c * 4 + r] = rows[r][c].toFloat()
    }

    fun inverse(m: FloatArray): FloatArray {
        val a = Array(4) { r ->
            DoubleArray(8) { c ->
                if (c < 4) {
                    m[c * 4 + r].toDouble()
                } else if (c - 4 == r) {
                    1.0
                } else {
                    0.0
                }
            }
        }
        for (i in 0..3) {
            val pivot = (i..3).maxBy { kotlin.math.abs(a[it][i]) }
            a[i] = a[pivot].also { a[pivot] = a[i] }
            val d = a[i][i]
            for (c in 0..7) a[i][c] /= d
            for (r in 0..3) {
                if (r == i) continue
                val f = a[r][i]
                for (c in 0..7) a[r][c] -= f * a[i][c]
            }
        }
        return FloatArray(16) { a[it % 4][it / 4 + 4].toFloat() }
    }

    fun project(m: FloatArray, p: Vec3): Vec3 {
        fun row(r: Int) = m[r] * p.x + m[4 + r] * p.y + m[8 + r] * p.z + m[12 + r]
        val w = row(3)
        return Vec3(row(0) / w, row(1) / w, w)
    }
}
