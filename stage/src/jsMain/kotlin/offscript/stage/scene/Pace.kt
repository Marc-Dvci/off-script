package offscript.stage.scene

import offscript.stage.body.Sculpt
import kotlin.math.abs

/** How finely the stage is drawn. */
class Detail(
    /** The share of the screen's points across that the picture has, and the share of those that the stage is worked out in. */
    val screen: Double = 1.0,
    val scale: Double = 1.0,
    /** The care taken with the haze and with what lies out of focus. */
    val fine: Boolean = false,
    /** How finely the performer is modelled, and how many samples smooth each outline. */
    val body: Sculpt.Care = Sculpt.Care.FULL,
    val samples: Int = 4,
    /** How many times smaller the rays round the words are worked out. */
    val rays: Int = 3,
    /** Leaves out what the show can do without: reflections, and the dust in the light. */
    val bare: Boolean = false,
) {
    /** The share of the screen's points across that the stage is worked out in. */
    val share: Double get() = screen * scale
}

/**
 * Keeps the show fluid on any computer. It watches how long each picture takes and moves along a ladder of details: the haze
 * gives way before the sharpness does, and everything comes back when the computer has time again.
 */
class Pace {
    /** Where the show is on the ladder, and where it is between the acts, when every leap of act one hangs in the air. */
    private var rung = 0
    private var crowdedRung = 0

    /** Whether the copies fill the stage. */
    var crowded = false
        set(value) {
            if (field != value) count()
            field = value
        }

    private var frames = 0
    private var slow = 0
    private var steady = 0
    private var time = 0.0

    /** Seconds without trouble, how many of them the next rung up waits for, and how long the last try has lasted. */
    private var calm = 0.0
    private var patience = FIRST_TRY
    private var trial = -1.0

    /** Some browsers draw 30 pictures a second to save the battery, and fewer pixels do not change that. */
    private var capped = false
    private var drops = 0
    private var beforeDrops = 0
    private var held = false

    /** The first pictures wait for everything else that a page does when it opens, and say little about the rest. */
    private var grace = 1.0

    val detail: Detail get() = LADDER[if (crowded) maxOf(rung, crowdedRung) else rung]

    /** Starts where a picture that takes [milliseconds] in full detail would be on time. */
    fun start(milliseconds: Double) {
        fun first(cost: List<Double>) = cost.indexOfFirst { milliseconds * it <= ON_TIME }.takeIf { it >= 0 } ?: LADDER.lastIndex
        rung = first(COST)
        crowdedRung = first(CROWDED_COST)
    }

    /** Stays on one rung, for tests and pictures. */
    fun hold(at: Int) {
        rung = at.coerceIn(LADDER.indices)
        crowdedRung = rung
        held = true
    }

    /** After each picture: how long it took, and whether anybody is playing. */
    fun watch(seconds: Double, playing: Boolean) {
        // A gap this long is a hidden window, not a slow picture.
        if (held || seconds > HIDDEN) return
        grace -= seconds
        if (grace > 0) return
        frames++
        time += seconds
        calm += seconds
        if (trial >= 0) trial += seconds
        if (seconds > if (capped) LATE_CAPPED else LATE) slow++
        if (abs(seconds - 1 / 30.0) < .003) steady++
        // Far too slow is clear after a few pictures; a little too slow takes longer to be sure of.
        val hopeless = seconds > .1 && slow >= 5
        if (hopeless || slow > MOST_LATE) {
            lower(if (hopeless) 2 else 1)
        } else if (frames >= 60) {
            if (capped && time / frames < .025) capped = false
            if (slow > 3) calm = 0.0
            if (steady < 48) drops = 0
            count()
        }
        if (trial > TRIAL) {
            trial = -1.0
            patience = FIRST_TRY
            crowdedRung = (crowdedRung - 1).coerceAtLeast(rung)
        }
        // Only while nobody plays, so that a player never sees the picture change for a try.
        if (!playing && rung > 0 && calm > patience) {
            rung--
            calm = 0.0
            trial = 0.0
            count()
        }
    }

    private fun lower(by: Int) {
        if (crowded) {
            crowdedRung = (maxOf(rung, crowdedRung) + by).coerceAtMost(LADDER.lastIndex)
            return count()
        }
        if (trial >= 0) {
            // It was too early. The next try waits twice as long.
            patience = (patience * 2).coerceAtMost(LAST_TRY)
            trial = -1.0
        }
        if (drops == 0) beforeDrops = rung
        drops = if (steady > frames * .8) drops + 1 else 0
        if (drops == 3) {
            capped = true
            drops = 0
            rung = beforeDrops
        } else {
            rung = (rung + by).coerceAtMost(LADDER.lastIndex)
        }
        calm = 0.0
        count()
    }

    private fun count() {
        frames = 0
        slow = 0
        steady = 0
        time = 0.0
    }

    private companion object {
        val LADDER = listOf(
            Detail(fine = true, rays = 2), Detail(), Detail(scale = .85), Detail(scale = .70), Detail(scale = .55, body = Sculpt.Care.COPY),
            Detail(scale = .45, body = Sculpt.Care.COPY), Detail(scale = .35, body = Sculpt.Care.COPY, rays = 4),
            // For a computer without a graphics card, where the processor draws every point.
            Detail(screen = .5, scale = .6, body = Sculpt.Care.BLURRED, samples = 0, rays = 4, bare = true),
        )

        /** What a picture costs on each rung, against the first. Measured on a graphics chip with two compute units. */
        val COST = listOf(1.0, .84, .64, .51, .37, .29, .24, .13)
        val CROWDED_COST = listOf(1.65, 1.10, .92, .77, .60, .52, .47, .28)

        /** Milliseconds that leave a little room before the next picture of a 60 Hz screen. */
        const val ON_TIME = 14.0

        /** Seconds after which a picture is late, on a 60 Hz screen and in a browser that saves the battery, and how many of 60 may be. */
        const val LATE = 1 / 48.0
        const val LATE_CAPPED = 1 / 22.0
        const val MOST_LATE = 14

        /** Seconds after which a missing picture means that nobody can see the window. */
        const val HIDDEN = 2.0
        const val FIRST_TRY = 6.0
        const val LAST_TRY = 600.0
        const val TRIAL = 4.0
    }
}
