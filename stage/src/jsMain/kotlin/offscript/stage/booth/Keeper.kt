package offscript.stage.booth

import kotlinx.browser.document
import kotlinx.browser.localStorage
import kotlinx.browser.window
import offscript.core.Ledger
import offscript.core.Message
import offscript.core.Order
import org.w3c.dom.StorageEvent
import kotlin.js.Date
import kotlin.js.Promise
import kotlin.random.Random

/** Where the board and the settings are kept. */
interface Keeper {
    val ledger: Ledger

    fun give(order: Order)

    /** Called whenever another window or screen has changed the ledger. */
    fun onChange(run: () -> Unit)
}

/** How the stage and the page talk to each other. */
interface Wire {
    fun send(message: Message)

    fun listen(hear: (Message) -> Unit)

    /** Runs when messages can arrive, and again after every break in the line. */
    fun onJoin(run: () -> Unit)
}

/** Everything in this browser: the board in its storage, the screens joined by a broadcast channel. No network needed. */
class BrowserKeeper : Keeper {
    override var ledger: Ledger = read(Ledger())
        private set
    private val listeners = mutableListOf<() -> Unit>()

    init {
        window.addEventListener("storage", {
            if ((it as StorageEvent).key == KEY) {
                ledger = read(ledger)
                listeners.forEach { run -> run() }
            }
        })
    }

    private fun read(otherwise: Ledger): Ledger = runCatching { localStorage.getItem(KEY) }.getOrNull()?.let { Ledger.decode(it) } ?: otherwise

    override fun give(order: Order) {
        // Another window may have written since this one last looked.
        ledger = read(ledger).after(order)
        // Storage can be full or forbidden. The day's board then lives as long as the window.
        runCatching { localStorage.setItem(KEY, Ledger.encode(ledger)) }
        listeners.forEach { it() }
    }

    override fun onChange(run: () -> Unit) {
        listeners += run
    }

    private companion object {
        const val KEY = "off-script.ledger"
    }
}

class BrowserWire : Wire {
    private val channel: dynamic = if (js("typeof BroadcastChannel !== 'undefined'").unsafeCast<Boolean>()) js("new BroadcastChannel('off-script')") else null

    override fun send(message: Message) {
        if (channel != null) channel.postMessage(Message.encode(message))
    }

    override fun listen(hear: (Message) -> Unit) {
        if (channel == null) return
        channel.addEventListener("message") { event: dynamic -> Message.decode(event.data as String)?.let(hear) }
    }

    override fun onJoin(run: () -> Unit) = run()
}

/** The booth server keeps the ledger in a file and passes messages on, so the two screens can be two computers. */
class BoothKeeper(override var ledger: Ledger, private val address: String, events: dynamic, sends: Boolean) : Keeper {
    private val listeners = mutableListOf<() -> Unit>()
    private var line: Promise<Any?> = Promise.resolve(null)
    private var underway = 0
    private var asked = 0

    init {
        events.addEventListener("ledger") { _: dynamic -> refresh() }
        // After a break in the line the ledger may have changed unheard.
        events.addEventListener("open") { _: dynamic -> refresh() }
        // Orders the server never confirmed, from before this page was opened.
        if (sends) {
            Outbox.waiting().forEach { letter ->
                Ledger.decodeOrder(letter.substringAfter(' '))?.let { ledger = ledger.after(it) }
                post(letter)
            }
        }
    }

    /** Fetches the ledger, unless an order of this screen is still on its way: its own answer will bring a newer one. */
    private fun refresh() {
        if (underway > 0) return
        val question = ++asked
        window.fetch(address).then { if (it.ok) it.text() else null }.then { body ->
            val fresh = body?.let { Ledger.decode(it.unsafeCast<String>()) }
            if (fresh != null && underway == 0 && question == asked && fresh != ledger) {
                ledger = fresh
                listeners.forEach { run -> run() }
            }
        }.catch {
            window.setTimeout({ refresh() }, 2_000)
            Unit
        }
    }

    override fun give(order: Order) {
        ledger = ledger.after(order)
        listeners.forEach { it() }
        post(Outbox.put(Ledger.encode(order)))
    }

    private fun post(letter: String) {
        underway++
        line = line.then { deliver(letter) }.then {
            Outbox.sent(letter)
            underway--
            refresh()
            null
        }
    }

