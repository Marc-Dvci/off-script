package offscript.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TakeTest {
    @Test
    fun a_run_comes_back_the_same_from_its_text() {
        for (seed in -20..20) {
            val show = Players.play(Players.luck, seed, quickness = 120 + (seed + 20) * 25)
            val take = Take.of(show)
            assertEquals(take, Take.decode(take.encode()))
        }
    }

    @Test
    fun a_replay_gives_every_line_and_the_score_again() {
        for (seed in 1..40) {
            val show = Players.play(Players.mostly(.5, Players.goesRound), seed, quickness = 100 + seed * 30)
            val again = Take.decode(Take.of(show).encode())!!.replay()
            assertEquals(show.beats, again.beats)
            assertEquals(show.score, again.score)
            assertEquals(Phase.CURTAIN, again.phase)
        }
    }

    @Test
    fun waits_are_part_of_the_replay() {
        val show = Show(6)
        while (show.phase != Phase.CURTAIN) {
            if (show.phase == Phase.INTERVAL) show.raiseCurtain()
            if (show.beats.size % 4 == 3) show.advance(show.cue.closesAt) else show.press(Mark.LEFT, show.cue.opensAt + 90)
        }
        assertTrue(show.beats.any { it.waited })
        assertEquals(show.beats, Take.of(show).replay().beats)
    }

    @Test
    fun text_that_is_not_a_run_is_refused() {
        for (text in listOf("", "1", "2abc.L1", "1zz", "1zz.X4", "1zz.L", "1zz.L-5", "1!!.L1", "1zz.Lzzzzzz", "1zz." + "L1".repeat(500))) {
            assertNull(Take.decode(text), text.take(20))
        }
    }

    @Test
    fun a_whole_run_is_short_enough_to_keep_by_the_thousand() {
        val longest = (1..50).maxOf { Take.of(Players.play(Players.luck, it, quickness = 0)).encode().length }
        assertTrue(longest < 600, "$longest characters")
    }
}
