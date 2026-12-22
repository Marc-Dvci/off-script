package offscript.stage.body

import offscript.stage.gl.Frame
import offscript.stage.gl.Mat4
import offscript.stage.gl.Vec3
import offscript.stage.gl.clamp01
import offscript.stage.gl.radians
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

/** The bones that move the performer. The order is the order of the matrices in the shader. */
enum class Bone(val parent: Int) {
    PELVIS(-1), SPINE(0), CHEST(1), HEAD(2),
    UPPER_ARM_L(2), FOREARM_L(4), HAND_L(5),
    UPPER_ARM_R(2), FOREARM_R(7), HAND_R(8),
    THIGH_L(0), SHIN_L(10), FOOT_L(11),
    THIGH_R(0), SHIN_R(13), FOOT_R(14),
}

/** Lengths of the performer, in metres. The legs are a little long, as in a fashion drawing. */
object Build {
    const val HIP_HEIGHT = 0.98
    const val HIP_WIDTH = 0.092
    const val THIGH = 0.455
    const val SHIN = 0.445
    const val ANKLE = 0.075
    const val SPINE = 0.14
    const val CHEST = 0.21
    const val SHOULDER_UP = 0.150
    const val SHOULDER_OUT = 0.160
    const val NECK = 0.240
    const val UPPER_ARM = 0.285
    const val FOREARM = 0.255
    const val HAND = 0.17
}

/** One foot or hand on the end of a limb. */
class Joints(val frames: Array<Frame>, val feet: List<Vec3>)

object Skeleton {
    /** The figure as it was sculpted: upright, with the arms held away from the body. */
    val bind: Array<Frame> = pose(Pose.sculpted(), Frame.WORLD).frames

    fun matrices(joints: Joints): FloatArray {
        val out = FloatArray(16 * Bone.entries.size)
        for (i in bind.indices) Mat4.skin(bind[i], joints.frames[i], out, i * 16)
        return out
    }

    /** Places every bone for a pose, on a spot of the stage. */
    fun pose(p: Pose, stage: Frame): Joints {
        val root = stage.turned(p[Pose.TURN], 0.0, 0.0)
        val pelvis = root.turned(p[Pose.PELVIS_YAW], p[Pose.PELVIS_PITCH], p[Pose.PELVIS_ROLL])
            .at(root.point(Vec3(p[Pose.PELVIS_X], Build.HIP_HEIGHT + p[Pose.PELVIS_Y], p[Pose.PELVIS_Z])))
        val spine = pelvis.turned(p[Pose.CHEST_YAW] * .4, p[Pose.CHEST_PITCH] * .4, p[Pose.CHEST_ROLL] * .4)
        val chest = pelvis.turned(p[Pose.CHEST_YAW], p[Pose.CHEST_PITCH], p[Pose.CHEST_ROLL])
            .at(spine.at(pelvis.point(Vec3(0.0, .06, 0.0))).point(Vec3(0.0, Build.SPINE + Build.CHEST - .06, 0.0)))
        val neck = chest.point(Vec3(0.0, Build.NECK, 0.0))
        val head = chest.turned(p[Pose.HEAD_YAW], p[Pose.HEAD_PITCH], p[Pose.HEAD_ROLL]).at(neck)

        val frames = arrayOfNulls<Frame>(Bone.entries.size)
        frames[Bone.PELVIS.ordinal] = pelvis
        frames[Bone.SPINE.ordinal] = spine.at(pelvis.point(Vec3(0.0, .06, 0.0)))
        frames[Bone.CHEST.ordinal] = chest
        frames[Bone.HEAD.ordinal] = head
        val feet = mutableListOf<Vec3>()
        for (side in listOf(-1.0, 1.0)) {
            val arm = if (side < 0) Bone.UPPER_ARM_L.ordinal else Bone.UPPER_ARM_R.ordinal
            val hand = if (side < 0) Pose.HAND_L else Pose.HAND_R
            val shoulder = chest.point(Vec3(side * Build.SHOULDER_OUT, Build.SHOULDER_UP, 0.0))
            val reach = shoulder + chest.direction(Vec3(p[hand] * side, p[hand + 1], p[hand + 2]))
            val pole = chest.direction(Vec3(side * .55, -.35, 1.0))
            val elbow = bend(shoulder, reach, Build.UPPER_ARM, Build.FOREARM, pole)
            val wrist = elbow + (reach - elbow).normalized() * Build.FOREARM
            val along = (wrist - elbow).normalized()
            val out = chest.direction(Vec3(side * .45, .12, 0.0))
            frames[arm] = Frame.bone(shoulder, elbow, -pole)
            frames[arm + 1] = Frame.bone(elbow, wrist, -pole)
            frames[arm + 2] = Frame.bone(wrist, wrist + (along + out * p[hand + 3]).normalized() * Build.HAND, -pole)

            val leg = if (side < 0) Bone.THIGH_L.ordinal else Bone.THIGH_R.ordinal
            val foot = if (side < 0) Pose.FOOT_L else Pose.FOOT_R
            val hip = pelvis.point(Vec3(side * Build.HIP_WIDTH, -.03, 0.0))
            val ankle = root.point(Vec3(p[foot] * side, Build.ANKLE + p[foot + 1], p[foot + 2]))
            val facing = root.turned(-side * p[foot + 4], 0.0, 0.0)
            val forward = (pelvis.direction(Vec3.FORWARD) + facing.direction(Vec3.FORWARD)) * .5
            val knee = bend(hip, ankle, Build.THIGH, Build.SHIN, forward + pelvis.right * (side * .12))
            val heel = knee + (ankle - knee).normalized() * Build.SHIN
            frames[leg] = Frame.bone(hip, knee, forward)
            frames[leg + 1] = Frame.bone(knee, heel, forward)
            frames[leg + 2] = facing.turned(0.0, p[foot + 3], 0.0).at(heel)
            feet += heel
        }
        val whole = frames.map { it!! }
        if (p[Pose.WHEEL] == 0.0 && p[Pose.FLIP] == 0.0) return Joints(whole.toTypedArray(), feet)
        val pivot = pelvis.point(Vec3(0.0, .10, 0.0))

        fun turned(v: Vec3) = v.around(root.right, -p[Pose.FLIP]).around(root.back, -p[Pose.WHEEL])
        return Joints(
            whole.map { Frame(pivot + turned(it.origin - pivot), turned(it.right), turned(it.up), turned(it.back)) }.toTypedArray(),
            feet.map { pivot + turned(it - pivot) },
        )
    }

