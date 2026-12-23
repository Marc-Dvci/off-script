package offscript.core

/**
 * Exponential, logarithm and random numbers built from basic arithmetic only.
 *
 * The browser plays a run and the booth server replays it to check the score. Library versions of exp and ln may differ
 * in the last bit between the two, which is enough to flip a close guess. Plus, times and divide never differ.
 */
internal object Numbers {
    private const val LN2 = 0.6931471805599453

    /** 1, 1, 1/2, 1/6... the series of the exponential. */
    private val SERIES = DoubleArray(15).also { series ->
        series[0] = 1.0
        for (i in 1 until series.size) series[i] = series[i - 1] / i
    }

    /** The powers of two that a Double can hold, from the smallest to the largest that [exp] needs. */
    private const val LOWEST_POWER = -1_022
    private val POWERS_OF_TWO = DoubleArray(1 + 1_023 - LOWEST_POWER).also { powers ->
        powers[-LOWEST_POWER] = 1.0
        for (i in -LOWEST_POWER + 1 until powers.size) powers[i] = powers[i - 1] * 2
        for (i in -LOWEST_POWER - 1 downTo 0) powers[i] = powers[i + 1] / 2
    }

    fun exp(x: Double): Double = exp(x, SERIES.lastIndex)

    private fun exp(x: Double, terms: Int): Double {
        if (x < -700.0) return 0.0
        val scaled = x / LN2
        val whole = if (scaled >= 0) (scaled + 0.5).toInt() else (scaled - 0.5).toInt()
        val rest = x - whole * LN2
        var sum = 0.0
        for (i in terms downTo 0) sum = sum * rest + SERIES[i]
        return sum * POWERS_OF_TWO[whole - LOWEST_POWER]
    }

    fun ln(x: Double): Double {
        require(x > 0) { "ln needs a positive number, got $x" }
        var mantissa = x
        var exponent = 0
        while (mantissa > 1.5) {
            mantissa /= 2
            exponent++
        }
        while (mantissa < 0.75) {
            mantissa *= 2
            exponent--
        }
        val y = (mantissa - 1) / (mantissa + 1)
        val square = y * y
        var power = y
        var sum = 0.0
        var i = 1
        while (i < 40) {
            sum += power / i
            power *= square
            i += 2
        }
        return 2 * sum + exponent * LN2
    }

    /** From 0 to 1. Ten terms are plenty for a network whose own numbers are rounded, and it needs hundreds of these a move. */
    fun sigmoid(x: Double): Double = 1 / (1 + exp(-x, 10))

    /** From -1 to 1. */
    fun tanh(x: Double): Double = 2 * sigmoid(2 * x) - 1

    /** Turns scores into chances that add up to one. */
    fun shares(scores: DoubleArray): DoubleArray {
        val top = scores.max()
        val raw = DoubleArray(scores.size) { exp(scores[it] - top) }
        val total = raw.sum()
        return DoubleArray(scores.size) { raw[it] / total }
    }
}

/** A small seeded generator (mulberry32) that gives the same sequence in the browser and on the JVM. */
class Dice(seed: Int) {
    private var state = seed

    fun nextDouble(): Double {
        state += 0x6D2B79F5
        var t = state
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        val bits = t xor (t ushr 14)
        return (bits ushr 1).toDouble() / 1073741824.0 / 2.0
    }

    fun nextInt(until: Int): Int = (nextDouble() * until).toInt().coerceAtMost(until - 1)
}
