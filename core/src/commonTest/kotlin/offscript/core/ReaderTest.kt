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

    /** training/train.py has its own copy of the reader. If the two drift apart, the numbers it chose no longer fit. */
    @Test
    fun the_game_reads_a_player_as_the_training_did() {
        val moves = "LRRMLRMMLRLMRLRRMLRMLLRM"
        val lights = "MRLMRRLMMRMMLLRMMRRLLMRM"
        val expected = mapOf(
            0 to listOf(0.333333333, 0.333333333, 0.333333333),
            1 to listOf(0.333379140, 0.345374741, 0.321246119),
            2 to listOf(0.371549841, 0.389868966, 0.238581193),
            5 to listOf(0.317792508, 0.209695837, 0.472511654),
            11 to listOf(0.309099292, 0.277201226, 0.413699482),
            23 to listOf(0.196443265, 0.566085582, 0.237471152),
        )
        val reader = Reader()
        for (i in moves.indices) {
            val chances = reader.read().chances
            expected[i]?.forEachIndexed { mark, chance -> assertTrue(abs(chance - chances[mark]) < 1e-8, "before move $i: $chance, $chances") }
            reader.observe(markOf(moves[i]), markOf(lights[i]))
        }
    }

    /** Whatever the player does, calling LEFT by another name must not change what is read. */
    @Test
    fun the_three_marks_are_treated_alike() {
        val dice = Dice(12)
        val run = List(40) { Mark.entries[dice.nextInt(3)] to Mark.entries[dice.nextInt(3)] }
        for (naming in listOf(listOf(1, 2, 0), listOf(2, 1, 0), listOf(0, 2, 1))) {
            val one = Reader()
            val other = Reader()
            for ((move, light) in run) {
                val a = one.read().chances
                val b = other.read().chances
                for (mark in Mark.entries) assertTrue(abs(a[mark.ordinal] - b[naming[mark.ordinal]]) < 1e-9)
                one.observe(move, light)
                other.observe(Mark.entries[naming[move.ordinal]], Mark.entries[naming[light.ordinal]])
            }
        }
    }

    private fun markOf(letter: Char) = Mark.entries.first { it.name[0] == letter }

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
        const val GOLDEN_SCORE = 6916
        const val GOLDEN_LINES =
            "RrRrRrLmLlRrMrMrLrLrLrLlMrLmLlLlLlRmLlMmLlRrLrMrLrLrLrLrLlLrLlLlRrLlLlLlRrLlLlRrLlLlMmRrLlRrLlRrMmLlMmRrMmLlMmLl"

        /** Every chance of every line of the run, folded into one number. */
        const val GOLDEN_PRINT = 4020462882385273862L
    }
}
