package offscript.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShowTest {
    private val rules = Rules()
    private val runs = (1..60).map { Players.play(Players.mostly(.5, Players.goesRound), it, quickness = 200 + it * 10) }

    @Test
    fun the_line_is_sealed_before_the_player_moves() {
        val show = Show(4)
        repeat(20) {
            val sealed = show.cue
            val beat = show.press(Mark.entries[it % 3], sealed.opensAt + 300).single()
            assertEquals(sealed.read, beat.read)
            assertEquals(sealed.light, beat.light)
        }
    }

    @Test
    fun what_the_machine_wrote_does_not_depend_on_the_move_that_follows() {
        for (seed in 1..20) {
            val lines = Mark.entries.map { last ->
                val show = Show(seed)
                repeat(8) { show.press(Mark.entries[(it * seed) % 3], show.cue.opensAt + 200) }
                show.press(last, show.cue.opensAt + 200).single().read
            }
            assertEquals(1, lines.toSet().size)
        }
    }

    @Test
    fun a_written_move_scores_nothing() = runs.flatMap { it.beats }.filter { it.written }.forEach { assertEquals(0, it.points) }

    @Test
    fun the_light_scores_nothing_even_when_the_line_was_wrong() {
        val lucky = runs.flatMap { it.beats }.filter { it.offScript && it.caught }
        assertTrue(lucky.isNotEmpty())
        lucky.forEach { assertEquals(0, it.points) }
    }

    @Test
    fun an_escape_scores_more_in_act_two() {
        val good = runs.flatMap { it.beats }.filter { it.offScript && !it.caught }
        assertTrue(good.filter { it.act == Act.ONE }.all { it.points in 100..150 })
        assertTrue(good.filter { it.act == Act.TWO }.all { it.points in 200..300 && it.points % 2 == 0 })
    }

    @Test
    fun a_quick_answer_scores_more_than_a_slow_one() {
        fun first(quickness: Int): Int {
            for (seed in 1..50) {
                val show = Show(seed)
                val away = Mark.entries.first { it != show.cue.read && it != show.cue.light }
                return show.press(away, quickness).single().points
            }
            error("unreachable")
        }
        assertEquals(150, first(0))
        assertEquals(135, first(300))
        assertEquals(100, first(1_000))
        assertEquals(100, first(1_500))
    }

    @Test
    fun the_machine_hides_only_in_act_one() {
        val beats = runs.flatMap { it.beats }.filter { !it.waited }
        assertTrue(beats.any { it.act == Act.ONE && it.read != it.light })
        assertTrue(beats.filter { it.act == Act.TWO }.all { it.read == it.light })
    }

    @Test
    fun when_it_hides_it_points_at_the_least_likely_mark() {
        val show = Show(8)
        repeat(12) { show.press(Mark.entries[it % 3], show.cue.opensAt + 100) }
        assertTrue(show.cue.hidden)
        assertTrue(show.cue.confidence >= rules.hideAbove)
        assertNotEquals(show.cue.read, show.cue.light)
    }

    @Test
    fun a_press_during_a_leap_is_kept_for_the_landing_and_the_last_one_wins() {
        val show = Show(1)
        val first = show.press(Mark.LEFT, 100).single()
        val opens = show.cue.opensAt
        assertTrue(show.press(Mark.LEFT, 150).isEmpty())
        assertTrue(show.press(Mark.RIGHT, 200).isEmpty())
        val second = show.advance(opens).single()
        assertEquals(Mark.RIGHT, second.move)
        assertEquals(opens, second.at)
        assertEquals(Mark.LEFT, second.from)
        assertEquals(1, second.index - first.index)
    }

    @Test
    fun a_press_with_a_time_in_the_past_counts_from_now() {
        val show = Show(0)
        show.advance(1_000)
        val away = Mark.entries.first { it != show.cue.read && it != show.cue.light }
        val beat = show.press(away, 0).single()
        assertEquals(1_000, beat.at)
        assertEquals(100, beat.points)
    }

    @Test
    fun a_press_kept_past_the_end_of_the_act_is_dropped() {
        val show = Show(1)
        while (show.cue.opensAt < rules.actOneMs - 400) show.press(Mark.entries[show.beats.size % 3], show.cue.opensAt)
        show.press(show.cue.light, rules.actOneMs - 1)
        val lines = show.beats.size
        assertTrue(show.cue.opensAt > rules.actOneMs)
        show.press(Mark.LEFT, rules.actOneMs - 1)
        assertTrue(show.advance(rules.actTwoStartsAt).isEmpty())
        assertEquals(Phase.INTERVAL, show.phase)
        assertEquals(lines, show.beats.size)
        assertEquals(lines, show.presses.size)
    }

    @Test
    fun the_light_finds_a_player_who_waits() {
        val show = Show(1)
        val closes = show.cue.closesAt
        assertTrue(show.advance(closes - 1).isEmpty())
        val beat = show.advance(closes).single()
        assertNull(beat.move)
        assertTrue(beat.waited && beat.caught)
        assertFalse(beat.written)
        assertEquals(Mark.MIDDLE, beat.light)
    }

    @Test
    fun three_waits_in_a_row_mean_the_player_has_left() {
        val show = Show(1)
        show.advance(30_000)
        assertEquals(Phase.LEFT, show.phase)
        assertEquals(3, show.beats.size)
        assertTrue(show.press(Mark.LEFT, 31_000).isEmpty())
    }

    @Test
    fun one_move_between_waits_keeps_the_show_going() {
        val show = Show(1)
        repeat(6) {
            if (!show.running) return@repeat
            show.advance(show.cue.closesAt)
            show.press(Mark.LEFT, show.cue.opensAt + 50)
        }
        assertNotEquals(Phase.LEFT, show.phase)
    }

    @Test
    fun being_caught_costs_time() {
        val show = Show(3)
        val escape = Mark.entries.first { it != show.cue.light }
        show.press(escape, 500)
        assertEquals(500 + rules.travelMs, show.cue.opensAt)
        show.press(show.cue.light, show.cue.opensAt)
        assertEquals(show.beats.last().at + rules.travelMs + rules.caughtMs, show.cue.opensAt)
    }

    @Test
    fun patience_runs_down_through_each_act() {
        val show = Show(2)
        val first = show.cue.closesAt - show.cue.opensAt
        while (show.phase == Phase.ACT_ONE) show.press(Mark.entries[show.beats.size % 3], show.cue.opensAt + 300)
        val last = show.cue.let { it.closesAt - it.opensAt }
        assertEquals(rules.patienceOneMs.last, first)
        assertEquals(rules.patienceOneMs.first, last)
        show.raiseCurtain()
        assertEquals(rules.patienceTwoMs.last, show.cue.closesAt - show.cue.opensAt)
    }

    @Test
    fun a_show_goes_from_act_one_to_the_curtain() {
        val show = Show(5)
        val seen = mutableListOf(show.phase)
        while (show.phase != Phase.CURTAIN) {
            if (show.phase == Phase.INTERVAL) {
                assertTrue(show.press(Mark.LEFT, 26_000).isEmpty())
                show.raiseCurtain()
            }
            show.press(Mark.entries[show.beats.size % 3], show.cue.opensAt + 400)
            if (seen.last() != show.phase) seen += show.phase
        }
        assertEquals(listOf(Phase.ACT_ONE, Phase.INTERVAL, Phase.ACT_TWO, Phase.CURTAIN), seen)
        assertEquals(0, show.left)
        assertFailsWith<IllegalStateException> { show.raiseCurtain() }
    }

    @Test
    fun a_run_lasts_forty_five_seconds_on_the_clock() {
        assertEquals(45_000, rules.actOneMs + rules.actTwoMs)
        for (show in runs) {
            assertTrue(show.beats.filter { it.act == Act.ONE }.all { it.opensAt < rules.actOneMs })
            assertTrue(show.beats.filter { it.act == Act.TWO }.all { it.opensAt in rules.actTwoStartsAt..<rules.endsAt })
        }
    }

    @Test
    fun a_late_answer_in_act_one_never_reaches_into_act_two() {
        assertTrue(runs.flatMap { it.beats }.filter { it.act == Act.ONE }.all { it.at < rules.actTwoStartsAt })
    }

    @Test
    fun a_faster_player_gets_more_lines() {
        val slow = Players.play(Players.luck, 5, quickness = 900).beats.size
        val fast = Players.play(Players.luck, 5, quickness = 150).beats.size
        assertTrue(fast > slow * 3 / 2)
    }

    @Test
    fun an_unreadable_player_beats_a_readable_one() {
        fun median(player: Player) = (1..101).map { Players.play(player, it).score }.sorted()[50]
        assertTrue(median(Players.luck) > 2 * median(Players.mostly(.7, Players.goesRound)))
    }
}
