package offscript.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScriptTest {
    private val beats = (1..30).flatMap { Players.play(Players.mostly(.4, Players.goesRound), it).beats }

    /** The queue could shout it to the player, so the page must not know it either. */
    @Test
    fun a_sealed_line_never_says_where() {
        for (index in 0..200) {
            for (act in Act.entries) {
                val (before, after) = Script.sealed(index, act)
                val message = Message.encode(Message.Sealed(index, act))
                for (mark in Mark.entries) {
                    assertFalse(mark.name in (before + after).uppercase())
                    assertFalse(mark.name in message)
                }
            }
        }
    }

    @Test
    fun the_machine_remarks_when_it_let_the_player_go() {
        val gone = beats.filter { it.letGo }
        assertTrue(gone.isNotEmpty())
        assertTrue(gone.all { Script.remark(it) != null })
    }

    @Test
    fun a_corrected_line_needs_no_remark() {
        assertTrue(beats.filter { it.offScript && !it.caught }.all { Script.remark(it) == null })
    }

    @Test
    fun lines_fit_on_the_page() {
        for (index in 0..40) {
            for (act in Act.entries) {
                val (before, after) = Script.sealed(index, act)
                assertTrue((before + Mark.MIDDLE.name + after).length <= 23)
            }
        }
        assertTrue(beats.mapNotNull { Script.remark(it) }.all { it.length <= 21 })
    }

    @Test
    fun every_habit_has_a_sentence() {
        val kinds = listOf(
            Habit.Kind.After(Mark.LEFT, Mark.RIGHT), Habit.Kind.After(Mark.LEFT, Mark.LEFT), Habit.Kind.Favourite(Mark.MIDDLE),
            Habit.Kind.FollowsLight, Habit.Kind.ThereAndBack, Habit.Kind.GoesRound, Habit.Kind.NeverStays,
        )
        val sentences = kinds.map { Script.describe(Habit(it, 7, 9)) }
        assertEquals(kinds.size, sentences.toSet().size)
        assertTrue(sentences.all { it.endsWith("7 times out of 9.") })
        assertEquals("After LEFT, you go RIGHT. 7 times out of 9.", sentences[0])
        assertEquals("No habit found. The machine has nothing on you.", Script.describe(null))
    }

    @Test
    fun the_verdict_compares_with_luck() {
        val sum = Summary(score = 0, moves = 40, written = 18, offScript = 22, letGo = 5, longestRun = 4, habit = null)
        assertEquals("The machine wrote 18 of your 40 moves. Luck would write 13.", Script.verdict(sum))
    }

    @Test
    fun a_summary_counts_every_move_once() {
        for (seed in 1..30) {
            val show = Players.play(Players.luck, seed)
            val sum = Summary.of(show.beats)
            assertEquals(sum.moves, sum.written + sum.offScript)
            assertEquals(show.score, sum.score)
            assertTrue(sum.letGo <= sum.written && sum.longestRun <= sum.offScript)
        }
    }

    @Test
    fun messages_come_back_from_text() {
        val sum = Summary.of(beats.take(40))
        val all = listOf(
            Message.Hello, Message.House(Board(), "2027-03-09", "Finals", null), Message.Rise(Act.TWO), Message.Sealed(3, Act.ONE),
            Message.Settled(beats[5]), Message.Interval(sum), Message.Curtain(sum, "1a.L1"), Message.WalkedOut, Message.SoFar(Act.ONE, beats.take(3)),
        )
        for (message in all) assertEquals(message, Message.decode(Message.encode(message)))
        assertNull(Message.decode("not json"))
    }
}
