package offscript.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A change to what the booth remembers. */
@Serializable
sealed interface Order {
    @Serializable
    data class Sign(val credit: Credit) : Order

    @Serializable
    data class Remove(val id: String) : Order

    /** Chooses the run everyone has to beat, or none. */
    @Serializable
    data class ToBeat(val id: String?) : Order

    @Serializable
    data class Clear(val day: String) : Order

    @Serializable
    data object ForgetContacts : Order

    @Serializable
    data class Change(val settings: Settings) : Order
}

/** Everything the booth remembers between players. The browser and the booth server follow the same rules. */
@Serializable
data class Ledger(val board: Board = Board(), val settings: Settings = Settings()) {
    /** The ledger after an order. A run that does not check out is left out. */
    fun after(order: Order): Ledger = when (order) {
        is Order.Sign -> if (order.credit.checksOut()) copy(board = board.with(order.credit)) else this
        is Order.Remove -> copy(board = board.without(order.id))
        is Order.ToBeat -> copy(board = board.pinned(order.id))
        is Order.Clear -> copy(board = board.cleared(order.day))
        Order.ForgetContacts -> copy(board = board.withoutContacts())
        is Order.Change -> copy(settings = order.settings)
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun encode(ledger: Ledger): String = json.encodeToString(serializer(), ledger)

        fun decode(text: String): Ledger? = runCatching { json.decodeFromString(serializer(), text) }.getOrNull()

        fun encode(order: Order): String = json.encodeToString(Order.serializer(), order)

        fun decodeOrder(text: String): Order? = runCatching { json.decodeFromString(Order.serializer(), text) }.getOrNull()
    }
}

/** Plays the run again and compares it with what the credit says. */
fun Credit.checksOut(): Boolean {
    if (!Initials.allowed(name)) return false
    val run = Take.decode(take)?.replay() ?: return false
    val summary = Summary.of(run.beats)
    return summary.score == score && summary.moves == moves && summary.written == written
}
