package offscript.stage.page

import offscript.core.Act
import offscript.core.Beat
import offscript.core.Mark
import offscript.core.Script
import offscript.stage.scene.Pencil
import org.w3c.dom.Element
import org.w3c.dom.HTMLElement

/** One numbered line of the script: typed by the machine, then left alone or corrected in red. */
internal class Line(parent: Element, private val index: Int, act: Act) {
    val element: HTMLElement
    private val word: HTMLElement
    private val note: HTMLElement

    init {
        val (before, after) = Script.sealed(index, act)
        element = parent.add("p", "line")
        element.add("span", "no", "${index + 1}")
        val text = element.add("span", "text")
        text.add("span", text = before)
        word = text.add("span", "word sealed")
        // The bar is as wide as the longest mark, so its length gives nothing away.
        word.add("span", "bar")
        text.add("span", text = after)
        note = element.add("span", "note")
    }

    /** The move is known: takes the bar away, and lets the red pencil in when the machine was wrong. */
    fun settle(beat: Beat, quick: Boolean = false) {
        word.classList.remove("sealed")
        if (beat.waited) {
            element.classList.add("waited")
            element.querySelector(".text")!!.textContent = Script.WAITED
            return
        }
        word.add("span", "mark", beat.read.name)
        word.style.width = "${beat.read.name.length}ch"
        element.classList.add(if (beat.written) "written" else "off")
        if (beat.caught) element.classList.add("caught")
        if (quick) element.classList.add("quick")
        beat.move?.takeIf { it != beat.read }?.let { correct(beat.read, it) }
        note.textContent = Script.remark(beat).orEmpty()
    }

    private fun correct(read: Mark, move: Mark) {
        val unit = 60.0
        val wide = read.name.length * CHARACTER
        val pad = 70.0
        val high = 100.0
        val (long, letters) = Pencil.word(move.name, index * 13 + 7)
        val size = 58.0
        val left = (wide - long * size) / 2 + 8
        val drawing = word.svg("svg", "class" to "red", "viewBox" to "${-pad} -78 ${wide + 2 * pad} ${high + 78}", "aria-hidden" to "true")
        drawing.setAttribute("style", "left:${-pad / 100}em;width:${(wide + 2 * pad) / 100}em")

        fun path(points: List<Pair<Double, Double>>, thick: Double, order: Int) {
            val d = Pencil.smooth(points, 6).withIndex().joinToString("") { (i, p) -> "${if (i == 0) "M" else "L"}${p.first.fixed()} ${p.second.fixed()}" }
            drawing.svg("path", "d" to d, "stroke-width" to thick, "pathLength" to 1, "style" to "--o:$order")
        }
        path(Pencil.through(wide / unit, index * 7 + 3).points.map { (x, y) -> x * unit to 10 + y * unit }, 7.5, 0)
        letters.forEachIndexed { i, stroke -> path(stroke.points.map { (x, y) -> left + x * size to -70 + y * size * .98 }, 5.6, i + 1) }
        word.add("span", "spoken", " (crossed out) ${move.name}")
    }

    private fun Double.fixed() = asDynamic().toFixed(1).unsafeCast<String>()

    private companion object {
        /** Width of a typed letter when the type is 100 units high. */
        const val CHARACTER = 60.0
    }
}
