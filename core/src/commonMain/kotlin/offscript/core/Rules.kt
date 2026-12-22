package offscript.core

import kotlinx.serialization.Serializable

/** Timings in milliseconds and points. One run lasts [actOneMs] + [actTwoMs] on the clock, plus the interval. */
data class Rules(
    val actOneMs: Int = 25_000,
    val actTwoMs: Int = 20_000,
    /** From one move to the next: the leap itself. */
    val travelMs: Int = 340,
    /** Extra time lost in the light. */
    val caughtMs: Int = 420,
    /** How long the light waits for a move, at the start and end of each act. */
    val patienceOneMs: IntRange = 1_600..2_400,
    val patienceTwoMs: IntRange = 900..1_500,
    /** In act one, a read at least this sure is hidden: the light goes somewhere else. */
    val hideAbove: Double = 0.42,
    val points: Int = 100,
    val fastestBonus: Int = 50,
    /** Moves in act two count this many times, because the light no longer holds back. */
    val actTwoFactor: Int = 2,
    /** Waits in a row after which the player is taken to have walked away. */
    val waitsToLeave: Int = 3,
) {
    init {
        // A take is written with gaps of at most a minute.
        require(actOneMs + patienceOneMs.last <= 60_000 && actTwoMs + patienceTwoMs.last <= 60_000) { "An act lasts at most a minute" }
    }

    /** Act two has its own stretch of the clock, so a last late move in act one never overlaps it. */
    val actTwoStartsAt: Int get() = actOneMs + patienceOneMs.last + travelMs + caughtMs
    val endsAt: Int get() = actTwoStartsAt + actTwoMs
}

@Serializable
enum class Act { ONE, TWO }

enum class Phase { ACT_ONE, INTERVAL, ACT_TWO, CURTAIN, LEFT }
