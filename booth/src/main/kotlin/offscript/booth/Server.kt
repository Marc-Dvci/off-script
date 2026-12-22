package offscript.booth

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import offscript.core.Credit
import offscript.core.Ledger
import offscript.core.Message
import offscript.core.Order
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Serves both screens and joins them.
 *
 * Only this computer can change the board. With [lan] on, another computer on the same network can open the queue's
 * screen, and sees names and scores but no contacts.
 */
class Server(private val journal: Journal, port: Int, private val lan: Boolean = false) : AutoCloseable {
    private val everywhere = if (lan) InetSocketAddress(port) else InetSocketAddress(InetAddress.getLoopbackAddress(), port)
    private val http = run {
        // A request that never finishes arriving is dropped.
        System.setProperty("sun.net.httpserver.maxReqTime", "10")
        HttpServer.create(everywhere, 0)
    }
    private val workers = Executors.newFixedThreadPool(WORKERS) { Thread(it).apply { isDaemon = true } }
    private val pulse = Executors.newSingleThreadScheduledExecutor { Thread(it).apply { isDaemon = true } }
    private val listeners = CopyOnWriteArrayList<Listener>()

    /** What the latest orders were answered, by their names. */
    private val answers = object : LinkedHashMap<String, Pair<Int, String>>() {
        override fun removeEldestEntry(eldest: Map.Entry<String, Pair<Int, String>>) = size > REMEMBERED
    }

    val port: Int get() = http.address.port

    init {
        http.executor = workers
        http.createContext("/") { exchange -> guard(exchange) { file(exchange) } }
        http.createContext("/booth/ledger") { exchange -> guard(exchange) { ledger(exchange) } }
        http.createContext("/booth/orders") { exchange -> guard(exchange) { order(exchange) } }
        http.createContext("/booth/say") { exchange -> guard(exchange) { say(exchange) } }
        http.createContext("/booth/listen") { exchange -> guard(exchange) { listen(exchange) } }
        pulse.scheduleAtFixedRate({ send(":\n\n") }, PULSE, PULSE, TimeUnit.SECONDS)
    }

    fun start(): Server = apply { http.start() }

    override fun close() {
        pulse.shutdownNow()
        listeners.forEach { it.leave() }
        http.stop(0)
        workers.shutdownNow()
    }

    /** Turns away other web sites that try to reach the booth through the browser. */
    private fun guard(exchange: HttpExchange, answer: () -> Unit) {
        try {
            val host = exchange.requestHeaders.getFirst("Host").orEmpty()
            val origin = exchange.requestHeaders.getFirst("Origin")
            val name = host.substringBeforeLast(':')
            val known = name == "localhost" || name == "127.0.0.1" || (lan && name.matches(ADDRESS))
            if (!known || (origin != null && origin != "http://$host")) reply(exchange, 403, "Not from here") else answer()
        } catch (_: IOException) {
            exchange.close()
        }
    }

    private fun HttpExchange.fromHere() = remoteAddress.address.isLoopbackAddress

    private fun ledger(exchange: HttpExchange) {
        val all = journal.ledger
        // Contacts go to the staff desk only, and only on this computer.
        val staff = exchange.fromHere() && exchange.requestURI.query == "for=staff"
        val shown = if (staff) all else all.copy(board = all.board.withoutContacts())
        reply(exchange, 200, Ledger.encode(shown), "application/json")
    }

    private fun order(exchange: HttpExchange) {
        if (!exchange.fromHere()) return reply(exchange, 403, "Only on the booth's own computer")
        val order = body(exchange)?.let { Ledger.decodeOrder(it) } ?: return reply(exchange, 400, "Not an order")
        val id = exchange.requestURI.query.orEmpty().substringAfter("id=", "").take(40)
        // Changed and announced in one go, so that the screens never see an older board after a newer one.
        val answer = synchronized(journal) {
            // A second copy of an order whose answer was lost gets the same answer. Doing it again could undo what came after it.
            answers[id]?.let { return@synchronized it }
            val before = journal.ledger
            val saved = try {
                journal.give(order)
                true
            } catch (problem: IOException) {
                System.err.println("Could not save: ${problem.message}")
                false
            }
            // What counts is the journal: it may have taken the order and failed only at clearing up.
            val after = journal.ledger
            // Only that it has changed: each screen fetches what it is allowed to see.
            if (after != before) send("event: ledger\ndata: changed\n\n")
            when {
                !saved && after == before -> 507 to "Could not save"
                order is Order.Sign && !after.settled(order.credit) -> 422 to "This run does not check out"
                else -> 200 to "ok"
            }.also { if (id.isNotEmpty() && it.first != 507) answers[id] = it }
        }
        reply(exchange, answer.first, answer.second)
    }

