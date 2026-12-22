package offscript.core

/** What the machine expects before a move: a chance for each mark, in the order of [Mark.entries]. */
class Reading(val chances: List<Double>) {
    /** The mark it writes into the script. */
    val top: Mark = Mark.entries[chances.indices.maxBy { chances[it] }]

    /** The mark it finds least likely, where a light can land without giving anything away. */
    val least: Mark = Mark.entries[chances.indices.minBy { chances[it] }]

    val confidence: Double = chances.max()
}

/**
 * Learns one player from nothing, during one run, and predicts the next move.
 *
 * Several simple observers each watch one kind of habit ("after LEFT", "after being caught", "the last time this
 * sequence came up"). Their opinions are multiplied together, each raised to a weight, and the weights move towards
 * the observers that were right about this player. The method is context mixing, as in text compressors.
 */
class Reader {
    private val moves = mutableListOf<Mark>()
    private val lights = mutableListOf<Mark>()
    private val counts = List(CONTEXTS.size) { mutableMapOf<Int, DoubleArray>() }
    private val weights = DoubleArray(CONTEXTS.size + EXTRA) { START_WEIGHTS[it] }

    val seen: Int get() = moves.size

    fun read(): Reading = Reading(mix(opinions()).toList())

    /** Learns from a finished move: where the player went, and where the light landed. */
    fun observe(move: Mark, light: Mark) {
        val opinions = opinions()
        val mixed = mix(opinions)
        for (i in weights.indices) {
            var expected = 0.0
            for (s in 0 until Mark.SIZE) expected += mixed[s] * Numbers.ln(opinions[i][s])
            val gradient = Numbers.ln(opinions[i][move.ordinal]) - expected
            weights[i] = (weights[i] + LEARNING_RATE * gradient).coerceIn(0.0, MAX_WEIGHT)
        }
        CONTEXTS.forEachIndexed { i, context ->
            val key = context.key(moves, lights) ?: return@forEachIndexed
            val slot = counts[i].getOrPut(key) { DoubleArray(Mark.SIZE) }
            for (s in slot.indices) slot[s] *= context.memory
            slot[context.encode(move, moves)] += 1.0
        }
        moves += move
        lights += light
    }

    private fun mix(opinions: List<DoubleArray>): DoubleArray {
        val scores = DoubleArray(Mark.SIZE)
        for (i in opinions.indices) {
            for (s in scores.indices) scores[s] += weights[i] * Numbers.ln(opinions[i][s])
        }
        val top = scores.max()
        val raw = DoubleArray(Mark.SIZE) { Numbers.exp(scores[it] - top) }
        val total = raw.sum()
        return DoubleArray(Mark.SIZE) { (raw[it] / total) * (1 - FLOOR * Mark.SIZE) + FLOOR }
    }

    private fun opinions(): List<DoubleArray> = buildList {
        CONTEXTS.forEachIndexed { i, context -> add(opinionOf(i, context)) }
        add(echo())
        add(habitOfMostPeople())
    }

    private fun opinionOf(index: Int, context: Context): DoubleArray {
        val slot = context.key(moves, lights)?.let { counts[index][it] } ?: return uniform()
        val total = slot.sum() + PRIOR
        val opinion = DoubleArray(Mark.SIZE)
        for (s in slot.indices) opinion[context.decode(s, moves).ordinal] = (slot[s] + PRIOR / Mark.SIZE) / total
        return opinion
    }

    /** Finds the last time the most recent moves came in this order, and expects what followed. */
    private fun echo(): DoubleArray {
        var bestLength = 0
        var follower: Mark? = null
        for (end in moves.size - 2 downTo 0) {
            var length = 0
            while (length <= end && length < LONGEST_ECHO && moves[end - length] == moves[moves.size - 1 - length]) length++
            if (length > bestLength) {
                bestLength = length
                follower = moves[end + 1]
            }
        }
        val expected = follower ?: return uniform()
        if (bestLength < 2) return uniform()
        val strength = bestLength.toDouble() / (bestLength + 2.0)
        return DoubleArray(Mark.SIZE) {
            if (it == expected.ordinal) (1 + 2 * strength) / Mark.SIZE else (1 - strength) / Mark.SIZE
        }
    }

    /** People asked to be unpredictable repeat themselves less often than luck would. */
    private fun habitOfMostPeople(): DoubleArray {
        val last = moves.lastOrNull() ?: return uniform()
        return DoubleArray(Mark.SIZE) { if (it == last.ordinal) STAY_PUT else (1 - STAY_PUT) / 2 }
    }

    private fun uniform() = DoubleArray(Mark.SIZE) { 1.0 / Mark.SIZE }

    /** One kind of habit: what the player saw ([key]), and whether the answer is a mark or a step from the last mark. */
    private class Context(
        val memory: Double,
        val relative: Boolean,
        val key: (moves: List<Mark>, lights: List<Mark>) -> Int?,
    ) {
        fun encode(move: Mark, moves: List<Mark>): Int = if (relative) move.stepsFrom(moves.last()) else move.ordinal

        fun decode(symbol: Int, moves: List<Mark>): Mark =
            if (relative) moves.last().shifted(symbol) else Mark.entries[symbol]
    }

    private companion object {
        const val PRIOR = 1.2
        const val LEARNING_RATE = 0.12
        const val MAX_WEIGHT = 2.5
        const val FLOOR = 0.01
        const val STAY_PUT = 0.24
        const val LONGEST_ECHO = 8
        const val EXTRA = 2

        val CONTEXTS = listOf(
            Context(0.92, relative = false) { _, _ -> 0 },
            Context(0.90, relative = false) { m, _ -> recent(m, 1) },
            Context(0.90, relative = false) { m, _ -> recent(m, 2) },
            Context(0.92, relative = false) { m, _ -> recent(m, 3) },
            Context(0.90, relative = true) { m, _ -> if (m.size < 2) null else m.last().stepsFrom(m[m.size - 2]) },
            Context(0.92, relative = true) { m, l -> if (m.isEmpty()) null else l.last().stepsFrom(m.last()) },
            Context(0.92, relative = false) { _, l -> l.lastOrNull()?.ordinal },
        )

        val START_WEIGHTS = doubleArrayOf(0.35, 0.55, 0.50, 0.40, 0.55, 0.45, 0.30, 0.45, 0.80)

        fun recent(moves: List<Mark>, length: Int): Int? {
            if (moves.size < length) return null
            var key = 0
            for (i in 1..length) key = key * Mark.SIZE + moves[moves.size - i].ordinal
            return key
        }
    }
}
