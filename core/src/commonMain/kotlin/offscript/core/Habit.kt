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
        /**
         * The most often that a player choosing by luck may be told a habit. The bar for each candidate comes from it as if
         * its occasions were fixed in advance. They are not quite, because a run depends on its own moves, so the limit is
         * also checked by playing out thousands of such players at different speeds.
         */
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
            // Beat by beat, waits included: the light that counts is the last one, even if it found the player waiting.
            val afterLight = beats.zipWithNext().filter { it.second.move != null }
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
            // From the top down, so that the smallest chances keep their size and stay in order.
            var term = 1.0
            for (i in 1..times) term *= (chances - times + i).toDouble() / i * p
            repeat(chances - times) { term *= 1 - p }
            var sum = 0.0
            for (k in times..chances) {
                sum += term
                term *= (chances - k).toDouble() / (k + 1) * p / (1 - p)
            }
            return sum.coerceAtMost(1.0)
        }
    }
}
