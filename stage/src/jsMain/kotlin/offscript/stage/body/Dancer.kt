package offscript.stage.body

import offscript.core.Mark
import offscript.stage.body.Pose.Companion.pose
import offscript.stage.gl.Frame
import offscript.stage.gl.Vec3
import offscript.stage.gl.approach
import offscript.stage.gl.clamp01
import offscript.stage.gl.mix
import offscript.stage.gl.smooth
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin

/** The moves, drawn as if every leap went to stage right. Moves to the left are mirrored. */
object Choreography {
    /** Light on the feet, like a goalkeeper before a penalty. */
    val ready = pose {
        pelvis(y = -.062, pitch = 5.0)
        chest(pitch = 7.0)
        head(pitch = -8.0)
        left(.14, -.43, -.17, .25)
        right(.16, -.42, -.13, .25)
        leftFoot(.12, z = -.07, out = 12.0)
        rightFoot(.16, z = .10, toes = 8.0, out = 22.0)
    }

    private val push = pose {
        turn(-38.0)
        pelvis(y = -.125, pitch = 10.0, roll = 10.0)
        chest(pitch = 13.0, yaw = -12.0, roll = 8.0)
        head(pitch = -10.0, yaw = -14.0)
        left(.20, -.36, .30, .4)
        right(.10, -.26, -.34, .3)
        leftFoot(.18, z = .38, toes = 42.0)
        rightFoot(.09, y = .22, z = -.24, toes = 14.0)
    }

    // ---- one mark away

    /** A split leap: front leg and opposite arm reach for the next mark. */
    private val split = pose {
        turn(-76.0)
        pelvis(y = .27, pitch = 2.0)
        chest(pitch = -9.0, yaw = 14.0)
        head(pitch = -7.0, yaw = 4.0)
        left(.04, .10, -.53, .3)
        right(.30, .06, .42, .4)
        leftFoot(.05, y = .56, z = .74, toes = 74.0)
        rightFoot(.04, y = .53, z = -.74, toes = 62.0)
    }

    /** Under the light: one leg shot out, one hand on the floor. */
    private val under = pose {
        turn(-66.0)
        pelvis(y = -.50, z = .10, pitch = -20.0)
        chest(pitch = 22.0, yaw = 10.0)
        head(pitch = 8.0)
        left(.16, -.50, .30, .6)
        right(.26, .24, -.30, .5)
        leftFoot(.16, y = .03, z = .22, toes = 48.0, out = 30.0)
        rightFoot(.05, y = .02, z = -.84, toes = -22.0)
    }

    private val underAndOut = pose {
        turn(-52.0)
        pelvis(y = -.42, z = -.05, pitch = 6.0)
        chest(pitch = 22.0)
        head(pitch = -14.0)
        left(.30, -.40, .16, .6)
        right(.26, -.10, -.36, .5)
        leftFoot(.16, y = .05, z = .38, toes = 56.0, out = 20.0)
        rightFoot(.09, z = -.44)
    }

    private fun star(wheel: Double, height: Double) = pose {
        turn(-10.0)
        wheel(wheel)
        pelvis(y = height)
        chest(pitch = -5.0)
        head(pitch = -8.0)
        left(.20, .49, -.04, .5)
        right(.22, .48, -.04, .5)
        leftFoot(.60, y = .33, z = .05, toes = 62.0, out = 20.0)
        rightFoot(.60, y = .33, z = -.02, toes = 62.0, out = 20.0)
    }

    // ---- across the stage

    private val high = pose {
        turn(-250.0)
        pelvis(y = .46)
        chest(pitch = -6.0)
        head(pitch = -6.0)
        left(.18, .44, -.16, .3)
        right(.22, .42, -.12, .3)
        leftFoot(.08, y = .66, z = .34, toes = 70.0)
        rightFoot(.07, y = .46, z = -.10, toes = 66.0)
    }

    private fun tucked(flip: Double, height: Double) = pose {
        turn(-82.0)
        flip(flip)
        pelvis(y = height, pitch = 22.0)
        chest(pitch = 40.0)
        head(pitch = 26.0)
        left(.02, -.34, -.38, .1)
        right(.02, -.34, -.38, .1)
        leftFoot(.09, y = height + .46, z = -.10, toes = 40.0)
        rightFoot(.09, y = height + .50, z = -.14, toes = 40.0)
    }

    // ---- on the spot

    private fun passe(turn: Double, height: Double = .02) = pose {
        turn(turn)
        pelvis(y = height)
        chest(pitch = -4.0)
        head(pitch = -4.0)
        left(-.04, -.10, -.42, .1)
        right(-.04, -.07, -.44, .1)
        leftFoot(.03, y = .06, toes = 48.0)
        rightFoot(.13, y = .43, z = -.05, toes = 66.0, out = 46.0)
    }

