package offscript.core

/** The words on the page the line reads while it waits. */
object Script {
    val opening = listOf(
        "A bare stage. Three marks. One light.",
        "Enter the player, sure of having free will.",
    )
    val interval = listOf(
        "The light goes out.",
        "It was never trying to catch you.",
    )
    const val ACT_TWO = "The light stops pretending. It goes first."
    const val WAITED = "The player waits. The light does not."
    const val WALKED_OUT = "Exit the player, without a word."
    const val CURTAIN = "Curtain."
    const val POINTS = "Points come only from moves it did not write."

    /**
     * The words around the hidden mark, chosen by position alone. They are on show before the player moves, so nothing
     * in them may depend on what the machine expects.
     */
    fun sealed(index: Int, act: Act): Pair<String, String> {
        val lines = if (act == Act.ONE) QUIET else OPEN
        return lines[index % lines.size]
    }

    /** The machine's remark in the margin once a move is known, or null when the red pencil says it all. */
    fun remark(beat: Beat): String? = when {
        beat.waited -> null
        beat.letGo -> LET_GO[beat.index % LET_GO.size]
        beat.written -> AS_WRITTEN[beat.index % AS_WRITTEN.size]
        beat.caught -> "Wrong. Lucky light."
        else -> null
    }

    fun describe(habit: Habit?): String {
        if (habit == null) return "No habit found. The machine has nothing on you."
        val count = "${habit.times} times out of ${habit.chances}."
        return when (val kind = habit.kind) {
            is Habit.Kind.After ->
                if (kind.first == kind.then) "After ${kind.first}, you stay there. $count" else "After ${kind.first}, you go ${kind.then}. $count"
            is Habit.Kind.Favourite -> "You keep choosing ${kind.mark}. $count"
            Habit.Kind.FollowsLight -> "You go where the light has just been. $count"
            Habit.Kind.ThereAndBack -> "You leave a mark and come straight back. $count"
            Habit.Kind.GoesRound -> "You visit the three marks in turn. $count"
            Habit.Kind.NeverStays -> "You hardly ever stay put. You moved $count"
        }
    }

    fun verdict(summary: Summary): String =
        "The machine wrote ${summary.written} of your ${summary.moves} moves. Luck would write ${summary.luck}."

    private val QUIET = listOf(
        "The player goes " to ".",
        "Then " to ".",
        "And now " to ".",
        "" to ", of course.",
        "The player goes " to ".",
        "Next, " to ".",
        "Freely, " to ".",
        "And then " to ".",
    )
    private val OPEN = listOf(
        "It has to be " to ".",
        "Already " to ".",
        "" to ". Obviously.",
        "The player goes " to ".",
        "Naturally, " to ".",
    )
    private val LET_GO = listOf("Knew it. Say nothing.", "Look away.", "Let them go.", "Knew that too.", "Miss, on purpose.", "Not yet.")
    private val AS_WRITTEN = listOf("As written.", "Word for word.", "To the letter.")
}
