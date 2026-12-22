package offscript.core

import kotlinx.serialization.Serializable

/** What the machine noticed: [times] out of [chances] occasions. */
@Serializable
data class Habit(val kind: Kind, val times: Int, val chances: Int) {
    @Serializable
    sealed interface Kind {
        /** After standing on [first], goes to [then]. */
        @Serializable
        data class After(val first: Mark, val then: Mark) : Kind

        /** Prefers one mark, whatever came before. */
        @Serializable
        data class Favourite(val mark: Mark) : Kind

        /** Goes to the mark where the light has just been. */
        @Serializable
        data object FollowsLight : Kind

        /** Leaves a mark and comes straight back to it. */
        @Serializable
        data object ThereAndBack : Kind

        /** Keeps going round in the same order. */
        @Serializable
        data object GoesRound : Kind

        /** Hardly ever uses the same mark twice running. [times] counts the moves away. */
        @Serializable
        data object NeverStays : Kind
    }

    companion object {
        /** The chance that a player choosing by luck would be accused of any habit at all. */
        const val FALSE_ALARM = 0.05
        private const val FEWEST_CASES = 6

        /**
         * The strongest habit that luck does not explain, or null.
         *
         * Every candidate is compared with what luck gives, and the bar is raised by the number of candidates, so an
         * unreadable player is told so instead of being given a pattern that is not there.
         */
        fun strongest(beats: List<Beat>): Habit? {
            val steps = beats.filter { it.move != null }
            val moves = steps.mapNotNull { it.move }
            val found = mutableListOf<Pair<Habit, Double>>()
            var tested = 0

            fun test(kind: Kind, times: Int, chances: Int, luck: Double) {
                tested++
                if (chances >= FEWEST_CASES) found += Habit(kind, times, chances) to atLeast(times, chances, luck)
            }
            val pairs = moves.zipWithNext()
            for (first in Mark.entries) {
                val next = pairs.filter { it.first == first }.map { it.second }
                for (then in Mark.entries) test(Kind.After(first, then), next.count { it == then }, next.size, THIRD)
            }
            for (mark in Mark.entries) test(Kind.Favourite(mark), moves.count { it == mark }, moves.size, THIRD)
            val afterLight = steps.zipWithNext()
            test(Kind.FollowsLight, afterLight.count { (a, b) -> b.move == a.light }, afterLight.size, THIRD)
            test(Kind.NeverStays, pairs.count { it.first != it.second }, pairs.size, 2 * THIRD)
            val triples = moves.windowed(3).filter { it[0] != it[1] }
            test(Kind.ThereAndBack, triples.count { it[2] == it[0] }, triples.size, THIRD)
            test(Kind.GoesRound, triples.count { it[2] != it[0] && it[2] != it[1] }, triples.size, THIRD)

            return found.filter { it.second <= FALSE_ALARM / tested }.minByOrNull { it.second }?.first
        }

        private const val THIRD = 1.0 / 3

        /** The chance of [times] or more successes in [chances] tries when each succeeds with probability [p]. */
        internal fun atLeast(times: Int, chances: Int, p: Double): Double {
            var term = 1.0
            repeat(chances) { term *= 1 - p }
            var below = 0.0
            for (k in 0 until times) {
                below += term
                term *= (chances - k).toDouble() / (k + 1) * p / (1 - p)
            }
            return (1 - below).coerceIn(0.0, 1.0)
        }
    }
}
