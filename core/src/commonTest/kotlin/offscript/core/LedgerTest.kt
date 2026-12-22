package offscript.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LedgerTest {
    private val day = "2027-03-09"

    private fun credit(name: String, seed: Int, at: Long = seed.toLong(), contact: String? = null): Credit {
        val show = Players.play(Players.luck, seed)
        val sum = Summary.of(show.beats)
        return Credit("$name$seed", name, sum.score, sum.moves, sum.written, Script.describe(sum.habit), day, at, Take.of(show).encode(), contact)
    }

    private fun ledger(vararg credits: Credit) = credits.fold(Ledger()) { ledger, one -> ledger.after(Order.Sign(one)) }

    @Test
    fun the_board_is_in_order_of_score_and_ties_go_to_the_first() {
        val one = credit("AAA", 1)
        val same = one.copy(id = "later", name = "BBB", at = 99)
        val board = ledger(same, one, credit("CCC", 2), credit("DDD", 3)).board
        val scores = board.on(day).map { it.score }
        assertEquals(scores.sortedDescending(), scores)
        assertTrue(board.place(one) < board.place(same))
    }

    @Test
    fun only_todays_runs_are_on_todays_board() {
        val board = ledger(credit("AAA", 1), credit("BBB", 2).copy(day = "2027-03-08")).board
        assertEquals(listOf("AAA"), board.on(day).map { it.name })
    }

    @Test
    fun a_score_that_the_run_does_not_give_is_refused() {
        val fair = credit("AAA", 1)
        assertTrue(fair.checksOut())
        assertFalse(fair.copy(score = fair.score + 100).checksOut())
        assertFalse(fair.copy(written = 0).checksOut())
        assertFalse(fair.copy(take = "nonsense").checksOut())
        assertEquals(0, ledger(fair.copy(score = 99_999)).board.credits.size)
    }

    @Test
    fun names_a_booth_does_not_want_are_refused() {
        assertTrue(Initials.allowed("MRC"))
        assertTrue(Initials.allowed("C9X"))
        for (name in listOf("", "AB", "ABCD", "ab1", "A B", "KKK", "S3X")) assertFalse(Initials.allowed(name), name)
        assertEquals(0, ledger(credit("KKK", 1)).board.credits.size)
    }

    @Test
    fun staff_choose_the_run_to_beat() {
        val low = (1..9).map { credit("P$it$it", it) }.minBy { it.score }
        var now = (1..9).fold(Ledger()) { ledger, i -> ledger.after(Order.Sign(credit("P$i$i", i))) }
        val best = now.board.on(day).first()
        assertEquals(best, now.board.leader(day))
        now = now.after(Order.ToBeat(low.id))
        assertEquals(low, now.board.leader(day))
        assertEquals(best, now.after(Order.Remove(low.id)).board.leader(day))
        assertEquals(best, now.after(Order.ToBeat(null)).board.leader(day))
    }

    @Test
    fun clearing_the_day_keeps_the_other_days() {
        val now = ledger(credit("AAA", 1), credit("BBB", 2).copy(day = "2027-03-08")).after(Order.Clear(day))
        assertEquals(listOf("BBB"), now.board.credits.map { it.name })
    }

    @Test
    fun forgetting_contacts_keeps_the_scores() {
        val before = ledger(credit("AAA", 1, contact = "a@example.com"), credit("BBB", 2))
        val after = before.after(Order.ForgetContacts())
        assertFalse("example.com" in Ledger.encode(after))
        assertEquals(before.board.credits.map { it.score }, after.board.credits.map { it.score })
    }

    /** A screen that was cut off can send its orders late, after staff have decided. */
    @Test
    fun a_run_that_staff_removed_stays_away_when_it_arrives_again() {
        val run = credit("AAA", 1)
        assertEquals(emptyList(), ledger(run).after(Order.Remove(run.id)).after(Order.Sign(run)).board.credits)
        assertEquals(emptyList(), Ledger().after(Order.Remove(run.id)).after(Order.Sign(run)).board.credits)
        assertEquals(emptyList(), ledger(run).after(Order.Clear(day)).after(Order.Sign(run)).board.credits)
    }

    @Test
    fun a_contact_left_before_staff_forgot_them_all_is_not_kept_when_it_arrives_later() {
        val forgotten = Ledger().after(Order.ForgetContacts(at = 100))
        val early = forgotten.after(Order.Sign(credit("AAA", 1, at = 99, contact = "a@example.com")))
        assertEquals(listOf<String?>(null), early.board.credits.map { it.contact })
        val later = forgotten.after(Order.Sign(credit("BBB", 2, at = 101, contact = "b@example.com")))
        assertEquals(listOf<String?>("b@example.com"), later.board.credits.map { it.contact })
    }

    @Test
    fun contacts_are_off_until_staff_ask_for_them() = assertFalse(Settings().askContact)

    @Test
    fun the_spreadsheet_has_one_row_per_run_and_cannot_run_formulas() {
        val rows = ledger(credit("AAA", 1, contact = "=HYPERLINK(\"http://x\",\"y\")"), credit("BBB", 2)).board.csv().trim().split("\r\n")
        assertEquals(3, rows.size)
        assertEquals(Board.HEADER, rows[0])
        assertTrue("\"'=HYPERLINK(\"\"http://x\"\",\"\"y\"\")\"" in rows[1])
    }

    @Test
    fun every_sign_that_starts_a_formula_is_defused() {
        for (sign in listOf("=", "+", "-", "@", "\t", "\uFF1D", "\uFF0B", "\uFF0D", "\uFF20")) {
            val row = ledger(credit("AAA", 1, contact = "${sign}1+1")).board.csv().trim().split("\r\n")[1]
            assertTrue(row.endsWith(",'${sign}1+1"), sign)
        }
    }

    @Test
    fun ledger_and_orders_come_back_from_text() {
        val now = ledger(credit("AAA", 1)).after(Order.Change(Settings(event = "Summer Finals", volume = 30)))
        assertEquals(now, Ledger.decode(Ledger.encode(now)))
        val orders = listOf(
            Order.Sign(credit("AAA", 1)), Order.Remove("x"), Order.ToBeat(null), Order.Clear(day), Order.ForgetContacts(5), Order.Change(Settings()),
        )
        for (order in orders) assertEquals(order, Ledger.decodeOrder(Ledger.encode(order)))
        assertNull(Ledger.decode("{\"board\":"))
        assertNull(Ledger.decodeOrder("{}"))
    }
}
