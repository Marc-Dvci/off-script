package offscript.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReaderTest {
    /** The share of moves written by the machine in act two, over many runs. */
    private fun read(player: Player, runs: Int = 120): Double {
        val beats = (1..runs).flatMap { Players.play(player, it).beats }.filter { it.act == Act.TWO && !it.waited }
        return beats.count { it.written }.toDouble() / beats.size
    }

    @Test
    fun a_player_who_chooses_by_luck_is_read_a_third_of_the_time() {
        assertTrue(abs(read(Players.luck, 300) - 1.0 / 3) < .025)
    }

    @Test
    fun a_player_who_goes_round_is_read_most_of_the_time() {
        assertTrue(read(Players.mostly(.7, Players.goesRound)) > .70)
    }

    @Test
    fun a_player_who_goes_there_and_back_is_read_most_of_the_time() {
        assertTrue(read(Players.mostly(.7, Players.thereAndBack)) > .70)
    }

    @Test
    fun a_player_who_follows_the_light_is_read_more_than_half_of_the_time() {
        assertTrue(read(Players.mostly(.6, Players.followsLight)) > .58)
    }

    @Test
    fun a_repeated_pattern_of_four_is_found() {
        assertTrue(read(Players.mostly(.8, Players.fourInARow)) > .58)
    }

    @Test
    fun a_player_who_never_stays_put_leaves_only_two_choices() {
        assertTrue(read(Players.neverStays) in 0.44..0.56)
    }

    @Test
    fun the_machine_adapts_when_a_player_changes_habit() {
        for (habit in Mark.entries) {
            val reader = Reader()
            repeat(20) { reader.observe(Mark.entries[it % 3], Mark.MIDDLE) }
            val before = reader.read().chances[habit.ordinal]
            repeat(9) { reader.observe(habit, Mark.MIDDLE) }
            val after = reader.read()
            assertEquals(habit, after.top)
            assertTrue(after.confidence > .6, "$habit: ${after.confidence}")
            // Going round for 20 moves makes RIGHT the next one, and the others unlikely.
            assertEquals(habit == Mark.RIGHT, before > .5, "$habit: $before")
        }
    }

    @Test
    fun chances_add_up_and_none_is_ever_ruled_out() {
        val reader = Reader()
        val dice = Dice(3)
        repeat(200) {
            val reading = reader.read()
            assertTrue(abs(reading.chances.sum() - 1) < 1e-9)
            assertTrue(reading.chances.all { it > .009 })
            reader.observe(Mark.entries[if (it % 5 == 0) dice.nextInt(3) else 0], Mark.entries[dice.nextInt(3)])
        }
    }

    /** The browser and the server must agree to the last bit at every move, or a fair score would be refused. */
    @Test
    fun the_same_run_gives_the_same_numbers_on_every_platform() {
        val show = Players.play(Players.mostly(.5, Players.fourInARow), seed = 2027)
        assertEquals(GOLDEN_SCORE, show.score)
        assertEquals(GOLDEN_LINES, show.beats.joinToString("") { "${it.read.name[0]}${it.light.name[0].lowercase()}" })
        val reader = Reader()
        var print = 0L
        for (beat in show.beats) {
            for (chance in reader.read().chances) print = print * 1_000_003 + chance.toBits()
            reader.observe(beat.move!!, beat.light)
        }
        assertEquals(GOLDEN_PRINT, print)
    }

    private companion object {
        const val GOLDEN_SCORE = 6517
        const val GOLDEN_LINES =
            "RrMmRrLrLrLrMlMmRlMrLrRmLrRmLrLmLmLmLrLmLrMlLlMrMmMrLrLrMrLrLrLlLlLlLlLlLlLlLlLlLlLlLlMmMmMmLlRrMmLlLlMmMmLlLlMm"

        /** Every chance of every line of the run, folded into one number. */
        const val GOLDEN_PRINT = -50030128182801495L
    }
}