    private fun pencil(turn: Double) = pose {
        turn(turn)
        pelvis(y = .36)
        chest(pitch = -5.0)
        head(pitch = -8.0)
        left(-.06, .47, -.14, .1)
        right(-.06, .48, -.12, .1)
        leftFoot(.030, y = .34, z = .02, toes = 74.0)
        rightFoot(.030, y = .32, z = -.02, toes = 74.0)
    }

    /** Down under the light with the coat spread out, as if it had not been seen. */
    private val duck = pose {
        turn(-8.0)
        pelvis(y = -.60, z = .06, pitch = 24.0)
        chest(pitch = 40.0)
        head(pitch = -2.0)
        left(.26, -.44, -.22, .7)
        right(.28, -.44, -.18, .7)
        leftFoot(.17, y = .04, z = -.02, toes = 38.0, out = 34.0)
        rightFoot(.19, y = .05, z = .10, toes = 44.0, out = 38.0)
    }

    // ---- coming down

    private fun landing(turn: Double, wheel: Double = 0.0, flip: Double = 0.0) = pose {
        turn(turn)
        wheel(wheel)
        flip(flip)
        pelvis(y = -.225, z = .02, pitch = 18.0)
        chest(pitch = 18.0, roll = -4.0)
        head(pitch = -24.0)
        left(.36, -.20, .08, .5)
        right(.36, -.16, .14, .5)
        leftFoot(.11, y = .11, z = .48, toes = 54.0)
        rightFoot(.09, z = -.18)
    }

    private fun wide(wheel: Double) = pose {
        turn(-8.0)
        wheel(wheel)
        pelvis(y = -.21, pitch = 14.0)
        chest(pitch = 14.0)
        head(pitch = -18.0)
        left(.40, -.14, -.02, .5)
        right(.40, -.10, .02, .5)
        leftFoot(.30, y = .02, z = .02, toes = 10.0, out = 24.0)
        rightFoot(.28, z = .02, out = 28.0)
    }

    private fun gather(turn: Double, wheel: Double = 0.0, flip: Double = 0.0) = pose {
        turn(turn)
        wheel(wheel)
        flip(flip)
        pelvis(y = -.120, pitch = 9.0)
        chest(pitch = 10.0)
        head(pitch = -12.0)
        left(.22, -.40, -.08, .3)
        right(.24, -.38, -.02, .3)
        leftFoot(.12, y = .02, z = .08, toes = 14.0, out = 10.0)
        rightFoot(.15, z = -.02, out = 16.0)
    }

    /** For a player on a run: a landing that knows it is being watched. */
    private fun flourish(turn: Double, wheel: Double = 0.0, flip: Double = 0.0) = pose {
        turn(turn)
        wheel(wheel)
        flip(flip)
        pelvis(y = -.045, roll = -3.0)
        chest(pitch = -12.0, roll = -4.0, yaw = 8.0)
        head(pitch = -12.0, yaw = -12.0)
        left(.44, .06, .02, .4)
        right(.30, .40, -.10, .4)
        leftFoot(.10, z = .30, toes = 46.0)
        rightFoot(.12, z = -.06, out = 24.0)
    }

    // ---- caught

    private val shield = pose {
        turn(10.0)
        pelvis(y = -.15, z = .08, pitch = -5.0)
        chest(pitch = -14.0, yaw = -12.0, roll = -6.0)
        head(yaw = 18.0, pitch = 14.0, roll = -7.0)
        left(.34, -.22, .16, .8)
        right(-.03, .21, -.33, .8)
        leftFoot(.16, z = .28, toes = 18.0, out = 18.0)
        rightFoot(.17, z = -.15, out = 10.0)
    }

    private val surrender = pose {
        pelvis(y = -.075, z = .03, pitch = -2.0)
        chest(pitch = -5.0)
        head(pitch = 9.0, roll = 5.0)
        left(.13, .24, -.13, .5)
        right(.14, .25, -.11, .5)
        leftFoot(.13, z = -.02, out = -4.0)
        rightFoot(.14, z = .05, out = -2.0)
    }

    // ---- between the acts and after them

    /** Turned round to the player, for the first time since the curtain rose. */
    private val open = pose {
        turn(166.0)
        pelvis(y = -.01)
        chest(pitch = -9.0)
        head(pitch = -8.0)
        left(.46, .16, -.08, .4)
        right(.46, .22, -.06, .4)
        leftFoot(.10, out = 14.0)
        rightFoot(.12, z = .10, out = 24.0)
    }

