package offscript.stage.body

import offscript.core.Mark
import offscript.stage.body.Pose.Companion.pose
import offscript.stage.gl.Frame
import offscript.stage.gl.Vec3
import offscript.stage.gl.clamp01
import offscript.stage.gl.mix
import offscript.stage.gl.smooth
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** The moves, drawn as if every leap went to stage right. Moves to the left are mirrored. */
object Choreography {
    val ready = pose {
        pelvis(y = -.050, pitch = 3.0)
        chest(pitch = 5.0)
        head(pitch = -5.0)
        left(.15, -.49, -.07, .3)
        right(.17, -.48, -.03, .3)
        leftFoot(.13, z = -.07, out = 12.0)
        rightFoot(.17, z = .09, out = 22.0)
    }

    private val push = pose {
        turn(-34.0)
        pelvis(y = -.10, pitch = 8.0, roll = 9.0)
        chest(pitch = 12.0, yaw = -10.0, roll = 8.0)
        left(.34, -.33, .18, .4)
        right(.10, -.30, -.30, .3)
        leftFoot(.20, z = .34, toes = 35.0)
        rightFoot(.10, y = .20, z = -.20, toes = 10.0)
    }

    private val flight = pose {
        turn(-72.0)
        pelvis(y = .24, pitch = 4.0)
        chest(pitch = -6.0, yaw = 12.0)
        head(pitch = -8.0, yaw = 6.0)
        left(.10, .12, -.50, .5)
        right(.46, .05, .22, .5)
        leftFoot(.07, y = .52, z = .66, toes = 62.0)
        rightFoot(.05, y = .50, z = -.68, toes = 48.0)
    }

    private val high = pose {
        turn(-255.0)
        pelvis(y = .42)
        chest(pitch = -4.0)
        left(.30, .36, -.16, .4)
        right(.34, .34, -.10, .4)
        leftFoot(.10, y = .62, z = .30, toes = 60.0)
        rightFoot(.09, y = .46, z = -.16, toes = 55.0)
    }

    private fun landing(turn: Double) = pose {
        turn(turn)
        pelvis(y = -.20, z = .02, pitch = 16.0)
        chest(pitch = 16.0, roll = -4.0)
        head(pitch = -20.0)
        left(.34, -.26, .06, .4)
        right(.34, -.22, .12, .4)
        leftFoot(.12, y = .10, z = .46, toes = 50.0)
        rightFoot(.09, z = -.16)
    }

    private fun gather(turn: Double) = pose {
        turn(turn)
        pelvis(y = -.115, pitch = 8.0)
        chest(pitch = 9.0)
        head(pitch = -10.0)
        left(.22, -.42, -.03, .3)
        right(.24, -.40, .03, .3)
        leftFoot(.12, y = .02, z = .10, toes = 12.0, out = 10.0)
        rightFoot(.15, z = -.02, out = 16.0)
    }

    private fun passe(turn: Double, height: Double = .02) = pose {
        turn(turn)
        pelvis(y = height)
        chest(pitch = -2.0)
        head(pitch = -3.0)
        left(-.02, -.13, -.40, .2)
        right(-.02, -.10, -.42, .2)
        leftFoot(.03, y = .05, toes = 40.0)
        rightFoot(.12, y = .40, z = -.05, toes = 60.0, out = 40.0)
    }

    private val shield = pose {
        turn(10.0)
        pelvis(y = -.13, z = .07, pitch = -4.0)
        chest(pitch = -13.0, yaw = -10.0, roll = -5.0)
        head(yaw = 16.0, pitch = 12.0, roll = -6.0)
        left(.36, -.24, .14, .7)
        right(-.02, .20, -.34, .7)
        leftFoot(.16, z = .26, toes = 16.0, out = 18.0)
        rightFoot(.17, z = -.14, out = 10.0)
    }

    private val open = pose {
        turn(28.0)
        pelvis(y = -.01)
        chest(pitch = -9.0)
        head(pitch = -12.0)
        hands(.47, .13, -.06, .4)
        leftFoot(.10, out = 14.0)
        rightFoot(.12, z = .10, out = 24.0)
    }

    private val bent = pose {
        turn(30.0)
        pelvis(y = -.09, z = .13, pitch = 34.0)
        chest(pitch = 46.0)
        head(pitch = 26.0)
        left(-.13, -.26, -.24)
        right(.44, -.10, .16, .5)
        leftFoot(.10, z = -.10, out = 10.0)
        rightFoot(.12, z = .32, toes = 24.0, out = 20.0)
    }

    val upright = pose {
        pelvis(y = -.006)
        chest(pitch = 1.0)
        left(.10, -.51, -.03, .2)
        right(.10, -.51, -.03, .2)
        leftFoot(.095, out = 12.0)
        rightFoot(.095, out = 12.0)
    }

    val lookBack = pose {
        turn(-14.0)
        pelvis(y = -.012, yaw = -12.0)
        chest(pitch = 1.0, yaw = -32.0)
        head(yaw = -52.0, pitch = 2.0)
        left(.12, -.50, -.09, .2)
        right(.13, -.50, .03, .2)
        leftFoot(.10, out = 8.0)
        rightFoot(.11, z = .08, out = 34.0)
    }