    override fun onChange(run: () -> Unit) {
        listeners += run
    }
}

/**
 * Orders on their way to the server, kept in this browser until it has answered, so that closing the page loses none.
 * Each has a place of its own, so that two windows never write over each other's.
 */
private object Outbox {
    private const val PLACE = "off-script.order."

    /** Oldest first: the names begin with the time. */
    fun waiting(): List<String> = runCatching {
        (0 until localStorage.length).mapNotNull { localStorage.key(it) }.filter { it.startsWith(PLACE) }.sorted()
            .mapNotNull { key -> localStorage.getItem(key)?.let { "${key.removePrefix(PLACE)} $it" } }
    }.getOrDefault(emptyList())

    /** Gives the order a name of its own, by which the server knows a second copy. */
    fun put(order: String): String {
        val name = "${Date.now().toLong().toString(36)}${(Random.nextDouble() * 1e9).toInt().toString(36)}"
        runCatching { localStorage.setItem(PLACE + name, order) }
        return "$name $order"
    }

    fun sent(letter: String) {
        runCatching { localStorage.removeItem(PLACE + letter.substringBefore(' ')) }
    }
}

/** Sends an order until the server has answered, so that a run signed while the server restarts still gets on the board. */
private fun deliver(letter: String): Promise<Any?> = post("/booth/orders?id=${letter.substringBefore(' ')}", letter.substringAfter(' ')).then({ answer ->
    val status = answer.asDynamic().status as Int
    if (status >= 400) console.warn("The booth server answered $status to an order")
    if (status >= 500) later(letter) else Promise.resolve(answer)
}, { later(letter) }).unsafeCast<Promise<Any?>>()

private fun later(order: String): Promise<Any?> = Promise<Any?> { done, _ ->
    window.setTimeout({
        done(null)
    }, 1_000)
}.then { deliver(order) }.unsafeCast<Promise<Any?>>()

class BoothWire(private val events: dynamic) : Wire {
    private var line: Promise<Any?> = Promise.resolve(null)
    private val self = Random.nextInt(Int.MAX_VALUE).toString(36)

    override fun send(message: Message) {
        // One at a time, so that lines arrive in the order they were written.
        line = line.then { post("/booth/say?from=$self", Message.encode(message)) }.then({ it }, { null })
    }

    override fun listen(hear: (Message) -> Unit) {
        events.addEventListener("say") { event: dynamic ->
            val text = event.data as String
            if (text.substringBefore(' ') != self) Message.decode(text.substringAfter(' '))?.let(hear)
        }
    }

    override fun onJoin(run: () -> Unit) {
        if (events.readyState == 1) run()
        events.addEventListener("open") { _: dynamic -> run() }
    }
}

private fun post(path: String, body: String): Promise<Any?> {
    val options = js("({method: 'POST'})")
    options.body = body
    // A request that hangs counts as lost, so that it cannot hold up the ones behind it.
    if (js("typeof AbortSignal.timeout === 'function'").unsafeCast<Boolean>()) options.signal = js("AbortSignal.timeout(8000)")
    return window.fetch(path, options.unsafeCast<org.w3c.fetch.RequestInit>())
}

/** Uses the booth server when it is the one serving this page, and the browser alone otherwise. */
fun joinBooth(view: String?, ready: (Keeper, Wire, onServer: Boolean) -> Unit) {
    fun alone() = ready(BrowserKeeper(), BrowserWire(), false)

    // The server that sent this page is only away for a moment. A second board in the browser would never reach it.
    fun again() {
        window.setTimeout({ joinBooth(view, ready) }, 1_000)
    }
    // The booth server marks the page it serves.
    if (document.documentElement?.hasAttribute("data-booth") != true) return alone()
    val address = if (view == "staff") "/booth/ledger?for=staff" else "/booth/ledger"
    window.fetch(address).then { answer -> if (answer.ok) answer.text() else null }.then({ body ->
        val ledger = body?.let { Ledger.decode(it.unsafeCast<String>()) }
        if (ledger == null) {
            again()
        } else {
            val events = js("new EventSource('/booth/listen')")
            ready(BoothKeeper(ledger, address, events, sends = view != "page"), BoothWire(events), true)
        }
    }, { again() })
}