    private val sweep = pose {
        turn(162.0)
        pelvis(y = -.04, z = .06, pitch = 12.0)
        chest(pitch = 14.0, yaw = 6.0)
        head(pitch = 2.0)
        left(.02, -.10, -.42, .3)
        right(.48, .14, .04, .5)
        leftFoot(.10, z = -.08, out = 10.0)
        rightFoot(.12, z = .28, toes = 26.0, out = 20.0)
    }

    private val bent = pose {
        turn(160.0)
        pelvis(y = -.09, z = .12, pitch = 26.0)
        chest(pitch = 32.0, yaw = 6.0)
        head(pitch = 6.0, yaw = 6.0)
        left(-.12, -.27, -.23)
        right(.46, .06, .16, .6)
        leftFoot(.10, z = -.12, out = 10.0)
        rightFoot(.12, z = .36, toes = 30.0, out = 20.0)
    }

    private val upright = pose {
        turn(170.0)
        pelvis(y = -.006)
        chest(pitch = 1.0)
        left(.10, -.51, -.03, .2)
        right(.10, -.51, -.03, .2)
        leftFoot(.095, out = 12.0)
        rightFoot(.095, out = 12.0)
    }

    /** Turned to face the leaps hanging in the air; drawn for a performer standing on the left. */
    val awe = pose {
        turn(-64.0)
        pelvis(y = -.012, pitch = -2.0)
        chest(pitch = -5.0, yaw = -6.0)
        head(pitch = -12.0, yaw = -8.0)
        left(.10, -.49, -.06, .2)
        right(.05, -.30, -.30, .4)
        leftFoot(.10, z = .10, out = 10.0)
        rightFoot(.10, z = -.06, out = 14.0)
    }

    private fun arrive(show: Boolean, turn: Double = 0.0, wheel: Double = 0.0, flip: Double = 0.0) =
        if (show) flourish(turn - 14, wheel, flip) else gather(turn - 14, wheel, flip)

    private fun settled(turn: Double = 0.0, wheel: Double = 0.0, flip: Double = 0.0): Pose =
        ready.plus(Pose.TURN, turn * PI / 180).plus(Pose.WHEEL, wheel * PI / 180).plus(Pose.FLIP, flip * PI / 180)

    /** The leaps for a distance of 0, 1 or 2 marks. [kind] picks one of three, [show] adds the flourish. */
    fun leap(marks: Int, kind: Int, show: Boolean): Move {
        val down = if (show) .56 else .52
        val end = if (show) 1.10 else .88
        return when (marks to kind % 3) {
            0 to 0 -> Move(
                0.0 to ready, .06 to passe(-60.0), .15 to passe(-170.0, .05), .25 to passe(-300.0, .04), .35 to arrive(show, -346.0),
                .72 to settled(-360.0),
            )
            0 to 1 -> Move(0.0 to ready, .10 to duck, .26 to duck, .50 to gather(0.0), .80 to ready)
            0 to 2 -> Move(
                0.0 to ready, .055 to gather(20.0), .17 to pencil(-190.0), .26 to pencil(-318.0), .36 to landing(-352.0),
                down + .04 to arrive(show, -346.0), end to settled(-360.0),
            )
            1 to 0 -> Move(0.0 to ready, .055 to push, .185 to split, .335 to landing(-46.0), down to arrive(show), end to ready)
            1 to 1 -> Move(0.0 to ready, .07 to push, .185 to under, .335 to underAndOut, down + .05 to arrive(show, -10.0), end + .04 to ready)
            1 to 2 -> Move(
                0.0 to ready, .05 to star(28.0, .02), .12 to star(120.0, .22), .19 to star(205.0, .28), .27 to star(300.0, .14), .335 to wide(356.0),
                down to arrive(show, 14.0, 360.0), end to settled(0.0, 360.0),
            )
            2 to 0 -> Move(0.0 to ready, .05 to push, .19 to high, .335 to landing(-406.0), down to arrive(show, -360.0), end to settled(-360.0))
            2 to 1 -> Move(
                0.0 to ready, .05 to push, .12 to tucked(90.0, .34), .19 to tucked(195.0, .50), .26 to tucked(290.0, .34), .335 to landing(-50.0, flip = 360.0),
                down to arrive(show, 0.0, flip = 360.0), end to settled(0.0, 0.0, 360.0),
            )
            else -> Move(
                0.0 to ready, .05 to star(24.0, .06), .12 to star(112.0, .34), .19 to star(200.0, .42), .27 to star(298.0, .20), .335 to wide(356.0),
                down to arrive(show, 14.0, 360.0), end to settled(0.0, 360.0),
            )
        }
    }

    fun caughtAfter(move: Move, kind: Int): Move {
        val landed = move.at(.335)
        val frozen = whole(landed, if (kind % 2 == 0) shield else surrender)
        return Move(
            listOf(.0, .055, .12, .19, .27, .335).map { Key(it, move.at(it)) } +
                listOf(Key(.43, frozen), Key(.74, frozen), Key(1.10, whole(landed, ready))),
        )
    }