    fun step() = Move(0.0 to ready, .055 to push, .185 to flight, .335 to landing(-46.0), .52 to gather(-14.0), .86 to ready)

    fun crossing() = Move(
        0.0 to ready, .05 to push, .19 to high, .335 to landing(-406.0), .53 to gather(-372.0), .88 to turnedReady(),
    )

    fun turnOnTheSpot() = Move(
        0.0 to ready, .06 to passe(-60.0), .15 to passe(-170.0, .05), .25 to passe(-300.0, .04), .35 to gather(-356.0), .68 to turnedReady(),
    )

    fun caughtAfter(move: Move) = Move(
        listOf(.0, .055, .185, .335).map { Key(it, move.at(it)) } + listOf(
            Key(.43, whole(move.at(.335), shield)),
            Key(.74, whole(move.at(.335), shield)),
            Key(1.10, whole(move.at(.335), ready)),
        ),
    )

    fun flinch() = Move(0.0 to ready, .10 to shield, .46 to shield, .82 to ready)

    fun bow() = Move(0.0 to ready, .55 to open, 1.15 to bent, 2.15 to bent, 2.9 to upright)

    private fun turnedReady() = ready.plus(Pose.TURN, -2 * PI)

    /** The same pose, with its turn counted from the nearest whole turn to [from]. */
    private fun whole(from: Pose, to: Pose): Pose = to.plus(Pose.TURN, if (from[Pose.TURN] < -PI) -2 * PI else 0.0)
}

/** The performer: which move is playing, where, and the small lag of the arms, chest and head behind it. */
class Dancer {
    private var move = Move(0.0 to Choreography.ready, .01 to Choreography.ready)
    private var time = 1.0
    private var fromX = 0.0
    private var toX = 0.0
    private var travel = .34
    private val loose = Choreography.ready.v.copyOf()
    private val speed = DoubleArray(Pose.SIZE)
    private var breath = 0.0

    var x = 0.0
        private set
    var joints: Joints = Skeleton.pose(Choreography.ready, Frame.WORLD)
        private set

    /** Height of the hips above the floor, for the camera and the sound of landing. */
    val lift: Double get() = joints.frames[0].origin.y - Build.HIP_HEIGHT

    fun leap(from: Mark, to: Mark, caught: Boolean, seconds: Double) {
        val steps = to.ordinal - from.ordinal
        val plain = when (kotlin.math.abs(steps)) {
            0 -> Choreography.turnOnTheSpot()
            1 -> Choreography.step()
            else -> Choreography.crossing()
        }
        val whole = if (caught) Choreography.caughtAfter(plain) else plain
        play(if (steps < 0) whole.mirrored() else whole)
        fromX = x
        toX = place(to)
        travel = seconds
    }

    fun flinch() = play(Choreography.flinch())

    fun bow() = play(Choreography.bow())

    fun change(to: Pose, seconds: Double) = play(Move(0.0 to Choreography.ready, seconds to to))

    fun stand(at: Mark) {
        x = place(at)
        fromX = x
        toX = x
    }

    private fun play(next: Move) {
        val current = Pose(loose.copyOf())
        val turns = kotlin.math.round(current[Pose.TURN] / (2 * PI)) * 2 * PI
        loose[Pose.TURN] -= turns
        move = next.startingFrom(Pose(loose.copyOf()))
        time = 0.0
    }

    fun update(dt: Double) {
        time += dt
        breath += dt
        val along = clamp01(time / travel)
        x = mix(fromX, toX, .55 * smooth(along) + .45 * (1 - (1 - along) * (1 - along)))
        val target = move.at(time)
        val steps = (dt / .004).toInt().coerceIn(1, 16)
        val h = dt / steps
        for (c in 0 until Pose.SIZE) {
            val stiff = LAG[c]
            if (stiff == 0.0) {
                loose[c] = target[c]
                continue
            }
            repeat(steps) {
                val pull = (target[c] - loose[c]) * stiff * stiff - speed[c] * 2 * .62 * stiff
                speed[c] += pull * h
                loose[c] += speed[c] * h
            }
        }
        val calm = min(1.0, time / move.seconds)
        val alive = Pose(loose.copyOf())
            .plus(Pose.PELVIS_Y, sin(breath * 1.9) * .004 * calm)
            .plus(Pose.CHEST_PITCH, sin(breath * 1.9 + .6) * .018 * calm)
            .plus(Pose.CHEST_ROLL, sin(breath * .83) * .014 * calm)
            .plus(Pose.HEAD_YAW, sin(breath * .61 + 1) * .07 * calm)
        joints = Skeleton.pose(alive, Frame.WORLD.at(Vec3(x, 0.0, 0.0)))
    }

    companion object {
        /** Metres between two marks. */
        const val SPACING = 1.95

        fun place(mark: Mark) = (mark.ordinal - 1) * SPACING

        private val LAG = DoubleArray(Pose.SIZE) {
            when (it) {
                in Pose.CHEST_YAW..Pose.CHEST_ROLL -> 46.0
                in Pose.HEAD_YAW..Pose.HEAD_ROLL -> 38.0
                in Pose.HAND_L until Pose.FOOT_L -> 34.0
                else -> 0.0
            }
        }
    }
}
