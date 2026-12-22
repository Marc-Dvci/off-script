package offscript.stage.page

import kotlinx.browser.document
import kotlinx.browser.window
import offscript.core.Act
import offscript.core.Beat
import offscript.core.Board
import offscript.core.Message
import offscript.core.Script
import offscript.core.Summary
import org.w3c.dom.Element
import org.w3c.dom.HTMLElement

/** The screen that faces the queue: the script, writing itself. */
class Page(parent: Element) {
    private val root = parent.add("section", "page") { setAttribute("aria-label", "The script") }
    private val act: HTMLElement
    private val points: HTMLElement
    private val roll: HTMLElement
    private val written: HTMLElement
    private val off: HTMLElement
    private val cast: HTMLElement
    private val lines = mutableMapOf<Int, Line>()
    private val beats = mutableListOf<Beat>()
    private var shown: Message.House? = null

    init {
        val folio = root.add("header", "folio")
        folio.add("span", "name", "OFF SCRIPT")
        points = folio.add("span", "points")
        act = folio.add("span", "act")
        roll = root.add("div", "sheet").add("div", "roll")
        cast = root.add("div", "cast")
        root.add("p", "call") {
            add("b", text = "Next player, step up.")
            add("span", text = "A machine writes the script. Don't follow it.")
        }
        val tally = root.add("footer", "tally")
        val left = tally.add("div")
        written = left.add("b", text = "0")
        left.add("span", text = "as written")
        val right = tally.add("div", "redder")
        off = right.add("b", text = "0")
        right.add("span", text = "off script")
        window.addEventListener("resize", { fillBoard() })
        // The typeface can arrive after the first board, and takes a different amount of room.
        document.asDynamic().fonts.ready.then { fillBoard() }
    }

    fun hear(message: Message) {
        when (message) {
            is Message.House -> house(message)
            is Message.Rise -> rise(message.act)
            is Message.Sealed -> {
                if (message.index !in lines) lines[message.index] = Line(roll, message.index, message.act)
                advance()
            }
            is Message.Settled -> settle(message.beat)
            is Message.Interval -> interval(message.summary)
            is Message.Curtain -> curtain(message.summary)
            is Message.SoFar -> {
                clear()
                state("run")
                message.beats.forEach { settle(it, quick = true) }
                act.textContent = named(message.act)
            }
            Message.WalkedOut -> {
                say(Script.WALKED_OUT)
                advance()
            }
            Message.Hello -> Unit
        }
    }

    private fun state(name: String) = root.setAttribute("data-state", name)

    private fun named(act: Act) = if (act == Act.ONE) "ACT ONE" else "ACT TWO"

    private fun clear() {
        roll.empty()
        lines.clear()
        beats.clear()
        count()
    }

    private fun rise(next: Act) {
        state("run")
        if (next == Act.ONE) clear()
        act.textContent = named(next)
        heading(named(next))
        if (next == Act.ONE) Script.opening.forEach { say(it) } else say(Script.ACT_TWO)
        advance()
    }

    private fun heading(text: String) = roll.add("p", "heading", text)

    private fun say(text: String) = roll.add("p", "direction", "($text)")

    private fun settle(beat: Beat, quick: Boolean = false) {
        val line = lines.getOrPut(beat.index) { Line(roll, beat.index, beat.act) }
        line.settle(beat, quick)
        beats += beat
        count()
        advance()
    }

    private fun count() {
        written.textContent = beats.count { it.written }.toString()
        off.textContent = beats.count { it.offScript }.toString()
        val best = shown?.let { it.board.leader(it.day) }
        points.textContent = beats.sumOf { it.points }.grouped() + " points" + best?.let { ", ${it.score.grouped()} to beat" }.orEmpty()
    }

    private fun interval(summary: Summary) {
        Script.interval.forEach { say(it) }
        roll.add("p", "aside", "It knew ${summary.written} of ${summary.moves}.")
        advance()
    }

    private fun curtain(summary: Summary) {
        say(Script.CURTAIN)
        roll.add("p", "aside", Script.verdict(summary))
        roll.add("p", "aside", Script.describe(summary.habit))
        roll.add("p", "total", summary.score.grouped())
        advance()
    }

    /** Keeps the newest line in the lower half of the page, where the eye waits for it. */
    private fun advance() {
        window.requestAnimationFrame {
            val sheet = roll.parentElement as HTMLElement
            val room = sheet.clientHeight * .80
            roll.style.transform = "translateY(${minOf(0.0, room - roll.offsetHeight)}px)"
            while (roll.childElementCount > KEPT) {
                (roll.firstElementChild as HTMLElement).remove()
                roll.style.transition = "none"
                roll.style.transform = "translateY(${minOf(0.0, room - roll.offsetHeight)}px)"
                roll.offsetHeight
                roll.style.transition = ""
            }
        }
    }

    private fun house(message: Message.House) {
        state("house")
        points.textContent = ""
        act.textContent = message.event
        shown = message
        fillBoard()
    }

    /** As many names as this screen has room for. The newest one is always among them. */
    private fun fillBoard() {
        val house = shown ?: return
        for (rows in 10 downTo 3) {
            castList(cast, house.board, house.day, house.newest, rows)
            if (cast.scrollHeight <= cast.clientHeight) return
        }
    }

    companion object {
        private const val KEPT = 26

        /** The board, set like the cast list of a play. */
        internal fun castList(into: HTMLElement, board: Board, day: String, newest: String?, rows: Int) {
            into.empty()
            val today = board.on(day)
            into.add("h2", text = "Cast, in order of being hard to read")
            if (today.isEmpty()) {
                into.add("p", "nobody", "Nobody yet. The first name is yours.")
                return
            }
            val list = into.add("ol")
            val place = today.indexOfFirst { it.id == newest }
            val shown = today.take(if (place >= rows) rows - 1 else rows) + if (place >= rows) listOf(today[place]) else emptyList()
            for (credit in shown) {
                val at = today.indexOf(credit) + 1
                list.add("li", if (credit.id == newest) "new" else "") {
                    setAttribute("value", "$at")
                    add("span", "place", "$at")
                    add("span", "who", credit.name)
                    add("span", "dots")
                    add("span", "points", credit.score.grouped())
                    if (credit.id == board.toBeat) add("span", "beat", "to beat")
                    add("span", "habit", credit.habit)
                }
            }
        }
    }
}
