package offscript.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HabitTest {
    private fun found(player: Player, runs: Int = 60) = (1..runs).map { Habit.strongest(Players.play(player, it).beats) }

    @Test
    fun a_player_who_chooses_by_luck_is_almost_never_accused() {
        val accused = found(Players.luck, 1_000).count { it != null }
        assertTrue(accused <= 1_000 * Habit.FALSE_ALARM, "$accused of 1000")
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
    }
}