    /** Where the elbow or knee goes so that a limb of two bones reaches [c] from [a], bending towards [pole]. */
    private fun bend(a: Vec3, c: Vec3, first: Double, second: Double, pole: Vec3): Vec3 {
        val reach = c - a
        val distance = reach.length.coerceIn(.12, (first + second) * .9995)
        val along = reach.normalized()
        val side = (pole - along * (pole dot along)).normalized()
        val angle = acos(((first * first + distance * distance - second * second) / (2 * first * distance)).coerceIn(-1.0, 1.0))
        return a + along * (cos(angle) * first) + side * (sin(angle) * first)
    }
}

/**
 * One position of the body as a row of numbers, so that poses can be mixed.
 *
 * Feet are given from the middle of the mark, hands from the shoulder, both with x pointing away from the body.
 */
class Pose(val v: DoubleArray) {
    operator fun get(i: Int) = v[i]

    /** The same pose seen in a mirror, for moves to the other side. */
    fun mirrored(): Pose {
        val out = v.copyOf()
        for (i in listOf(TURN, PELVIS_X, PELVIS_YAW, PELVIS_ROLL, CHEST_YAW, CHEST_ROLL, HEAD_YAW, HEAD_ROLL, WHEEL)) out[i] = -v[i]
        for (i in 0 until HAND_SIZE) {
            out[HAND_L + i] = v[HAND_R + i]
            out[HAND_R + i] = v[HAND_L + i]
        }
        for (i in 0 until FOOT_SIZE) {
            out[FOOT_L + i] = v[FOOT_R + i]
            out[FOOT_R + i] = v[FOOT_L + i]
        }
        return Pose(out)
    }

    fun mixed(other: Pose, t: Double) = Pose(DoubleArray(SIZE) { v[it] + (other.v[it] - v[it]) * t })

    fun plus(channel: Int, amount: Double) = Pose(v.copyOf().also { it[channel] += amount })

    companion object {
        const val TURN = 0
        const val PELVIS_X = 1
        const val PELVIS_Y = 2
        const val PELVIS_Z = 3
        const val PELVIS_YAW = 4
        const val PELVIS_PITCH = 5
        const val PELVIS_ROLL = 6
        const val CHEST_YAW = 7
        const val CHEST_PITCH = 8
        const val CHEST_ROLL = 9
        const val HEAD_YAW = 10
        const val HEAD_PITCH = 11
        const val HEAD_ROLL = 12
        const val HAND_L = 13
        const val HAND_R = 17
        const val HAND_SIZE = 4
        const val FOOT_L = 21
        const val FOOT_R = 26
        const val FOOT_SIZE = 5

        /** The whole figure turned round its hips: like a cartwheel to stage right, and head over heels forwards. */
        const val WHEEL = 31
        const val FLIP = 32
        const val SIZE = 33

        /** The channels that may turn all the way round. */
        val ROUND = intArrayOf(TURN, WHEEL, FLIP)

        fun sculpted() = pose {
            hands(x = .36, y = -.39, z = 0.0)
            feet(x = .096)
        }

        fun pose(build: Builder.() -> Unit) = Pose(Builder().apply(build).v)
    }

