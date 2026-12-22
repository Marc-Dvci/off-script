package offscript.stage.scene

import offscript.core.Dice
import offscript.stage.gl.Vec3

/** The red pencil: letters and strokes as a hand would draw them, slightly different every time. */
object Pencil {
    /** One movement of the pencil: points in a box one unit high, y downwards. */
    class Stroke(val points: List<Pair<Double, Double>>)

    private fun stroke(vararg xy: Double) = Stroke(xy.toList().chunked(2).map { it[0] to it[1] })

    /** Capital letters for the three marks, and the small letters of the title. */
    private val letters: Map<Char, Pair<Double, List<Stroke>>> = mapOf(
        'L' to (.56 to listOf(stroke(.10, .02, .07, .50, .08, .97, .30, .95, .54, .90))),
        'E' to (.60 to listOf(stroke(.50, .04, .12, .06, .09, .50, .10, .96, .56, .92), stroke(.11, .50, .30, .47, .46, .47))),
        'F' to (.58 to listOf(stroke(.12, .02, .09, .50, .10, 1.0), stroke(.10, .05, .34, .03, .56, .02), stroke(.10, .47, .28, .45, .44, .45))),
        'T' to (.64 to listOf(stroke(.02, .07, .32, .04, .64, .03), stroke(.34, .04, .32, .50, .33, 1.0))),
        'M' to (.86 to listOf(stroke(.07, 1.0, .12, .50, .16, .03, .30, .42, .42, .70, .56, .38, .70, .02, .75, .50, .80, .99))),
        'I' to (.24 to listOf(stroke(.12, .02, .11, .50, .12, .98))),
        'D' to (.66 to listOf(stroke(.11, .03, .09, .50, .10, .97), stroke(.02, .05, .34, .06, .60, .28, .62, .58, .42, .88, .05, .97))),
        'R' to (.66 to listOf(stroke(.11, 1.0, .10, .50, .11, .04, .36, .02, .56, .16, .50, .38, .13, .50, .34, .70, .62, .98))),
        'G' to (.70 to listOf(stroke(.62, .16, .40, .02, .14, .20, .06, .55, .20, .90, .46, .97, .63, .80, .62, .56, .40, .57))),
        'H' to (.68 to listOf(stroke(.10, .02, .08, .50, .09, 1.0), stroke(.58, .0, .57, .50, .60, .98), stroke(.09, .52, .32, .49, .58, .48))),
        'o' to (.52 to listOf(stroke(.34, .46, .16, .50, .07, .72, .17, .95, .36, .92, .46, .70, .38, .49, .28, .45))),
        'f' to (.40 to listOf(stroke(.46, .10, .34, .00, .22, .12, .19, .50, .17, 1.0), stroke(.02, .50, .20, .47, .40, .44))),
        'n' to (.50 to listOf(stroke(.08, .48, .09, .72, .08, .96, .12, .66, .26, .48, .38, .54, .40, .76, .44, .96))),
        '.' to (.20 to listOf(stroke(.08, .93, .12, .96))),
        ' ' to (.34 to emptyList()),
        'V' to (.62 to listOf(stroke(.04, 1.0, .32, .0, .60, 1.0))),
    )

    /** The strokes of a word, from the left edge, one unit high, and how wide it is. */
    fun word(text: String, seed: Int): Pair<Double, List<Stroke>> {
        val dice = Dice(seed)

        fun shake(size: Double) = (dice.nextDouble() - .5) * size
        var x = 0.0
        val out = mutableListOf<Stroke>()
        for (letter in text) {
            val (wide, strokes) = letters.getValue(letter)
            val lift = shake(.10)
            val lean = shake(.10) + .06
            for (one in strokes) {
                out += Stroke(one.points.map { (px, py) -> x + px + (1 - py) * lean + shake(.035) to py + lift + shake(.035) })
            }
            x += wide + .06
        }
        return x to out
    }

    /** A quick line through a word that is [wide] units long. */
    fun through(wide: Double, seed: Int): Stroke {
        val dice = Dice(seed)

        fun shake() = (dice.nextDouble() - .5) * .16
        return Stroke(listOf(-.12 to .62 + shake(), wide * .3 to .52 + shake() * .6, wide * .7 to .56 + shake() * .6, wide + .14 to .42 + shake()))
    }

    /** Points close together along a smooth curve through the given ones. */
    fun smooth(points: List<Pair<Double, Double>>, pieces: Int = 7): List<Pair<Double, Double>> {
        if (points.size < 3) return points
        val out = mutableListOf<Pair<Double, Double>>()
        for (i in 0 until points.size - 1) {
            val p0 = points[maxOf(i - 1, 0)]
            val p1 = points[i]
            val p2 = points[i + 1]
            val p3 = points[minOf(i + 2, points.size - 1)]
            for (k in 0 until pieces) {
                val t = k.toDouble() / pieces

                fun at(a: Double, b: Double, c: Double, d: Double) =
                    .5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)
                out += at(p0.first, p1.first, p2.first, p3.first) to at(p0.second, p1.second, p2.second, p3.second)
            }
        }
        return out + points.last()
    }

    /** The scribble across a pale copy on the stage: a ribbon of triangles facing the camera. */
    fun scribble(x: Double, seed: Int): Pair<FloatArray, IntArray> {
        val dice = Dice(seed)

        fun shake(size: Double) = (dice.nextDouble() - .5) * size
        val side = if (dice.nextDouble() < .5) -1.0 else 1.0
        val turns = listOf(-.50 to 1.52, .58 to 1.72, -.46 to 1.16, .54 to 1.30, -.52 to .70, .50 to .88, -.38 to .34)
            .map { (px, py) -> (px + shake(.22)) * side to py + shake(.16) }
        // The hand slows at each turn: two points close to the corner make it tight without a kink.
        val path = turns.flatMapIndexed { i, p ->
            fun near(q: Pair<Double, Double>) = p.first + (q.first - p.first) * .07 to p.second + (q.second - p.second) * .07
            listOfNotNull(turns.getOrNull(i - 1)?.let { near(it) }, turns.getOrNull(i + 1)?.let { near(it) })
        }
        val line = smooth(path, 12)
        val data = mutableListOf<Float>()
        val order = mutableListOf<Int>()
        for ((i, p) in line.withIndex()) {
            val next = line[minOf(i + 1, line.size - 1)]
            val before = line[maxOf(i - 1, 0)]
            val along = Vec3(next.first - before.first, next.second - before.second, 0.0).normalized()
            val wide = .015 + .006 * dice.nextDouble()
            for (edge in listOf(-1.0, 1.0)) {
                val at = listOf(x + p.first - along.y * wide * edge, p.second + along.x * wide * edge, .30)
                data += (at + listOf(i / (line.size - 1.0), edge, seed % 97 * .37)).map { it.toFloat() }
            }
            if (i > 0) order += listOf(0, 1, 2, 2, 1, 3).map { it + i * 2 - 2 }
        }
        return data.toFloatArray() to order.toIntArray()
    }
}
