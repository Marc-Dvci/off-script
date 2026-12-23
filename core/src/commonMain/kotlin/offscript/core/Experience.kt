package offscript.core

/**
 * What the reader has seen of other people: a small network that watched 192 of them try to stay ahead of a program that was
 * predicting them. It knows how habits tend to go on, and nothing about the player in front of it.
 *
 * It is a gated recurrent unit. After every move it updates a memory of [UNITS] numbers, and from that memory it gives each
 * mark a chance. It was trained with the marks shuffled, and it answers with the mean over the six ways of naming them, so
 * left, middle and right are treated alike.
 */
internal class Experience {
    private val memories = Array(NAMINGS.size) { step(DoubleArray(UNITS), null, null) }

    fun observe(move: Mark, light: Mark) {
        for (i in memories.indices) memories[i] = step(memories[i], NAMINGS[i][move.ordinal], NAMINGS[i][light.ordinal])
    }

    fun opinion(): DoubleArray {
        val opinion = DoubleArray(Mark.SIZE)
        for (i in memories.indices) {
            val chances = Numbers.shares(through(ANSWER, memories[i], ANSWER_BIAS))
            for (s in opinion.indices) opinion[s] += chances[NAMINGS[i][s]] / NAMINGS.size
        }
        return opinion
    }

    private companion object {
        const val UNITS = ExperienceNumbers.UNITS

        val NAMINGS = listOf(
            intArrayOf(0, 1, 2), intArrayOf(0, 2, 1), intArrayOf(1, 0, 2),
            intArrayOf(1, 2, 0), intArrayOf(2, 0, 1), intArrayOf(2, 1, 0),
        )

        // Tables are stored column by column. SEEN has three columns for the move and three for the light. In each column, the first
        // third decides what to forget, the second what to keep, the last what is new.
        val SEEN = decode(ExperienceNumbers.SEEN)
        val KEPT = decode(ExperienceNumbers.KEPT)
        val SEEN_BIAS = decode(ExperienceNumbers.SEEN_BIAS)
        val KEPT_BIAS = decode(ExperienceNumbers.KEPT_BIAS)
        val ANSWER = decode(ExperienceNumbers.ANSWER)
        val ANSWER_BIAS = decode(ExperienceNumbers.ANSWER_BIAS)

        const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+-"

        /** Two letters a number, in steps of 1/256, which the browser and the server hold exactly. */
        fun decode(text: String) = DoubleArray(text.length / 2) {
            (LETTERS.indexOf(text[2 * it]) * LETTERS.length + LETTERS.indexOf(text[2 * it + 1]) - 2048) / 256.0
        }

        /** Adds up a table's columns, each times one number of the memory. */
        fun through(table: DoubleArray, memory: DoubleArray, bias: DoubleArray): DoubleArray {
            val sums = bias.copyOf()
            for (column in memory.indices) {
                val value = memory[column]
                val start = column * sums.size
                for (row in sums.indices) sums[row] += table[start + row] * value
            }
            return sums
        }

        fun step(memory: DoubleArray, move: Int?, light: Int?): DoubleArray {
            val kept = through(KEPT, memory, KEPT_BIAS)
            val seen = SEEN_BIAS.copyOf()
            for (column in listOfNotNull(move, light?.plus(Mark.SIZE))) for (row in seen.indices) seen[row] += SEEN[column * seen.size + row]
            return DoubleArray(UNITS) { i ->
                val forget = Numbers.sigmoid(seen[i] + kept[i])
                val keep = Numbers.sigmoid(seen[UNITS + i] + kept[UNITS + i])
                val fresh = Numbers.tanh(seen[2 * UNITS + i] + forget * kept[2 * UNITS + i])
                (1 - keep) * fresh + keep * memory[i]
            }
        }
    }
}