    fun flinch() = Move(0.0 to ready, .10 to shield, .46 to shield, .82 to ready)

    fun bow() = Move(0.0 to ready, .50 to open, .80 to open, 1.20 to sweep, 1.62 to bent, 2.35 to bent, 3.1 to upright)

    /** The same pose, with its turns counted from the nearest whole turn to [from]. */
    private fun whole(from: Pose, to: Pose): Pose = Pose.ROUND.fold(to) { pose, c -> pose.plus(c, round(from[c] / (2 * PI)) * 2 * PI) }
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
    private var beat = 0.0
    private var gaze = 0.0
    private var calm = 1.0

    var x = 0.0
        private set
    var joints: Joints = Skeleton.pose(Choreography.ready, Frame.WORLD)
        private set

    /** Where the performer is going, or stands. */
    val bound: Double get() = toX

    /** Where the light is, for the eyes; beats per minute, for the feet; and how near the light is, from 0 to 1, for the nerves. */
    var light = 0.0
    var tempo = 0.0
    var nerves = 0.0

    /** True while the performer is off the floor between two marks. */
    val leaping: Boolean get() = leapt && time < travel
    private var leapt = false

    fun leap(from: Mark, to: Mark, caught: Boolean, seconds: Double, kind: Int = 0, show: Boolean = false) {
        val steps = to.ordinal - from.ordinal
        val plain = Choreography.leap(abs(steps), kind, show && !caught)
        val whole = if (caught) Choreography.caughtAfter(plain, kind) else plain
        play(if (steps < 0) whole.mirrored() else whole)
        toX = place(to)
        travel = seconds
        leapt = true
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
        for (c in Pose.ROUND) loose[c] -= round(loose[c] / (2 * PI)) * 2 * PI
        move = next.startingFrom(Pose(loose.copyOf()))
        time = 0.0
        // Whatever comes next starts where the performer is: a leap that was cut short still ends on its mark.
        fromX = x
        leapt = false
    }

    fun update(dt: Double) {
        time += dt
        breath += dt
        beat += dt * tempo / 60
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
                val pull = (target[c] - loose[c]) * stiff * stiff - speed[c] * 2 * .60 * stiff
                speed[c] += pull * h
                loose[c] += speed[c] * h
            }
        }
        calm += ((if (time > move.seconds) 1.0 else 0.0) - calm) * approach(6.0, dt)
        val seen = ((light - x) * -.34).coerceIn(-.75, .75) * calm
        gaze += (seen - gaze) * approach(9.0, dt)
        val bounce = if (tempo > 0) abs(sin(PI * beat)) * calm else 0.0
        val tense = nerves * calm
        val v = loose.copyOf()
        v[Pose.PELVIS_Y] += sin(breath * 1.9) * .003 * calm + bounce * .024 - .012 * min(1.0, tempo) * calm - tense * .055
        v[Pose.PELVIS_X] += sin(PI * beat) * .012 * calm * min(1.0, tempo)
        v[Pose.CHEST_PITCH] += sin(breath * 1.9 + .6) * .016 * calm + tense * .10
        v[Pose.CHEST_ROLL] += sin(breath * .83) * .012 * calm + sin(PI * beat) * .020 * calm * min(1.0, tempo)
        v[Pose.CHEST_YAW] += gaze * .25
        v[Pose.HEAD_YAW] += gaze + sin(breath * .61 + 1) * .05 * calm
        v[Pose.HEAD_PITCH] -= tense * .10
        for (hand in listOf(Pose.HAND_L, Pose.HAND_R)) {
            v[hand + 1] += bounce * .020 + tense * .10
            v[hand + 2] -= tense * .06
        }
        // The heels lift with each bounce, so the feet stay on the floor.
        for (foot in listOf(Pose.FOOT_L, Pose.FOOT_R)) v[foot + 3] += max(0.0, bounce - .25) * .16
        joints = Skeleton.pose(Pose(v), Frame.WORLD.at(Vec3(x, 0.0, 0.0)))
    }

    companion object {
        /** Metres between two marks. */
        const val SPACING = 1.95

        fun place(mark: Mark) = (mark.ordinal - 1) * SPACING

        private val LAG = DoubleArray(Pose.SIZE) {
            when (it) {
                in Pose.CHEST_YAW..Pose.CHEST_ROLL -> 48.0
                in Pose.HEAD_YAW..Pose.HEAD_ROLL -> 38.0
                in Pose.HAND_L until Pose.FOOT_L -> 32.0
                else -> 0.0
            }
        }
    }
}
