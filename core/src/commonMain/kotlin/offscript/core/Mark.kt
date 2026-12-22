package offscript.core

import kotlinx.serialization.Serializable

/** The three taped crosses on the stage, seen from behind the performer. */
@Serializable
enum class Mark {
    LEFT,
    MIDDLE,
    RIGHT,
    ;

    /** The mark [steps] further round, so habits can be stored relative to where the player stands. */
    fun shifted(steps: Int): Mark = entries[(ordinal + steps + SIZE) % SIZE]

    /** How many steps round from [other] to this mark: 0, 1 or 2. */
    fun stepsFrom(other: Mark): Int = (ordinal - other.ordinal + SIZE) % SIZE

    companion object {
        const val SIZE = 3
    }
}
