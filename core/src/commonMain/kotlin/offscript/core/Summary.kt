package offscript.core

import kotlinx.serialization.Serializable

/** What a run comes to, for the last page of the script and the board. */
@Serializable
data class Summary(
    val score: Int,
    val moves: Int,
    val written: Int,
    val offScript: Int,
    val letGo: Int,
    val longestRun: Int,
    val habit: Habit?,
) {
    /** How many of these moves a guess by luck would have got right. */
    val luck: Int get() = (moves + 1) / Mark.SIZE

    companion object {
        fun of(beats: List<Beat>): Summary {
            var run = 0
            var longest = 0
            for (beat in beats) {
                run = if (beat.offScript && !beat.caught) run + 1 else 0
                longest = maxOf(longest, run)
            }
            return Summary(
                score = beats.sumOf { it.points },
                moves = beats.count { !it.waited },
                written = beats.count { it.written },
                offScript = beats.count { it.offScript },
                letGo = beats.count { it.letGo },
                longestRun = longest,
                habit = Habit.strongest(beats),
            )
        }
    }
}
