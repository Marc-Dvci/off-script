package offscript.core

import kotlinx.serialization.Serializable

/** What the booth staff can change. */
@Serializable
data class Settings(
    /** Shown on the queue's screen, for example the name of the event. */
    val event: String = "",
    val volume: Int = 80,
    /** Ask players for a way to reach them. Off unless staff turn it on. */
    val askContact: Boolean = false,
    /** The sentence players agree to when they leave a contact. */
    val contactText: String = "The organisers may contact me about this event. My details are kept on this computer only.",
)
