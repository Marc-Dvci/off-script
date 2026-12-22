package offscript.core

import kotlinx.serialization.Serializable

/** One player on the day's cast list. */
@Serializable
data class Credit(
    val id: String,
    val name: String,
    val score: Int,
    val moves: Int,
    val written: Int,
    val habit: String,
    /** The local date at the booth, as 2027-03-09. */
    val day: String,
    val at: Long,
    /** The run itself, see [Take]. */
    val take: String,
    /** Filled in only when the booth asks for it and the player agrees. */
    val contact: String? = null,
)

/** The day's cast list. The highest score is first; between equal scores, whoever played first. */
@Serializable
data class Board(val credits: List<Credit> = emptyList(), val toBeat: String? = null) {
    fun on(day: String): List<Credit> =
        credits.filter { it.day == day }.sortedWith(compareByDescending<Credit> { it.score }.thenBy { it.at })

    /** The run staff have chosen as the one to beat, or the best of the day. */
    fun leader(day: String): Credit? = credits.find { it.id == toBeat } ?: on(day).firstOrNull()

    fun place(credit: Credit): Int = on(credit.day).indexOfFirst { it.id == credit.id } + 1

    fun with(credit: Credit): Board = copy(credits = credits.filter { it.id != credit.id } + credit)

    fun without(id: String): Board =
        copy(credits = credits.filter { it.id != id }, toBeat = toBeat.takeIf { it != id })

    fun pinned(id: String?): Board = copy(toBeat = id)

    fun cleared(day: String): Board = credits.filter { it.day == day }.fold(this) { board, credit -> board.without(credit.id) }

    /** Removes what players left to be contacted, once staff have exported it. */
    fun withoutContacts(): Board = copy(credits = credits.map { it.copy(contact = null) })

    fun csv(): String = (listOf(HEADER) + credits.sortedBy { it.at }.map { it.row() }).joinToString("\r\n", postfix = "\r\n")

    private fun Credit.row() = listOf(day, name, score, moves, written, habit, contact.orEmpty()).joinToString(",") { cell(it.toString()) }

    /** Quotes a cell when needed, and defuses text that a spreadsheet would run as a formula. */
    private fun cell(text: String): String {
        val safe = if (text.isNotEmpty() && text[0] in FORMULA) "'$text" else text
        return if (safe.any { it in ",\"\r\n" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    companion object {
        /** Signs that make a spreadsheet run a cell as a formula, in their narrow and their wide form. */
        private const val FORMULA = "=+-@\t\r\uFF1D\uFF0B\uFF0D\uFF20"
        const val HEADER = "day,name,score,moves,written by the machine,habit,contact"
    }
}

/** Three letters, as in an arcade, without the ones a booth does not want on its wall. */
object Initials {
    const val LENGTH = 3
    const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private val REFUSED = setOf(
        "ASS", "CUM", "FAG", "FAP", "FUC", "FUK", "FUX", "GAS", "HOE", "JEW", "KKK", "KYS", "NIG", "PIS", "SEX", "SHT", "TIT", "WTF",
        "A55", "S3X", "N1G", "F4G",
    )

    fun allowed(name: String): Boolean = name.length == LENGTH && name.all { it in ALPHABET } && name !in REFUSED
}
