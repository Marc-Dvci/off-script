package offscript.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExperienceTest {
    @Test
    fun before_the_first_move_all_marks_are_alike_and_reading_does_not_change_memory() {
        val experience = Experience()
        val first = experience.opinion()
        assertValid(first)
        first.forEach { assertTrue(abs(it - 1.0 / 3) < 1e-15, "$it") }
        assertContentEquals(first, experience.opinion())
        assertContentEquals(first, Experience().opinion())
    }

    @Test
    fun chances_stay_finite_positive_and_normalised_through_full_runs() {
        val dice = Dice(873)
        repeat(16) { run ->
            val experience = Experience()
            val reader = Reader()
            repeat(134) { turn ->
                val opinion = experience.opinion()
                val reading = reader.read().chances.toDoubleArray()
                assertValid(opinion)
                assertValid(reading)
                assertTrue(reading.all { it >= .01 })
                val move = when (run % 4) {
                    0 -> Mark.LEFT
                    1 -> Mark.entries[turn % Mark.SIZE]
                    else -> Mark.entries[dice.nextInt(Mark.SIZE)]
                }
                val light = if (run % 4 == 2) move else Mark.entries[dice.nextInt(Mark.SIZE)]
                experience.observe(move, light)
                reader.observe(move, light)
            }
        }
    }

    @Test
    fun every_naming_gives_the_same_experience_for_a_full_run() {
        val namings = listOf(
            listOf(0, 1, 2), listOf(0, 2, 1), listOf(1, 0, 2),
            listOf(1, 2, 0), listOf(2, 0, 1), listOf(2, 1, 0),
        )
        val dice = Dice(42)
        val run = List(133) { Mark.entries[dice.nextInt(3)] to Mark.entries[dice.nextInt(3)] }
        for (naming in namings) {
            val one = Experience()
            val other = Experience()
            for ((move, light) in run) {
                val a = one.opinion()
                val b = other.opinion()
                for (mark in Mark.entries) assertTrue(abs(a[mark.ordinal] - b[naming[mark.ordinal]]) < 1e-12)
                one.observe(move, light)
                other.observe(Mark.entries[naming[move.ordinal]], Mark.entries[naming[light.ordinal]])
            }
        }
    }

    @Test
    fun experience_remembers_the_move_and_the_light_separately() {
        val experience = Experience()
        experience.observe(Mark.LEFT, Mark.MIDDLE)
        val expected = listOf(0.32653239254550925, 0.357451891830708, 0.3160157156237827)
        experience.opinion().forEachIndexed { index, chance -> assertTrue(abs(chance - expected[index]) < 1e-12) }
        val swapped = Experience()
        swapped.observe(Mark.MIDDLE, Mark.LEFT)
        assertTrue(experience.opinion().indices.any { abs(experience.opinion()[it] - swapped.opinion()[it]) > 1e-6 })
    }

    @Test
    fun waiting_before_or_after_a_move_does_not_change_the_reading() {
        val show = Show(19)
        val reader = Reader()
        assertEquals(reader.read().confidence, show.cue.confidence)
        show.advance(show.cue.closesAt)
        assertEquals(reader.read().confidence, show.cue.confidence)
        val light = show.cue.light
        show.press(Mark.LEFT, show.cue.opensAt)
        reader.observe(Mark.LEFT, light)
        assertEquals(reader.read().confidence, show.cue.confidence)
        show.advance(show.cue.closesAt)
        assertEquals(reader.read().confidence, show.cue.confidence)
    }

    private fun assertValid(chances: DoubleArray) {
        assertEquals(Mark.SIZE, chances.size)
        assertTrue(chances.all { it.isFinite() && it > 0.0 && it <= 1.0 }, chances.toList().toString())
        assertTrue(abs(chances.sum() - 1.0) < 1e-12, chances.toList().toString())
    }
}
