package offscript.core

/** What happened at the booth on one day, for the events team. It counts contacts and never holds one. */
data class DayReport(
    val players: Int,
    val moves: Int,
    val written: Int,
    /** How many of the moves luck would have written. */
    val luck: Int,
    /** From the first run to the last, with the empty hours in between. */
    val hours: List<Hour>,
    val hardest: Credit?,
    val easiest: Credit?,
    val habits: List<HabitCount>,
    /** Players the machine found no habit for. */
    val unread: Int,
    val contacts: Int,
)

data class Hour(val hour: Int, val players: Int)

data class HabitCount(val habit: String, val players: Int)

/** [hourOf] turns the time of a run into the local hour, because the rules know no time zone. */
fun Board.report(day: String, hourOf: (Long) -> Int): DayReport {
    val today = credits.filter { it.day == day }
    val counts = IntArray(24)
    for (credit in today) counts[hourOf(credit.at)]++
    val first = counts.indexOfFirst { it > 0 }
    val last = counts.indexOfLast { it > 0 }
    val hours = if (first < 0) emptyList() else (first..last).map { Hour(it, counts[it]) }
    val moves = today.sumOf { it.moves }
    val unread = Script.describe(null)
    val habits = today.filter { it.habit != unread }
        // The habit itself, without how often it came up.
        .groupingBy { it.habit.substringBefore(". ") }
        .eachCount()
        .map { HabitCount(it.key, it.value) }
        .sortedWith(compareByDescending<HabitCount> { it.players }.thenBy { it.habit })
        .take(3)

    // Shares are compared by multiplying across, so that equal ones are equal.
    fun extreme(easiest: Boolean): Credit? = today.filter { it.moves > 0 }.reduceOrNull { best, next ->
        val comparison = (next.written.toLong() * best.moves).compareTo(best.written.toLong() * next.moves)
        val betterShare = if (easiest) comparison > 0 else comparison < 0
        val betterTie = comparison == 0 && (next.moves > best.moves || (next.moves == best.moves && next.at < best.at))
        if (betterShare || betterTie) next else best
    }?.copy(contact = null)

    return DayReport(
        players = today.size,
        moves = moves,
        written = today.sumOf { it.written },
        luck = ((moves.toLong() + 1) / 3).toInt(),
        hours = hours,
        hardest = extreme(easiest = false),
        easiest = extreme(easiest = true),
        habits = habits,
        unread = today.count { it.habit == unread },
        contacts = today.count { it.contact != null },
    )
}

/** The day in plain words, one fact to a sentence. */
fun DayReport.sentences(): List<String> {
    if (players == 0) return listOf("Nobody has signed yet.")
    val busiest = hours.maxBy { it.players }
    val lines = mutableListOf(
        "${players.people()}. The busiest hour was ${busiest.hour.clock()} to ${(busiest.hour + 1).clock()}, with ${busiest.players.commas()}.",
    )
    if (moves > 0) lines += "The machine wrote ${written.commas()} of ${moves.commas()} moves. Luck would write ${luck.commas()}."
    if (hardest != null) lines += "The hardest to read was ${hardest.name}, with ${hardest.percent()}% written."
    if (easiest != null) lines += "The easiest to read was ${easiest.name}, with ${easiest.percent()}% written."
    habits.firstOrNull()?.let { lines += "The most common habit, with ${it.players.people()}: ${it.habit}." }
    if (unread > 0) lines += "${unread.people()} had no habit."
    if (contacts > 0) lines += "${contacts.people()} left a contact."
    return lines
}

private fun Int.commas(): String = toString().reversed().chunked(3).joinToString(",").reversed()

private fun Int.people(): String = "${commas()} ${if (this == 1) "player" else "players"}"

private fun Int.clock(): String = "${toString().padStart(2, '0')}:00"

private fun Credit.percent(): Long = (written.toLong() * 100 + moves / 2) / moves
