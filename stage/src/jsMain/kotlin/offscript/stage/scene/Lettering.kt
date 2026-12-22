package offscript.stage.scene

import kotlinx.browser.document
import offscript.stage.gl.Canvas
import org.w3c.dom.CENTER
import org.w3c.dom.CanvasLineCap
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.CanvasTextAlign
import org.w3c.dom.CanvasTextBaseline
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.LEFT
import org.w3c.dom.MIDDLE
import org.w3c.dom.RIGHT
import org.w3c.dom.ROUND

/** Words cut out of light, in the air of the stage, and the ring of LEDs round the balcony. */
class Lettering(private val canvas: Canvas, private val renderer: Renderer) {
    private val air = sheet(1600, 900)
    private val ring = sheet(3136, 80)
    private var ringShows = ""

    /** The picture's width for a height of 900, so that letters keep their shape on any screen. */
    private val wide: Double get() = 900.0 * canvas.element.width / canvas.element.height

    private fun sheet(width: Int, height: Int): CanvasRenderingContext2D {
        val element = document.createElement("canvas") as HTMLCanvasElement
        element.width = width
        element.height = height
        return element.getContext("2d") as CanvasRenderingContext2D
    }

    private fun CanvasRenderingContext2D.clean() {
        setTransform(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
        clearRect(0.0, 0.0, canvas.width.toDouble(), canvas.height.toDouble())
    }

    private fun onAir(draw: CanvasRenderingContext2D.(wide: Double) -> Unit) {
        val width = wide
        air.clean()
        air.scale(1600 / width, 1.0)
        air.textAlign = CanvasTextAlign.CENTER
        air.textBaseline = CanvasTextBaseline.MIDDLE
        air.fillStyle = PAPER
        air.draw(width)
        this.canvas.copy(air.canvas, renderer.words)
    }

    /** The size at which [text] fills no more than [share] of the width. */
    private fun fit(text: String, share: Double, most: Double, width: Double) = minOf(most, width * share / (text.length * LETTER))

    /** One or two lines in the light. */
    fun say(vararg lines: String, size: Double = 92.0, y: Double = 250.0) = onAir { width ->
        val letters = lines.minOf { fit(it, .92, size, width) }
        font = "700 ${letters}px $FACE"
        lines.forEachIndexed { i, line -> fillText(line, width / 2, y + i * letters * 1.12) }
    }

    /** The name of the game: typed, with a correction in red. [drawn] is how much of the correction is on the page. */
    fun title(drawn: Double, prompt: String, note: String) = onAir { width ->
        val size = fit("SCRIPT", .60, 300.0, width)
        val typed = size * LETTER * 6
        val left = width / 2 - typed / 2
        font = "700 ${size}px $FACE"
        fillText("SCRIPT", width / 2, 330.0)
        val high = size * .56
        val (long, strokes) = Pencil.word("off", 5)
        val caret = listOf(left - size * .16 to 330 + size * .52, left - size * .015 to 330 + size * .20, left + size * .10 to 330 + size * .54)
        val line = strokes.map { s -> s.points.map { (x, y) -> left - size * .30 + (x - long / 2 + .28) * high to 330 - size * .86 + y * high } }
        red(listOf(caret) + line, size * .034, drawn)
        if (prompt.isNotEmpty()) {
            font = "700 ${fit(prompt, .8, 34.0, width)}px $FACE"
            fillText(prompt, width / 2, 812.0)
        }
        if (note.isNotEmpty()) {
            font = "400 ${fit(note, .8, 26.0, width)}px $FACE"
            globalAlpha = .75
            fillText(note, width / 2, 856.0)
            globalAlpha = 1.0
        }
    }

    /** What to do, and the key for each mark, over the marks themselves. */
    fun rule(marks: List<Pair<Double, Double>>, touch: Boolean) = onAir { width ->
        val lines = listOf("Don't be where", "the light lands.")
        val size = fit(lines[1], .8, 92.0, width)
        font = "700 ${size}px $FACE"
        lines.forEachIndexed { i, line -> fillText(line, width / 2, 215 + i * size * 1.1) }
        font = "700 ${minOf(76.0, width * .09)}px $FACE"
        val keys = if (touch) listOf("tap", "tap", "tap") else listOf("\u2190", "\u2193", "\u2192")
        marks.forEachIndexed { i, (x, y) -> fillText(keys[i], (x * .5 + .5) * width, (.5 - y * .5) * 900) }
    }

    fun clear() = onAir { }

    /** The word on the performer's back. */
    fun printBack() {
        val cloth = sheet(512, 128)
        cloth.textAlign = CanvasTextAlign.CENTER
        cloth.textBaseline = CanvasTextBaseline.MIDDLE
        cloth.fillStyle = "#000"
        cloth.font = "700 138px $FACE"
        cloth.fillText("PLAYER", 256.0, 72.0)
        canvas.copy(cloth.canvas, renderer.back)
    }

    private fun CanvasRenderingContext2D.red(strokes: List<List<Pair<Double, Double>>>, thick: Double, drawn: Double) {
        strokeStyle = RED
        lineCap = CanvasLineCap.ROUND
        val paths = strokes.map { Pencil.smooth(it) }
        var budget = (paths.sumOf { it.size } * drawn).toInt()
        for (path in paths) {
            for (i in 1 until path.size) {
                if (budget-- <= 0) return
                lineWidth = thick * (.82 + .30 * kotlin.math.sin(i * .37))
                beginPath()
                moveTo(path[i - 1].first, path[i - 1].second)
                lineTo(path[i].first, path[i].second)
                stroke()
            }
        }
    }

    /** The LEDs: [left] and [right] of the middle, and a red line through the left one when the machine was wrong. */
    fun ring(left: String, right: String, struck: Boolean = false) {
        val key = "$left|$right|$struck"
        if (key == ringShows) return
        ringShows = key
        ring.clean()
        ring.fillStyle = PAPER
        ring.textBaseline = CanvasTextBaseline.MIDDLE
        ring.font = "700 82px $FACE"
        ring.textAlign = CanvasTextAlign.RIGHT
        ring.fillText(left, 1568.0 - 190, 47.0)
        if (struck) {
            ring.fillStyle = RED
            ring.fillRect(1568.0 - 190 - left.length * 82 * LETTER - 8, 36.0, left.length * 82 * LETTER + 16, 9.0)
            ring.fillStyle = PAPER
        }
        ring.textAlign = CanvasTextAlign.LEFT
        ring.fillText(right, 1568.0 + 190, 47.0)
        canvas.copy(ring.canvas, renderer.ribbon)
    }

    private companion object {
        const val FACE = "'Courier Prime', 'Courier New', monospace"
        const val PAPER = "#fff6e6"
        const val RED = "#f0141c"

        /** Width of a letter of this typeface for a size of one. */
        const val LETTER = .6
    }
}
