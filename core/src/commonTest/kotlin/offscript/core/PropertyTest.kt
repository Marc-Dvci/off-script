package offscript.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PropertyTest {
    private val rules = Rules()

    private fun mark(dice: Dice) = Mark.entries[dice.nextInt(Mark.SIZE)]

    private fun events(dice: Dice, start: Int, end: Int): List<Press> {
        val presses = mutableListOf<Press>()
        var time = start
        val leaveEarly = dice.nextInt(8) == 0
        while (time < end && !(leaveEarly && time > start + 3_000)) {
            time += when (dice.nextInt(12)) {
                0 -> 3_000 + dice.nextInt(4_000)
                in 1..4 -> dice.nextInt(100)
                else -> 300 + dice.nextInt(700)
            }
            if (time < end) presses += Press(mark(dice), time)
        }
        presses += Press(mark(dice), end)
        return presses
    }

    private fun advance(show: Show, to: Int, steps: Boolean) {
        if (steps) {
            while (show.running && show.now + 137 < to) show.advance(show.now + 137)
        }
        show.advance(to)
    }

    private fun play(seed: Int, steps: Boolean = false): Show {
        val dice = Dice(seed xor 0x13579bdf)
        val show = Show(seed)
        for (act in Act.entries) {
            if (act == Act.TWO) {
                if (show.phase != Phase.INTERVAL) break
                show.raiseCurtain()
            }
            val start = if (act == Act.ONE) 0 else rules.actTwoStartsAt
            val end = if (act == Act.ONE) rules.actOneMs else rules.endsAt
            for (press in events(dice, start, end)) {
                advance(show, press.at, steps)
                show.press(press.mark, press.at)
            }
            advance(show, end + rules.patienceOneMs.last + rules.travelMs + rules.caughtMs, steps)
        }
        return show
    }

    @Test
    fun a_curtain_run_replays_every_beat_score_and_phase() {
        val dice = Dice(101)
        var curtains = 0
        repeat(CASES) { case ->
            val seed = dice.nextInt(Int.MAX_VALUE)
            val show = play(seed)
            if (show.phase == Phase.CURTAIN) {
                curtains++
                val replay = assertNotNull(Take.decode(Take.of(show).encode()), "case $case, seed $seed").replay()
                assertEquals(show.beats, replay.beats, "case $case, seed $seed")
                assertEquals(show.score, replay.score, "case $case, seed $seed")
                assertEquals(show.phase, replay.phase, "case $case, seed $seed")
            }
        }
        assertTrue(curtains > 100, "only $curtains runs reached the curtain")
    }

    @Test
    fun clock_steps_do_not_change_the_beats() {
        val dice = Dice(102)
        repeat(CASES) { case ->
            val seed = dice.nextInt(Int.MAX_VALUE)
            val jump = play(seed)
            val steps = play(seed, steps = true)
            assertEquals(jump.beats, steps.beats, "case $case, seed $seed")
            assertEquals(jump.phase, steps.phase, "case $case, seed $seed")
        }
    }

    @Test
    fun beats_do_not_overlap_or_open_after_their_act() {
        val dice = Dice(103)
        repeat(CASES) { case ->
            val seed = dice.nextInt(Int.MAX_VALUE)
            val beats = play(seed).beats
            for ((before, after) in beats.zipWithNext()) {
                assertTrue(after.opensAt > before.at, "case $case, seed $seed: $before / $after")
            }
            for (beat in beats) {
                val end = if (beat.act == Act.ONE) rules.actOneMs else rules.endsAt
                assertTrue(beat.opensAt < end, "case $case, seed $seed: $beat")
            }
        }
    }

    @Test
    fun only_unwritten_moves_outside_the_light_score() {
        val dice = Dice(104)
        var escapes = 0
        var written = 0
        var caught = 0
        repeat(CASES) { case ->
            val seed = dice.nextInt(Int.MAX_VALUE)
            for (beat in play(seed).beats) {
                if (beat.move == null || beat.move == beat.read || beat.move == beat.light) {
                    if (beat.move == beat.read) written++
                    if (beat.move != null && beat.move == beat.light) caught++
                    assertEquals(0, beat.points, "case $case, seed $seed: $beat")
                } else {
                    escapes++
                    val factor = if (beat.act == Act.TWO) rules.actTwoFactor else 1
                    assertTrue(beat.points in rules.points * factor..(rules.points + rules.fastestBonus) * factor, "case $case: $beat")
                }
            }
        }
        assertTrue(escapes > 0 && written > 0 && caught > 0)
    }

    @Test
    fun the_line_light_and_closing_time_are_sealed_before_the_answer() {
        val dice = Dice(105)
        repeat(CASES) { case ->
            val seed = dice.nextInt(Int.MAX_VALUE)
            val left = Show(seed)
            val right = Show(seed)
            repeat(3 + dice.nextInt(12)) {
                val move = mark(dice)
                val time = left.cue.opensAt + dice.nextInt(400)
                left.press(move, time)
                right.press(move, time)
            }
            val sealed = left.cue
            assertEquals(sealed, right.cue, "case $case, seed $seed")
            val first = mark(dice)
            val second = first.shifted(1 + dice.nextInt(2))
            val (a, b) = if (case % 2 == 0) {
                assertTrue(left.press(first, left.now).isEmpty(), "case $case, seed $seed")
                assertTrue(right.press(second, right.now).isEmpty(), "case $case, seed $seed")
                assertEquals(sealed, left.cue, "case $case, seed $seed")
                assertEquals(sealed, right.cue, "case $case, seed $seed")
                left.advance(sealed.opensAt).single() to right.advance(sealed.opensAt).single()
            } else {
                assertTrue(left.advance(sealed.closesAt - 1).isEmpty(), "case $case, seed $seed")
                assertTrue(right.advance(sealed.closesAt - 1).isEmpty(), "case $case, seed $seed")
                assertEquals(sealed, left.cue, "case $case, seed $seed")
                assertEquals(sealed, right.cue, "case $case, seed $seed")
                left.press(first, sealed.closesAt - 1).single() to right.press(second, sealed.closesAt - 1).single()
            }
            assertEquals(sealed.read, a.read, "case $case, seed $seed")
            assertEquals(sealed.light, a.light, "case $case, seed $seed")
            assertEquals(a.read, b.read, "case $case, seed $seed")
            assertEquals(a.light, b.light, "case $case, seed $seed")
        }
    }

    @Test
    fun arbitrary_text_is_refused_or_round_trips_its_presses() {
        val dice = Dice(106)
        val alphabet = "1.LMR0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ-+ !\n\u0000\u00e9\ud83d\ude00"
        repeat(CASES) { case ->
            val text = when (case % 4) {
                0 -> Take(dice.nextInt(Int.MAX_VALUE), List(dice.nextInt(20)) { Press(mark(dice), it * 100) }).encode()
                1 -> "1${dice.nextInt(1000).toString(36)}." + List(dice.nextInt(30)) { alphabet[dice.nextInt(alphabet.length)] }.joinToString("")
                2 -> "1a." + "L1".repeat(390 + dice.nextInt(25))
                else -> List(dice.nextInt(80)) { Char(dice.nextInt(65_536)) }.joinToString("")
            }
            val take = Take.decode(text)
            if (take != null) {
                val decoded = assertNotNull(Take.decode(take.encode()), "case $case")
                assertEquals(take.presses, decoded.presses, "case $case")
                assertEquals(take.seed, decoded.seed, "case $case")
            }
        }
    }

    private fun credit(id: String, seed: Int, day: String = "2027-03-09", at: Long = seed.toLong()): Credit {
        val take = Take(seed, listOf(Press(Mark.entries[seed % 3], 0)))
        val summary = Summary.of(take.replay().beats)
        return Credit(id, "ABC", summary.score, summary.moves, summary.written, "", day, at, take.encode(), "contact")
    }

    @Test
    fun orders_keep_only_checked_credits_and_round_trip_the_ledger() {
        val dice = Dice(107)
        val credits = List(8) { credit("id$it", it, if (it % 2 == 0) "day1" else "day2") }
        repeat(CASES) { case ->
            var ledger = Ledger()
            val present = mutableSetOf<String>()
            val gone = mutableSetOf<String>()
            repeat(8) {
                val chosen = credits[dice.nextInt(credits.size)]
                val order = when (dice.nextInt(8)) {
                    0, 1 -> Order.Sign(chosen)
                    2 -> Order.Sign(chosen.copy(score = chosen.score + 1))
                    3 -> Order.Remove(chosen.id)
                    4 -> Order.Clear(chosen.day)
                    5 -> Order.ToBeat(if (dice.nextInt(2) == 0) null else chosen.id)
                    6 -> Order.ForgetContacts(dice.nextInt(10).toLong())
                    else -> Order.Change(Settings(event = "event${dice.nextInt(10)}", volume = dice.nextInt(101)))
                }
                when (order) {
                    is Order.Sign -> if (order.credit.score == chosen.score && chosen.id !in gone) present += chosen.id
                    is Order.Remove -> {
                        present -= order.id
                        gone += order.id
                    }
                    is Order.Clear -> {
                        val that = credits.filter { it.day == order.day && it.id in present }.map { it.id }.toSet()
                        present -= that
                        gone += that
                    }
                    else -> Unit
                }
                ledger = ledger.after(order)
                assertEquals(present, ledger.board.credits.map { it.id }.toSet(), "case $case, order $order")
                assertTrue(ledger.board.credits.all { it.checksOut() }, "case $case, order $order")
                assertEquals(ledger, Ledger.decode(Ledger.encode(ledger)), "case $case, order $order")
            }
        }
    }

    @Test
    fun boards_are_sorted_and_places_match_positions() {
        val dice = Dice(108)
        repeat(CASES) { case ->
            val credits = List(3 + dice.nextInt(12)) { index ->
                Credit("$index", "ABC", dice.nextInt(4), 0, 0, "", "day${dice.nextInt(2)}", dice.nextInt(20).toLong(), "")
            }
            val board = Board(credits)
            for (day in listOf("day0", "day1")) {
                val sorted = board.on(day)
                assertEquals(credits.count { it.day == day }, sorted.size, "case $case")
                for ((a, b) in sorted.zipWithNext()) {
                    assertTrue(a.score > b.score || (a.score == b.score && a.at <= b.at), "case $case: $a / $b")
                }
                sorted.forEachIndexed { index, credit -> assertEquals(index + 1, board.place(credit), "case $case") }
            }
        }
    }

    private companion object {
        const val CASES = 2_000
    }
}
