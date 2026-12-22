package offscript.booth

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import offscript.core.Ledger
import offscript.core.Message
import offscript.core.Order
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Serves both screens and joins them.
 *
 * Only this computer can change the board. With [lan] on, another computer on the same network can open the queue's
 * screen, and sees names and scores but no contacts.
 */
class Server(private val journal: Journal, port: Int, private val lan: Boolean = false) : AutoCloseable {
    private val everywhere = if (lan) InetSocketAddress(port) else InetSocketAddress(InetAddress.getLoopbackAddress(), port)
    private val http = HttpServer.create(everywhere, 0)
    private val workers = Executors.newCachedThreadPool { Thread(it).apply { isDaemon = true } }
    private val pulse = Executors.newSingleThreadScheduledExecutor { Thread(it).apply { isDaemon = true } }
    private val listeners = CopyOnWriteArrayList<HttpExchange>()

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
        val shown = if (exchange.fromHere()) all else all.copy(board = all.board.withoutContacts())
        reply(exchange, 200, Ledger.encode(shown), "application/json")
    }

    private fun order(exchange: HttpExchange) {
        if (!exchange.fromHere()) return reply(exchange, 403, "Only on the booth's own computer")
        val order = body(exchange)?.let { Ledger.decodeOrder(it) } ?: return reply(exchange, 400, "Not an order")
        // Changed and announced in one go, so that the screens never see an older board after a newer one.
        val after = synchronized(journal) {
            val before = journal.ledger
            val next = try {
                journal.give(order)
            } catch (problem: IOException) {
                System.err.println("Could not save: ${problem.message}")
                null
            }
            if (next != null && next != before) {
                send("event: ledger\ndata: ${Ledger.encode(next.copy(board = next.board.withoutContacts()))}\n\n")
            }
            next
        } ?: return reply(exchange, 507, "Could not save")
        if (order is Order.Sign && order.credit !in after.board.credits) return reply(exchange, 422, "This run does not check out")
        reply(exchange, 200, "ok")
    }

    private fun say(exchange: HttpExchange) {
        val text = body(exchange) ?: return reply(exchange, 400, "Too long")
        if (Message.decode(text) == null || '\n' in text) return reply(exchange, 400, "Not a message")
        val from = exchange.requestURI.query.orEmpty().substringAfter("from=", "x").filter { it.isLetterOrDigit() }.take(12)
        send("event: say\ndata: $from $text\n\n")
        reply(exchange, 200, "ok")
    }

    private fun listen(exchange: HttpExchange) {
        exchange.responseHeaders.add("Content-Type", "text/event-stream")
        exchange.responseHeaders.add("Cache-Control", "no-store")
        exchange.sendResponseHeaders(200, 0)
        exchange.responseBody.write("retry: 700\n\n".toByteArray())
        exchange.responseBody.flush()
        listeners += exchange
    }

    /** One message at a time, so that every screen gets the lines in the same order. */
    @Synchronized
    private fun send(event: String) {
        val bytes = event.toByteArray()
        for (listener in listeners) {
            try {
                listener.responseBody.write(bytes)
                listener.responseBody.flush()
            } catch (_: IOException) {
                listeners -= listener
                listener.close()
            }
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