    /** Angles in degrees, lengths in metres. */
    class Builder {
        val v = DoubleArray(SIZE)

        fun turn(degrees: Double) {
            v[TURN] = radians(degrees)
        }

        fun wheel(degrees: Double) {
            v[WHEEL] = radians(degrees)
        }

        fun flip(degrees: Double) {
            v[FLIP] = radians(degrees)
        }

        fun pelvis(x: Double = 0.0, y: Double = 0.0, z: Double = 0.0, yaw: Double = 0.0, pitch: Double = 0.0, roll: Double = 0.0) {
            v[PELVIS_X] = x
            v[PELVIS_Y] = y
            v[PELVIS_Z] = z
            v[PELVIS_YAW] = radians(yaw)
            v[PELVIS_PITCH] = radians(pitch)
            v[PELVIS_ROLL] = radians(roll)
        }

        fun chest(yaw: Double = 0.0, pitch: Double = 0.0, roll: Double = 0.0) {
            v[CHEST_YAW] = radians(yaw)
            v[CHEST_PITCH] = radians(pitch)
            v[CHEST_ROLL] = radians(roll)
        }

        fun head(yaw: Double = 0.0, pitch: Double = 0.0, roll: Double = 0.0) {
            v[HEAD_YAW] = radians(yaw)
            v[HEAD_PITCH] = radians(pitch)
            v[HEAD_ROLL] = radians(roll)
        }

        fun hands(x: Double, y: Double, z: Double, open: Double = 0.0) {
            left(x, y, z, open)
            right(x, y, z, open)
        }

        fun left(x: Double, y: Double, z: Double, open: Double = 0.0) = put(HAND_L, x, y, z, open)

        fun right(x: Double, y: Double, z: Double, open: Double = 0.0) = put(HAND_R, x, y, z, open)

        fun feet(x: Double, y: Double = 0.0, z: Double = 0.0, toes: Double = 0.0, out: Double = 0.0) {
            leftFoot(x, y, z, toes, out)
            rightFoot(x, y, z, toes, out)
        }

        fun leftFoot(x: Double, y: Double = 0.0, z: Double = 0.0, toes: Double = 0.0, out: Double = 0.0) =
            put(FOOT_L, x, y, z, radians(toes), radians(out))

        fun rightFoot(x: Double, y: Double = 0.0, z: Double = 0.0, toes: Double = 0.0, out: Double = 0.0) =
            put(FOOT_R, x, y, z, radians(toes), radians(out))

        private fun put(at: Int, vararg numbers: Double) = numbers.forEachIndexed { i, n -> v[at + i] = n }
    }
}

/** A pose at a moment of a move, in seconds. */
class Key(val at: Double, val pose: Pose)

/** Poses in order, mixed so that every joint keeps its speed through each one. */
class Move(private val keys: List<Key>) {
    constructor(vararg keys: Pair<Double, Pose>) : this(keys.map { Key(it.first, it.second) })

    val seconds = keys.last().at

    fun mirrored() = Move(keys.map { Key(it.at, it.pose.mirrored()) })

    fun startingFrom(pose: Pose) = Move(listOf(Key(keys[0].at, pose)) + keys.drop(1))

    fun at(time: Double): Pose {
        if (time <= keys.first().at) return keys.first().pose
        if (time >= seconds) return keys.last().pose
        val i = keys.indexOfLast { it.at <= time }
        val a = keys[i]
        val b = keys[i + 1]
        val span = b.at - a.at
        val t = clamp01((time - a.at) / span)
        val before = keys.getOrNull(i - 1)
        val after = keys.getOrNull(i + 2)
        val h1 = 2 * t * t * t - 3 * t * t + 1
        val h2 = t * t * t - 2 * t * t + t
        val h3 = -2 * t * t * t + 3 * t * t
        val h4 = t * t * t - t * t
        return Pose(
            DoubleArray(Pose.SIZE) { c ->
                val leaving = if (before == null) 0.0 else (b.pose[c] - before.pose[c]) / (b.at - before.at) * span
                val arriving = if (after == null) 0.0 else (after.pose[c] - a.pose[c]) / (after.at - a.at) * span
                h1 * a.pose[c] + h2 * leaving + h3 * b.pose[c] + h4 * arriving
            },
        )
    }
}
