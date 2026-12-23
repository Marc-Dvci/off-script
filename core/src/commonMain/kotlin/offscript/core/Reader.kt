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
 * Nine simple observers each watch one kind of habit ("after LEFT", "after being caught", "the last time this sequence came
 * up"). A tenth voice is [Experience], which has seen how other people behave. The ten opinions are multiplied together, each
 * raised to a weight, and the weights move towards those that were right about this player. The method is context mixing, as
 * in text compressors.
 *
 * The numbers below come from training/train.py.
 */
class Reader {
    private val moves = mutableListOf<Mark>()
    private val lights = mutableListOf<Mark>()
    private val experience = Experience()
    private val counts = List(OBSERVERS.size) { mutableMapOf<Int, DoubleArray>() }
    private val weights = START_WEIGHTS.copyOf()

    /** What the ten say about the next move, as logarithms. */
    private var opinions = opinions()

    val seen: Int get() = moves.size

    fun read(): Reading = Reading(mix(opinions).toList())

    /** Learns from a finished move: where the player went, and where the light landed. */
    fun observe(move: Mark, light: Mark) {
        val mixed = mix(opinions)
        val rate = SLOW_RATE + (FAST_RATE - SLOW_RATE) / (1 + moves.size * RATE_FALL)
        for (i in weights.indices) {
            var expected = 0.0
            for (s in 0 until Mark.SIZE) expected += mixed[s] * opinions[i][s]
            val gradient = opinions[i][move.ordinal] - expected
            weights[i] = (weights[i] + rate * gradient).coerceIn(0.0, MAX_WEIGHT)
        }
        OBSERVERS.forEachIndexed { i, observer ->
            val key = observer.key(moves, lights) ?: return@forEachIndexed
            val slot = counts[i].getOrPut(key) { DoubleArray(Mark.SIZE) }
            for (s in slot.indices) slot[s] *= observer.memory
            slot[observer.encode(move, moves)] += 1.0
        }
        experience.observe(move, light)
        moves += move
        lights += light
        opinions = opinions()
    }

    private fun mix(opinions: List<DoubleArray>): DoubleArray {
        val scores = DoubleArray(Mark.SIZE)
        for (i in opinions.indices) {
            for (s in scores.indices) scores[s] += weights[i] * opinions[i][s]
        }
        val shares = Numbers.shares(scores)
        return DoubleArray(Mark.SIZE) { shares[it] * (1 - FLOOR * Mark.SIZE) + FLOOR }
    }

    private fun opinions(): List<DoubleArray> {
        val chances = mutableListOf<DoubleArray>()
        for ((i, observer) in OBSERVERS.withIndex()) chances += opinionOf(i, observer, observer.startsFrom?.let { chances[it] })
        chances += echo()
        chances += experience.opinion()
        return chances.map { opinion -> DoubleArray(Mark.SIZE) { Numbers.ln(opinion[it]) } }
    }

    /** What the player did in this situation so far, on top of what was expected of anyone in it. */
    private fun opinionOf(index: Int, observer: Observer, simpler: DoubleArray?): DoubleArray {
        val key = observer.key(moves, lights) ?: return simpler ?: uniform()
        val slot = counts[index][key] ?: DoubleArray(Mark.SIZE)
        val total = slot.sum() + observer.patience
        val opinion = DoubleArray(Mark.SIZE)
        for (s in slot.indices) {
            val mark = observer.decode(s, moves).ordinal
            val expected = simpler?.get(mark) ?: observer.people?.get(key)?.get(s) ?: (1.0 / Mark.SIZE)
            opinion[mark] = (slot[s] + observer.patience * expected) / total
        }
        return opinion
    }

    /** Finds the last time the most recent moves came in this order, and expects what followed. */
    private fun echo(): DoubleArray {
        var bestLength = 0
        var follower: Mark? = null
        for (end in moves.size - 2 downTo 0) {
            var length = 0
            while (length <= end && length < ECHO.lastIndex && moves[end - length] == moves[moves.size - 1 - length]) length++
            if (length > bestLength) {
                bestLength = length
                follower = moves[end + 1]
            }
        }
        val expected = follower ?: return uniform()
        val strength = ECHO[bestLength]
        return DoubleArray(Mark.SIZE) { (1 - strength) / Mark.SIZE + if (it == expected.ordinal) strength else 0.0 }
    }

    private fun uniform() = DoubleArray(Mark.SIZE) { 1.0 / Mark.SIZE }

    /**
     * One kind of habit: what the player saw ([key]), and whether the answer is a mark or a step from the last mark.
     *
     * Old counts fade by [memory] each time the situation returns. [patience] is how many moves it takes to trust the player's
     * own counts over what was expected at first: the opinion of the simpler observer [startsFrom], or what [people] do.
     */
    private class Observer(
        val memory: Double,
        val patience: Double,
        val relative: Boolean = false,
        val people: List<List<Double>>? = null,
        val startsFrom: Int? = null,
        val key: (moves: List<Mark>, lights: List<Mark>) -> Int?,
    ) {
        fun encode(move: Mark, moves: List<Mark>): Int = if (relative) move.stepsFrom(moves.last()) else move.ordinal

        fun decode(symbol: Int, moves: List<Mark>): Mark =
            if (relative) moves.last().shifted(symbol) else Mark.entries[symbol]
    }

    private companion object {
        const val FAST_RATE = 0.051
        const val SLOW_RATE = 0.016
        const val RATE_FALL = 0.16
        const val MAX_WEIGHT = 4.0
        const val FLOOR = 0.01

        /** How far to trust an echo of 0, 1, 2... moves. */
        val ECHO = doubleArrayOf(0.0, 0.0, 0.22, 0.298, 0.388, 0.453, 0.503, 0.578, 0.63)

        val OBSERVERS = listOf(
            // How often the player stays put.
            Observer(0.923, 2.82, relative = true, people = listOf(listOf(0.26, 0.37, 0.37))) { m, _ -> if (m.isEmpty()) null else 0 },
            // Step after step: going round, or there and back.
            Observer(
                0.926, 3.147, relative = true,
                people = listOf(listOf(0.185, 0.407, 0.407), listOf(0.34, 0.337, 0.323), listOf(0.34, 0.323, 0.337)),
            ) { m, _ -> if (m.size < 2) null else m.last().stepsFrom(m[m.size - 2]) },
            // After the light: caught, or one mark round from it, or two.
            Observer(
                0.91, 0.974, relative = true,
                people = listOf(listOf(0.3, 0.35, 0.35), listOf(0.287, 0.357, 0.357), listOf(0.287, 0.357, 0.357)),
            ) { m, l -> if (m.isEmpty()) null else l.last().stepsFrom(m.last()) },
            // A favourite mark, then what follows one, two and three moves.
            Observer(0.931, 7.525) { _, _ -> 0 },
            Observer(0.916, 7.964, startsFrom = 3) { m, _ -> recent(m, 1) },
            Observer(0.92, 5.205, startsFrom = 4) { m, _ -> recent(m, 2) },
            Observer(0.927, 2.26, startsFrom = 5) { m, _ -> recent(m, 3) },
            // Towards the light's last place, or away from it.
            Observer(0.927, 1.1) { _, l -> l.lastOrNull()?.ordinal },
        )

        /** The observers above, the echo, and [Experience]. */
        val START_WEIGHTS = doubleArrayOf(0.06, 0.114, 0.12, 0.056, 0.046, 0.047, 0.047, 0.074, 0.078, 0.606)

        fun recent(moves: List<Mark>, length: Int): Int? {
            if (moves.size < length) return null
            var key = 0
            for (i in 1..length) key = key * Mark.SIZE + moves[moves.size - i].ordinal
            return key
        }
    }
}
