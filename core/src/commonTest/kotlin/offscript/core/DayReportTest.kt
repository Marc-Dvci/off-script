package offscript.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class DayReportTest {
    private val day = "2027-03-09"
    private val unread = Script.describe(null)

    private fun credit(
        name: String,
        moves: Int = 0,
        written: Int = 0,
        habit: String = unread,
        at: Long = 1400,
        day: String = "2027-03-09",
        contact: String? = null,
    ) = Credit(name, name, 0, moves, written, habit, day, at, "take-$name", contact)

    private fun Board.reportHere() = report(day) { (it / 100).toInt() }

    @Test
    fun an_empty_day_has_nothing_to_report() {
        val report = Board(listOf(credit("OTHER", day = "2027-03-08"))).reportHere()
        assertEquals(0, report.players)
        assertEquals(0, report.moves)
        assertEquals(0, report.written)
        assertEquals(0, report.luck)
        assertEquals(emptyList(), report.hours)
        assertNull(report.hardest)
        assertNull(report.easiest)
        assertEquals(emptyList(), report.habits)
        assertEquals(0, report.unread)
        assertEquals(0, report.contacts)
        assertEquals(listOf("Nobody has signed yet."), report.sentences())
    }

    @Test
    fun hours_include_empty_hours_and_use_only_the_requested_days_local_times() {
        val board = Board(
            listOf(
                credit("LATE", at = 1615),
                credit("FIRST", at = 1405),
                credit("ALSO", at = 1459),
                credit("YESTERDAY", at = 2300, day = "2027-03-08"),
                credit("TOMORROW", at = 30, day = "2027-03-10"),
            ),
        )
        val report = board.reportHere()
        assertEquals(3, report.players)
        assertEquals(listOf(Hour(14, 2), Hour(15, 0), Hour(16, 1)), report.hours)
    }

    @Test
    fun runs_on_either_side_of_midnight_belong_to_their_recorded_day() {
        val board = Board(
            listOf(
                credit("BEFORE", at = 2359, day = day),
                credit("AFTER", at = 1, day = "2027-03-10"),
            ),
        )
        assertEquals(listOf(Hour(23, 1)), board.reportHere().hours)
        assertEquals(listOf(Hour(0, 1)), board.report("2027-03-10") { (it / 100).toInt() }.hours)
    }

    @Test
    fun equally_busy_hours_choose_the_earliest_local_hour() {
        val report = Board(listOf(credit("LATE", at = 1400), credit("EARLY", at = 900))).reportHere()
        assertEquals(
            listOf("2 players. The busiest hour was 09:00 to 10:00, with 1.", "2 players had no habit."),
            report.sentences(),
        )
    }

    @Test
    fun a_run_without_moves_counts_as_a_player_but_not_as_an_extreme() {
        val idle = credit("IDLE", at = 1400)
        val played = credit("PLAYED", moves = 3, written = 1, at = 1500)
        val report = Board(listOf(idle, played)).reportHere()
        assertEquals(2, report.players)
        assertEquals(3, report.moves)
        assertEquals(played, report.hardest)
        assertEquals(played, report.easiest)
        val onlyIdle = Board(listOf(idle)).reportHere()
        assertNull(onlyIdle.hardest)
        assertNull(onlyIdle.easiest)
        assertEquals(
            listOf("1 player. The busiest hour was 14:00 to 15:00, with 1.", "1 player had no habit."),
            onlyIdle.sentences(),
        )
    }

    @Test
    fun luck_is_a_third_of_all_moves_rounded_to_the_nearest() {
        for ((moves, expected) in listOf(0 to 0, 1 to 0, 2 to 1, 3 to 1, 4 to 1, 5 to 2, 8 to 3)) {
            assertEquals(expected, Board(listOf(credit("A", moves = moves))).reportHere().luck, "moves=$moves")
        }
        val report = Board(listOf(credit("A", moves = 1), credit("B", moves = 1))).reportHere()
        assertEquals(1, report.luck)
    }

    @Test
    fun equal_shares_prefer_more_moves_for_both_extremes() {
        val earlyShort = credit("SHORT", moves = 2, written = 1, at = 1400)
        val lateLong = credit("LONG", moves = 8, written = 4, at = 1500)
        val report = Board(listOf(earlyShort, lateLong)).reportHere()
        assertEquals(lateLong, report.hardest)
        assertEquals(lateLong, report.easiest)
    }

    @Test
    fun equal_shares_and_move_counts_prefer_the_earlier_run() {
        val later = credit("LATER", moves = 8, written = 4, at = 1500)
        val earlier = credit("EARLIER", moves = 8, written = 4, at = 1400)
        val report = Board(listOf(later, earlier)).reportHere()
        assertEquals(earlier, report.hardest)
        assertEquals(earlier, report.easiest)
    }

    @Test
    fun extremes_use_the_share_not_the_number_of_written_moves_or_the_score() {
        val hardest = credit("HARD", moves = 20, written = 4).copy(score = 1)
        val middle = credit("MIDDLE", moves = 2, written = 1).copy(score = 999)
        val easiest = credit("EASY", moves = 5, written = 4).copy(score = 2)
        val report = Board(listOf(middle, easiest, hardest)).reportHere()
        assertEquals(hardest, report.hardest)
        assertEquals(easiest, report.easiest)
    }

    @Test
    fun habit_counts_ignore_the_numbers_and_sort_ties_alphabetically() {
        val after = Habit.Kind.After(Mark.LEFT, Mark.RIGHT)
        val favourite = Habit.Kind.Favourite(Mark.LEFT)
        val habits = listOf(
            Script.describe(Habit(favourite, 8, 10)),
            Script.describe(Habit(after, 7, 9)),
            Script.describe(Habit(favourite, 6, 8)),
            Script.describe(Habit(after, 8, 11)),
            Script.describe(Habit(Habit.Kind.GoesRound, 7, 9)),
            Script.describe(Habit(Habit.Kind.FollowsLight, 7, 9)),
            unread,
        )
        val report = Board(habits.mapIndexed { i, habit -> credit("P$i", habit = habit) }).reportHere()
        assertEquals(
            listOf(
                HabitCount("After LEFT, you go RIGHT", 2),
                HabitCount("You keep choosing LEFT", 2),
                HabitCount("You go where the light has just been", 1),
            ),
            report.habits,
        )
        assertEquals(1, report.unread)
    }

    @Test
    fun a_habit_told_in_two_sentences_is_counted_by_the_first() {
        val kind = Habit.Kind.NeverStays
        val first = Script.describe(Habit(kind, 7, 9))
        val second = Script.describe(Habit(kind, 8, 11))
        assertEquals("You hardly ever stay put. You moved 7 times out of 9.", first)
        val report = Board(listOf(credit("A", habit = first), credit("B", habit = second))).reportHere()
        assertEquals(listOf(HabitCount("You hardly ever stay put", 2)), report.habits)
        assertEquals(0, report.unread)
    }

    @Test
    fun contacts_are_counted_but_removed_from_both_returned_credits_and_every_sentence() {
        val hard = credit("ADA", moves = 5, written = 1, contact = "hard-private@example.com")
        val easy = credit("BOB", moves = 5, written = 4, contact = "easy-private@example.com")
        val otherDay = credit("OTHER", day = "2027-03-08", contact = "other-private@example.com")
        val board = Board(listOf(hard, easy, otherDay))
        val report = board.reportHere()
        assertEquals(2, report.contacts)
        assertEquals(hard.copy(contact = null), report.hardest)
        assertEquals(easy.copy(contact = null), report.easiest)
        assertEquals("hard-private@example.com", board.credits[0].contact)
        for (secret in listOf("hard-private@example.com", "easy-private@example.com", "other-private@example.com")) {
            assertFalse(secret in report.toString())
            assertFalse(report.sentences().any { secret in it })
        }
    }

    @Test
    fun sentences_give_the_facts_in_order_with_whole_percentages() {
        val after = Habit.Kind.After(Mark.LEFT, Mark.RIGHT)
        val board = Board(
            listOf(
                credit("ADA", 3, 1, Script.describe(Habit(after, 7, 9)), 1401, contact = "a@example.com"),
                credit("BOB", 3, 2, Script.describe(Habit(after, 8, 11)), 1459),
                credit("CAL", at = 1600, contact = "c@example.com"),
            ),
        )
        assertEquals(
            listOf(
                "3 players. The busiest hour was 14:00 to 15:00, with 2.",
                "The machine wrote 3 of 6 moves. Luck would write 2.",
                "The hardest to read was ADA, with 33% written.",
                "The easiest to read was BOB, with 67% written.",
                "The most common habit, with 2 players: After LEFT, you go RIGHT.",
                "1 player had no habit.",
                "2 players left a contact.",
            ),
            board.reportHere().sentences(),
        )
    }

    @Test
    fun sentences_use_singular_and_commas_and_omit_absent_facts() {
        val habit = Script.describe(Habit(Habit.Kind.Favourite(Mark.LEFT), 7, 9))
        val report = Board(listOf(credit("ADA", moves = 2731, written = 1204, habit = habit))).reportHere()
        assertEquals(
            listOf(
                "1 player. The busiest hour was 14:00 to 15:00, with 1.",
                "The machine wrote 1,204 of 2,731 moves. Luck would write 910.",
                "The hardest to read was ADA, with 44% written.",
                "The easiest to read was ADA, with 44% written.",
                "The most common habit, with 1 player: You keep choosing LEFT.",
            ),
            report.sentences(),
        )
    }

    @Test
    fun a_single_contact_is_singular_and_other_absent_facts_are_omitted() {
        val report = Board(listOf(credit("ADA", contact = "a@example.com"))).reportHere()
        assertEquals(
            listOf(
                "1 player. The busiest hour was 14:00 to 15:00, with 1.",
                "1 player had no habit.",
                "1 player left a contact.",
            ),
            report.sentences(),
        )
    }

    @Test
    fun sentences_put_commas_in_large_counts_of_players_and_contacts() {
        val player = credit("ADA", moves = 2731, written = 1204)
        val report = DayReport(
            players = 2731,
            moves = 2731,
            written = 1204,
            luck = 910,
            hours = listOf(Hour(14, 2731)),
            hardest = player,
            easiest = player,
            habits = listOf(HabitCount("You keep choosing LEFT", 1707)),
            unread = 1024,
            contacts = 1025,
        )
        assertEquals(
            listOf(
                "2,731 players. The busiest hour was 14:00 to 15:00, with 2,731.",
                "The machine wrote 1,204 of 2,731 moves. Luck would write 910.",
                "The hardest to read was ADA, with 44% written.",
                "The easiest to read was ADA, with 44% written.",
                "The most common habit, with 1,707 players: You keep choosing LEFT.",
                "1,024 players had no habit.",
                "1,025 players left a contact.",
            ),
            report.sentences(),
        )
    }

    @Test
    fun fixed_seed_boards_match_a_separate_slow_count() {
        val dice = Dice(9173)
        val kinds = listOf(
            Habit.Kind.After(Mark.LEFT, Mark.RIGHT),
            Habit.Kind.Favourite(Mark.LEFT),
            Habit.Kind.FollowsLight,
            Habit.Kind.GoesRound,
        )
        val names = listOf(
            "After LEFT, you go RIGHT",
            "You keep choosing LEFT",
            "You go where the light has just been",
            "You visit the three marks in turn",
        )
        repeat(150) { boardIndex ->
            val credits = mutableListOf<Credit>()
            repeat(dice.nextInt(50)) { i ->
                val moves = dice.nextInt(30)
                val kind = dice.nextInt(kinds.size + 1)
                val habit = if (kind == kinds.size) unread else Script.describe(Habit(kinds[kind], dice.nextInt(10), 10))
                credits += credit(
                    name = "P$i",
                    moves = moves,
                    written = dice.nextInt(moves + 1),
                    habit = habit,
                    at = (dice.nextInt(24) * 100 + dice.nextInt(60)).toLong(),
                    day = if (dice.nextInt(3) == 0) "2027-03-08" else day,
                    contact = if (dice.nextInt(2) == 0) "private-$i@example.com" else null,
                )
            }
            val report = Board(credits).reportHere()
            var players = 0
            var moves = 0
            var written = 0
            var noHabit = 0
            var contacts = 0
            val hourCounts = IntArray(24)
            val habitCounts = IntArray(kinds.size)
            for (credit in credits) {
                if (credit.day != day) continue
                players++
                moves += credit.moves
                written += credit.written
                if (credit.contact != null) contacts++
                if (credit.habit == unread) noHabit++
                hourCounts[(credit.at / 100).toInt()]++
                for (i in kinds.indices) {
                    for (times in 0..9) {
                        if (credit.habit == Script.describe(Habit(kinds[i], times, 10))) habitCounts[i]++
                    }
                }
            }
            val hours = mutableListOf<Hour>()
            val first = hourCounts.indexOfFirst { it > 0 }
            val last = hourCounts.indexOfLast { it > 0 }
            if (first >= 0) for (hour in first..last) hours += Hour(hour, hourCounts[hour])
            val counts = mutableListOf<HabitCount>()
            for (i in names.indices) if (habitCounts[i] > 0) counts += HabitCount(names[i], habitCounts[i])
            val top = counts.sortedWith(compareByDescending<HabitCount> { it.players }.thenBy { it.habit }).take(3)
            val context = "board $boardIndex"
            assertEquals(players, report.players, context)
            assertEquals(moves, report.moves, context)
            assertEquals(written, report.written, context)
            assertEquals((moves + 1) / 3, report.luck, context)
            assertEquals(hours, report.hours, context)
            assertEquals(top, report.habits, context)
            assertEquals(noHabit, report.unread, context)
            assertEquals(contacts, report.contacts, context)
        }
    }
}
