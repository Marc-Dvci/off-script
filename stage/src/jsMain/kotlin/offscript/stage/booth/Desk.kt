package offscript.stage.booth

import kotlinx.browser.document
import offscript.core.Credit
import offscript.core.DayReport
import offscript.core.Order
import offscript.core.Settings
import offscript.core.report
import offscript.core.sentences
import offscript.stage.page.add
import offscript.stage.page.empty
import offscript.stage.page.grouped
import org.w3c.dom.Element
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.HTMLTextAreaElement
import org.w3c.dom.url.URL
import org.w3c.files.Blob
import org.w3c.files.BlobPropertyBag
import kotlin.js.Date

/** What the staff see: the day's board, the run to beat, the export and a few settings. */
class Desk(parent: Element, private val keeper: Keeper, private val today: () -> String) {
    private val board: HTMLElement
    private val root = parent.add("main", "desk")
    private var sure = false

    init {
        document.title = "Off Script: staff desk"
        root.add("h1", text = "Staff desk")
        board = root.add("div")
        root.add("h2", text = "Take the list away")
        root.add("div", "actions") {
            add("button", text = "Download as a spreadsheet (CSV)") { onclick = { download() } }
            add("button", text = "Forget all contacts") {
                onclick = {
                    keeper.give(Order.ForgetContacts)
                    textContent = "Contacts forgotten"
                    Unit
                }
            }
            add("button", "danger", "Clear today's board") {
                onclick = {
                    if (sure) keeper.give(Order.Clear(today()))
                    sure = !sure
                    textContent = if (sure) "Press again to clear today's board" else "Clear today's board"
                    Unit
                }
            }
        }
        settings()
        refresh()
        keeper.onChange { refresh() }
    }

    private fun refresh() {
        board.empty()
        val ledger = keeper.ledger.board
        // Asked once, so that midnight cannot fall between the two.
        val day = today()
        val credits = ledger.on(day)
        board.add("h2", text = "Today")
        if (credits.isEmpty()) {
            board.add("p", text = "Nobody has signed yet.")
            return
        }
        inNumbers(ledger.report(day) { Date(it.toDouble()).getHours() })
        board.add("table") {
            add("thead").add("tr") { for (name in listOf("", "Name", "Score", "Moves", "Written", "Habit", "")) add("th", text = name) }
            val body = add("tbody")
            credits.forEachIndexed { i, credit -> row(body, i + 1, credit, ledger.toBeat == credit.id) }
        }
    }

    /** The day in a few sentences, and how many players each hour brought. */
    private fun inNumbers(day: DayReport) = board.add("div", "day") {
        add("ul") { for (sentence in day.sentences()) add("li", text = sentence) }
        val most = day.hours.maxOf { it.players }
        add("ol", "hours") {
            setAttribute("aria-label", "Players in each hour")
            for (hour in day.hours) {
                add("li") {
                    add("span", "count", "${hour.players}")
                    add("span", "bar") { style.height = "${96 * hour.players / most}px" }
                    add("span", "clock", "${hour.hour}:00")
                }
            }
        }
    }

    private fun row(body: Element, place: Int, credit: Credit, toBeat: Boolean) = body.add("tr") {
        add("td", text = "$place")
        add("td").add("b", text = credit.name)
        add("td", text = credit.score.grouped())
        add("td", text = "${credit.moves}")
        add("td", text = "${credit.written}")
        add("td", text = credit.habit)
        add("td") {
            add("button", text = if (toBeat) "To beat (undo)" else "Make it the run to beat") {
                onclick = { keeper.give(Order.ToBeat(credit.id.takeIf { !toBeat })) }
            }
            add("button", "danger", "Remove") { onclick = { keeper.give(Order.Remove(credit.id)) } }
        }
    }

    private fun settings() {
        val now = keeper.ledger.settings
        root.add("h2", text = "Settings")
        val event = field("Event name, on the queue's screen", now.event)
        val volume = root.add("label") { add("span", text = "Volume") }.add("input") as HTMLInputElement
        volume.type = "range"
        volume.min = "0"
        volume.max = "100"
        volume.value = "${now.volume}"
        val ask = root.add("label") { add("span", text = "Ask players for an email") }.add("input") as HTMLInputElement
        ask.type = "checkbox"
        ask.checked = now.askContact
        val sentence = root.add("label") { add("span", text = "Text beside the tick box") }.add("textarea") as HTMLTextAreaElement
        sentence.rows = 2
        sentence.value = now.contactText
        val save = {
            keeper.give(
                Order.Change(
                    Settings(event.value.trim().take(60), volume.value.toIntOrNull() ?: now.volume, ask.checked, sentence.value.trim().take(400)),
                ),
            )
        }
        for (one in listOf<HTMLElement>(event, volume, ask, sentence)) one.onchange = { save() }
    }

    private fun field(name: String, value: String): HTMLInputElement {
        val input = root.add("label") { add("span", text = name) }.add("input") as HTMLInputElement
        input.type = "text"
        input.value = value
        return input
    }

    private fun download() {
        val link = document.createElement("a") as HTMLAnchorElement
        // The mark at the start tells spreadsheets that the file is UTF-8.
        val address = URL.createObjectURL(Blob(arrayOf("\uFEFF" + keeper.ledger.board.csv()), BlobPropertyBag("text/csv")))
        link.href = address
        link.download = "off-script-${today()}.csv"
        link.click()
        URL.revokeObjectURL(address)
    }
}
