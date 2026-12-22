package offscript.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the stage tells the page. */
@Serializable
sealed interface Message {
    /** A screen that has just opened asks for the state of play. */
    @Serializable
    data object Hello : Message

    /** Nobody is playing. */
    @Serializable
    data class House(val board: Board, val day: String, val event: String = "", val newest: String? = null) : Message

    @Serializable
    data class Rise(val act: Act) : Message

    /** A line is written. It says that there is one, and never what it says. */
    @Serializable
    data class Sealed(val index: Int, val act: Act) : Message

    @Serializable
    data class Settled(val beat: Beat) : Message

    @Serializable
    data class Interval(val summary: Summary) : Message

    @Serializable
    data class Curtain(val summary: Summary, val take: String) : Message

    @Serializable
    data object WalkedOut : Message

    /** Everything so far, for a screen that joins during a run. */
    @Serializable
    data class SoFar(val act: Act, val beats: List<Beat>) : Message

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun encode(message: Message): String = json.encodeToString(serializer(), message)

        fun decode(text: String): Message? = runCatching { json.decodeFromString(serializer(), text) }.getOrNull()
    }
}
