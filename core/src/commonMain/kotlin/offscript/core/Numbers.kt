package offscript.core

/**
 * Exponential, logarithm and random numbers built from basic arithmetic only.
 *
 * The browser plays a run and the booth server replays it to check the score. Library versions of exp and ln may differ
 * in the last bit between the two, which is enough to flip a close guess. Plus, times and divide never differ.
 */
internal object Numbers {
    private const val LN2 = 0.6931471805599453

    fun exp(x: Double): Double {
        if (x < -700.0) return 0.0
        val scaled = x / LN2
        val whole = if (scaled >= 0) (scaled + 0.5).toInt() else (scaled - 0.5).toInt()
        val rest = x - whole * LN2
        var term = 1.0
        var sum = 1.0
        for (i in 1..14) {
            term *= rest / i
            sum += term
        }
        return sum * powerOfTwo(whole)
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

    private fun powerOfTwo(n: Int): Double {
        var result = 1.0
        val factor = if (n >= 0) 2.0 else 0.5
        repeat(if (n >= 0) n else -n) { result *= factor }
        return result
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
