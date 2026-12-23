package offscript.core

import java.io.File
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Measures the reader on people it was not made for: pairs playing rock, paper, scissors against each other
 * (Brockbank and Vul, 2021). Each throw becomes a mark. The throw that would have been beaten stands in for the light, so
 * "caught" means "lost".
 *
 * Usage: ./gradlew :core:readPeople --args=path/to/file.csv
 */
fun main(arguments: Array<String>) {
    val throws = listOf("rock", "paper", "scissors")
    val rows = File(arguments.first()).readLines()
    val names = rows.first().split(",")

    fun List<String>.at(name: String) = this[names.indexOf(name)]
    val games = rows.drop(1).map { it.split(",") }.filter { it.at("player_move") in throws }.groupBy { it.at("game_id") }
    val people = games.values.flatMap { game ->
        val both = game.groupBy { it.at("player_id") }.values.map { mine ->
            mine.associate { it.at("round_index").toInt() to throws.indexOf(it.at("player_move")) }
        }
        if (both.size != 2) emptyList() else listOf(both[0] to both[1], both[1] to both[0])
    }.mapNotNull { (mine, theirs) ->
        val rounds = mine.keys.intersect(theirs.keys).sorted().take(MOVES)
        if (rounds.size < MOVES) null else rounds.map { Mark.entries[mine.getValue(it)] to Mark.entries[(theirs.getValue(it) + 2) % 3] }
    }
    report("People", people)
    val random = Random(1)
    report("The same games with moves drawn by lot", people.map { run -> run.map { Mark.entries[random.nextInt(3)] to it.second } })
}

private const val MOVES = 45

private fun report(name: String, people: List<List<Pair<Mark, Mark>>>) {
    val calls = people.map { run ->
        val reader = Reader()
        run.map { (move, light) ->
            val reading = reader.read()
            reader.observe(move, light)
            Triple(reading.top == move, reading.confidence, reading.least == move)
        }
    }
    // Two opponents share a game, so the uncertainty is worked out from games, not from players.
    val rates = calls.chunked(2).map { game -> game.flatten().let { lines -> lines.count { it.first }.toDouble() / lines.size } }
    val mean = rates.average()
    val error = sqrt(rates.sumOf { (it - mean) * (it - mean) } / (rates.size - 1) / rates.size)
    val late = calls.flatMap { it.drop(MOVES * 5 / 9) }
    val sure = calls.flatten().filter { it.second >= Rules().hideAbove }
    println("$name: ${people.size} players in ${rates.size} games, the first $MOVES moves of each")
    println(
        "  written correctly: %.1f%% (95%% range %.1f to %.1f), luck gives 33.3%%".format(
            mean * 100, (mean - 1.96 * error) * 100,
            (mean + 1.96 * error) * 100,
        ),
    )
    println("  in the last four ninths, as in act two: %.1f%%".format(late.count { it.first } * 100.0 / late.size))
    println("  when sure enough to hide it: %.1f%% of %d lines".format(sure.count { it.first } * 100.0 / sure.size, sure.size))
    println("  went to the mark it found least likely: %.1f%%".format(calls.flatten().count { it.third } * 100.0 / calls.flatten().size))
}