    /** True when the run is on the board, or was taken off it by staff. */
    private fun Ledger.settled(run: Credit) = run.id in removed || board.withoutContacts().credits.any { it == run.copy(contact = null) }

    private fun say(exchange: HttpExchange) {
        val message = body(exchange)?.let { Message.decode(it) } ?: return reply(exchange, 400, "Not a message")
        // The show is told from this computer. Another one can only say that it has arrived.
        if (!exchange.fromHere() && message != Message.Hello) return reply(exchange, 403, "Only on the booth's own computer")
        // Written out again, so that nothing travels that the game does not know about.
        val clean = if (message is Message.House) message.copy(board = message.board.withoutContacts()) else message
        val from = exchange.requestURI.query.orEmpty().substringAfter("from=", "x").filter { it.isLetterOrDigit() }.take(12)
        send("event: say\ndata: $from ${Message.encode(clean)}\n\n")
        reply(exchange, 200, "ok")
    }

    private fun listen(exchange: HttpExchange) {
        exchange.responseHeaders.add("Content-Type", "text/event-stream")
        exchange.responseHeaders.add("Cache-Control", "no-store")
        exchange.sendResponseHeaders(200, 0)
        listeners += Listener(exchange).apply { hear("retry: 700\n\n") }
    }

    /** One message at a time, so that every screen gets the lines in the same order. */
    @Synchronized
    private fun send(event: String) {
        for (listener in listeners) listener.hear(event)
    }

    /** One open screen, with its own queue and its own thread: a frozen one is let go, and never holds up the others. */
    private inner class Listener(private val exchange: HttpExchange) {
        private val waiting = ArrayBlockingQueue<String>(MOST_WAITING)
        private val writer = thread(isDaemon = true, name = "screen") {
            try {
                while (true) {
                    exchange.responseBody.write(waiting.take().toByteArray())
                    exchange.responseBody.flush()
                }
            } catch (_: IOException) {
                leave()
            } catch (_: InterruptedException) {
                exchange.close()
            }
        }

        fun hear(event: String) {
            if (!waiting.offer(event)) leave()
        }

        fun leave() {
            listeners -= this
            writer.interrupt()
            // Closing can wait for a frozen screen, so nobody waits for the closing.
            thread(isDaemon = true) { runCatching { exchange.close() } }
        }
    }

    private fun file(exchange: HttpExchange) {
        val path = exchange.requestURI.path.removePrefix("/").ifEmpty { "index.html" }
        val found = if (".." in path) null else javaClass.getResourceAsStream("/web/$path")?.use { it.readBytes() }
        if (found == null) return reply(exchange, 404, "Not found")
        val type = TYPES[path.substringAfterLast('.')] ?: "text/plain; charset=utf-8"
        // The page asks for the booth's own ledger only when it finds this mark.
        val bytes = if (path == "index.html") String(found).replaceFirst("<html", "<html data-booth").toByteArray() else found
        reply(exchange, 200, bytes, type)
    }

    private fun body(exchange: HttpExchange): String? {
        val bytes = exchange.requestBody.readNBytes(MOST_BYTES + 1)
        return if (bytes.size > MOST_BYTES) null else String(bytes)
    }

    private fun reply(exchange: HttpExchange, status: Int, text: String, type: String = "text/plain; charset=utf-8") =
        reply(exchange, status, text.toByteArray(), type)

    private fun reply(exchange: HttpExchange, status: Int, bytes: ByteArray, type: String) {
        exchange.responseHeaders.add("Content-Type", type)
        exchange.responseHeaders.add("Cache-Control", "no-store")
        exchange.responseHeaders.add("X-Content-Type-Options", "nosniff")
        exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private companion object {
        const val PULSE = 10L
        const val MOST_BYTES = 256 * 1024
        const val WORKERS = 32
        const val MOST_WAITING = 400
        const val REMEMBERED = 1000
        val ADDRESS = Regex("""\d{1,3}(\.\d{1,3}){3}""")
        val TYPES = mapOf(
            "html" to "text/html; charset=utf-8",
            "js" to "text/javascript; charset=utf-8",
            "css" to "text/css; charset=utf-8",
            "json" to "application/json",
            "svg" to "image/svg+xml",
            "png" to "image/png",
            "ttf" to "font/ttf",
        )
    }
}
