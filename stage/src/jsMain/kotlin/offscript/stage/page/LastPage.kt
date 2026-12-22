package offscript.stage.page

import kotlinx.browser.window
import offscript.core.Board
import offscript.core.Initials
import offscript.core.Mark
import offscript.core.Script
import offscript.core.Settings
import offscript.core.Show
import offscript.core.Summary
import org.w3c.dom.Element
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement

/** What the player signs. */
class Signature(val name: String, val contact: String?)

/** The end of a run on the player's own screen: the script with its corrections, the score, and a place to sign. */
class LastPage(
    private val parent: Element,
    private val settings: () -> Settings,
    private val sign: (Show, Summary, Signature) -> Pair<Board, String>,
    private val day: () -> String,
    private val leave: () -> Unit,
    private val click: () -> Unit,
) {
    private enum class Step { NAME, CONTACT, BOARD }

    private var root: HTMLElement? = null
    private var show: Show? = null
    private var summary: Summary? = null
    private val letters = IntArray(Initials.LENGTH) { 0 }
    private var at = 0
    private var step = Step.NAME
    private var idle = 0.0
    private var age = 0.0
    private var signed = ""

    val open: Boolean get() = root != null

    /** True once a key has been pressed for this page. Until then a held one still belongs to the game. */
    var touched = false
        private set

    fun show(run: Show) {
        close()
        val sum = Summary.of(run.beats)
        show = run
        summary = sum
        letters.fill(0)
        at = 0
        step = Step.NAME
        idle = 0.0
        age = 0.0
        touched = false
        root = parent.add("section", "last page") {
            setAttribute("aria-label", "Your script")
            add("div", "copy") {
                add("div", "columns") {
                    style.setProperty("--rows", "${maxOf(24, (run.beats.size + 4) / 2)}")
                    var act = run.beats.firstOrNull()?.act
                    run.beats.forEach { beat ->
                        if (beat.act != act) add("p", "heading", "ACT TWO")
                        act = beat.act
                        Line(this, beat.index, beat.act).settle(beat, quick = true)
                    }
                }
            }
            add("div", "result") {
                add("p", "total", sum.score.grouped()) { add("span", text = "points") }
                add("p", "rule", Script.POINTS)
                add("p", "verdict", Script.verdict(sum))
                add("p", "habit", Script.describe(sum.habit))
                add("div", "sign")
            }
        }
        askName()
    }

    fun close() {
        root?.remove()
        root = null
    }

    private fun panel(): HTMLElement = root!!.querySelector(".sign") as HTMLElement

    private fun askName() {
        val box = panel()
        box.empty()
        box.add("p", "ask", "Played by")
        box.add("div", "letters") {
            for (i in letters.indices) {
                add("div", "letter") {
                    add("button", "up", "\u2191") {
                        setAttribute("aria-label", "Letter ${i + 1}, previous")
                        onclick = {
                            at = i
                            turn(-1)
                        }
                    }
                    add("span", "sort", Initials.ALPHABET[letters[i]].toString())
                    add("button", "down", "\u2193") {
                        setAttribute("aria-label", "Letter ${i + 1}, next")
                        onclick = {
                            at = i
                            turn(1)
                        }
                    }
                }
            }
        }
        box.add("p", "hint", "\u2190 \u2192 change the letter, \u2193 keep it")
        box.add("button", "done", "Sign the script") { onclick = { confirmName() } }
        refresh()
    }

    private fun refresh() {
        val shown = panel().querySelectorAll(".letter")
        for (i in letters.indices) {
            val slot = shown.item(i) as HTMLElement
            slot.querySelector(".sort")!!.textContent = Initials.ALPHABET[letters[i]].toString()
            slot.classList.toggle("on", i == at)
        }
    }

    private fun turn(by: Int) {
        idle = 0.0
        letters[at] = (letters[at] + by + Initials.ALPHABET.length) % Initials.ALPHABET.length
        click()
        refresh()
    }

    private fun name() = letters.map { Initials.ALPHABET[it] }.joinToString("")

    private fun confirmName() {
        if (age < UNSEEN) return
        idle = 0.0
        if (!Initials.allowed(name())) {
            val hint = panel().querySelector(".hint")!!
            hint.textContent = "Three other letters, please."
            hint.classList.add("no")
            at = 0
            refresh()
            return
        }
        if (settings().askContact) askContact() else finish(null)
    }

    private fun askContact() {
        step = Step.CONTACT
        val box = panel()
        box.empty()
        box.add("p", "ask", "Stay in touch? You can leave this empty.")
        val field = box.add("input", "contact") as HTMLInputElement
        field.type = "email"
        field.placeholder = "you@example.com"
        field.setAttribute("aria-label", "Email, optional")
        val agree = box.add("label", "agree")
        val tick = agree.add("input") as HTMLInputElement
        tick.type = "checkbox"
        agree.add("span", text = settings().contactText)
        val hint = box.add("p", "hint")
        val done = box.add("button", "done", "Finish")
        done.onclick = {
            val given = field.value.trim()
            if (given.isNotEmpty() && !tick.checked) {
                hint.textContent = "Tick the box, or leave the line empty."
                hint.classList.add("no")
            } else {
                finish(given.take(120).ifEmpty { null })
            }
        }
        field.onkeydown = {
            idle = 0.0
            // A held Enter is still the one that confirmed the name.
            if (it.key == "Enter" && !it.repeat) done.click()
        }
        field.focus()
    }

    private fun finish(contact: String?) {
        val run = show ?: return
        val sum = summary ?: return
        step = Step.BOARD
        idle = 0.0
        val (board, id) = sign(run, sum, Signature(name(), contact))
        signed = id
        val place = board.on(day()).indexOfFirst { it.id == id } + 1
        root!!.classList.add("signed")
        val box = panel()
        box.empty()
        box.add("p", "ask", if (place > 0) "${name()}, you are ${ordinal(place)} today." else "Thank you, ${name()}.")
        Page.castList(box.add("div", "cast"), board, day(), id, rows = 6)
        box.add("div", "ways") {
            add("button", "done", "Next player") { onclick = { leave() } }
            add("button", "print", "Print my script") {
                onclick = {
                    idle = -20.0
                    window.print()
                }
            }
        }
    }

    /** The three keys of the game are enough to sign. */
    fun press(mark: Mark) {
        if (age < UNSEEN) return
        touched = true
        if (idle < 0) idle = 0.0
        when (step) {
            Step.NAME -> when (mark) {
                Mark.LEFT -> turn(-1)
                Mark.RIGHT -> turn(1)
                Mark.MIDDLE -> {
                    click()
                    idle = 0.0
                    if (at < letters.size - 1) {
                        at++
                        refresh()
                    } else {
                        confirmName()
                    }
                }
            }
            Step.CONTACT -> Unit
            Step.BOARD -> if (idle > 1.0) leave()
        }
    }

    /** A letter typed on a keyboard goes straight in. Returns false when the key means nothing here. */
    fun type(key: String): Boolean {
        if (age < UNSEEN) return true
        if (step == Step.CONTACT) return true
        if (key == "Enter") {
            if (step == Step.NAME) {
                confirmName()
            } else if (idle > .6) {
                leave()
            }
            return true
        }
        if (step != Step.NAME) return false
        if (key == "Backspace") {
            at = maxOf(0, at - 1)
            refresh()
            return true
        }
        val letter = if (key.length == 1) Initials.ALPHABET.indexOf(key.uppercase()) else -1
        if (letter < 0) return false
        idle = 0.0
        letters[at] = letter
        click()
        if (at < letters.size - 1) at++
        refresh()
        return true
    }

    /** Leaves by itself when the player has gone. */
    fun update(seconds: Double) {
        if (!open) return
        idle += seconds
        age += seconds
        val limit = when (step) {
            Step.NAME -> 25.0
            Step.CONTACT -> 40.0
            Step.BOARD -> 9.0
        }
        if (idle > limit) leave()
    }

    private companion object {
        /** Seconds in which a key was still meant for the game. */
        const val UNSEEN = .5
    }
}
