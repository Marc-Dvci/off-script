package offscript.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HabitTest {
    private fun found(player: Player, runs: Int = 60) = (1..runs).map { Habit.strongest(Players.play(player, it).beats) }

    private fun assertAlmostNeverAccused(quickness: Int) {
        val accused = (1..4_000).count { Habit.strongest(Players.play(Players.luck, it, quickness).beats) != null }
        assertTrue(accused <= 4_000 * Habit.FALSE_ALARM, "$accused of 4,000 at $quickness ms")
        println("$accused of 4,000 at $quickness ms")
    }

    @Test
    fun a_very_quick_player_who_chooses_by_luck_is_almost_never_accused() = assertAlmostNeverAccused(60)

    @Test
    fun a_player_who_chooses_by_luck_is_almost_never_accused() = assertAlmostNeverAccused(350)

    @Test
    fun a_slow_player_who_chooses_by_luck_is_almost_never_accused() = assertAlmostNeverAccused(800)

    /** So slow that the light often finds them still. */
    @Test
    fun a_player_who_chooses_by_luck_and_often_waits_is_almost_never_accused() = assertAlmostNeverAccused(1_300)

    @Test
    fun a_wait_does_not_hide_that_a_player_follows_the_light() {
        // Always to the mark where the light has just been, with a wait after every move.
        fun beat(index: Int, from: Mark, move: Mark?, light: Mark) = Beat(index, Act.ONE, index, index, from, move, light, light, 0)
        val beats = (0 until 24).map { if (it % 2 == 0) beat(it, Mark.LEFT, Mark.LEFT, Mark.RIGHT) else beat(it, Mark.LEFT, null, Mark.LEFT) }
        val habit = Habit.strongest(beats)!!
        assertEquals(habit.chances, habit.times)
        val pairs = beats.zipWithNext().filter { it.second.move != null }
        assertTrue(pairs.all { (before, after) -> after.move == before.light })
    }

    @Test
    fun going_round_is_recognised() {
        val kinds = found(Players.mostly(.8, Players.goesRound)).mapNotNull { it?.kind }
        assertTrue(kinds.count { it == Habit.Kind.GoesRound } > 40)
    }

    @Test
    fun going_there_and_back_is_recognised() {
        val all = found(Players.thereAndBack)
        assertTrue(all.all { it != null })
        assertTrue(all.any { it?.kind == Habit.Kind.ThereAndBack || it?.kind is Habit.Kind.After })
    }

    @Test
    fun following_the_light_is_recognised() {
        val kinds = found(Players.mostly(.8, Players.followsLight)).mapNotNull { it?.kind }
        assertTrue(kinds.count { it == Habit.Kind.FollowsLight } > 40)
    }

    @Test
    fun always_the_same_mark_is_a_habit() {
        val habit = Habit.strongest(Players.play({ _, _, _ -> Mark.LEFT }, 2).beats)!!
        assertEquals(habit.chances, habit.times)
        assertTrue(habit.kind is Habit.Kind.Favourite || habit.kind is Habit.Kind.After)
    }

    @Test
    fun a_player_who_never_stays_is_told_so() {
        assertIs<Habit.Kind.NeverStays>(Habit.strongest(Players.play(Players.neverStays, 3).beats)!!.kind)
    }

    @Test
    fun a_short_run_is_not_judged() {
        assertNull(Habit.strongest(emptyList()))
        assertNull(Habit.strongest(Players.play(Players.goesRound, 1).beats.take(5)))
    }

    @Test
    fun the_chance_of_a_streak_is_exact() {
        assertTrue(abs(Habit.atLeast(3, 3, .5) - .125) < 1e-12)
        assertTrue(abs(Habit.atLeast(0, 9, .2) - 1) < 1e-12)
        assertTrue(abs(Habit.atLeast(2, 4, 1.0 / 3) - 33.0 / 81) < 1e-12)
        // 40 out of 40 is rarer than 39 out of 39, however small both chances are.
        assertTrue(Habit.atLeast(40, 40, 1.0 / 3) < Habit.atLeast(39, 39, 1.0 / 3))
        assertTrue(Habit.atLeast(40, 40, 1.0 / 3) > 0)
    }
}
