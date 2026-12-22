package offscript.booth

import offscript.core.Act
import offscript.core.Board
import offscript.core.Ledger
import offscript.core.Message
import offscript.core.Order
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpRequest.BodyPublishers
import java.net.http.HttpResponse
import java.net.http.HttpResponse.BodyHandlers
import java.nio.file.Files
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

class ServerTest {
    private val folder = Files.createTempDirectory("off-script")
    private val journal = Journal(folder)
    private val server = Server(journal, port = 0).start()
    private val here = "http://localhost:${server.port}"
    private val client = HttpClient.newHttpClient()

    @AfterTest
    fun stop() {
        server.close()
        journal.close()
        folder.toFile().deleteRecursively()
    }

    private fun get(path: String): HttpResponse<String> = client.send(HttpRequest.newBuilder(URI(here + path)).build(), BodyHandlers.ofString())

    private fun post(path: String, body: String, origin: String? = null): Int {
        val request = HttpRequest.newBuilder(URI(here + path)).POST(BodyPublishers.ofString(body))
        if (origin != null) request.header("Origin", origin)
        return client.send(request.build(), BodyHandlers.ofString()).statusCode()
    }

    /** Listens as the queue's screen does, and hands over every line of data. */
    private fun listen(): LinkedBlockingQueue<String> {
        val heard = LinkedBlockingQueue<String>()
        val line = URI("$here/booth/listen").toURL().openConnection() as HttpURLConnection
        val reader = line.inputStream.bufferedReader()
        reader.readLine()
        thread(isDaemon = true) {
            runCatching { reader.forEachLine { if (it.startsWith("data: ")) heard += it.removePrefix("data: ") } }
        }
        return heard
    }

    /** Asks for a path word for word, which the usual client would tidy up first, and returns the first line of the answer. */
    private fun Socket.ask(path: String, host: String): String {
        getOutputStream().write("GET $path HTTP/1.1\r\nHost: $host:${server.port}\r\nConnection: close\r\n\r\n".toByteArray())
        return getInputStream().bufferedReader().readLine()
    }

    private fun LinkedBlockingQueue<String>.next() = assertNotNull(poll(5, TimeUnit.SECONDS), "nothing was heard")

    @Test
    fun the_game_is_served_with_the_mark_of_the_booth() {
        val page = get("/")
        assertEquals(200, page.statusCode())
        assertContains(page.body(), "<html data-booth")
        assertContains(get("/shaders/haze.frag").body(), "uSpotColour")
        assertEquals("text/css; charset=utf-8", get("/style.css").headers().firstValue("content-type").get())
    }

    @Test
    fun files_outside_the_game_cannot_be_read() {
        assertEquals(404, get("/nothing.js").statusCode())
        Socket("localhost", server.port).use {
            assertContains(it.ask("/../offscript/booth/MainKt.class", "localhost"), "404")
        }
    }

    @Test
    fun a_fair_run_goes_on_the_board_and_every_screen_hears_of_it() {
        val heard = listen()
        assertEquals(200, post("/booth/orders", Ledger.encode(Order.Sign(Runs.credit("AAA", 1)))))
        assertEquals(listOf("AAA"), Ledger.decode(get("/booth/ledger").body())!!.board.credits.map { it.name })
        assertEquals("changed", heard.next())
    }

    @Test
    fun a_made_up_score_is_refused() {
        val run = Runs.credit("AAA", 1)
        assertEquals(422, post("/booth/orders", Ledger.encode(Order.Sign(run.copy(score = 99_999)))))
        assertEquals(400, post("/booth/orders", "{\"nothing\":1}"))
        assertEquals(0, journal.ledger.board.credits.size)
    }

    @Test
    fun contacts_never_go_out_to_the_screens() {
        val heard = listen()
        val run = Runs.credit("AAA", 1, contact = "fan@example.com")
        post("/booth/orders", Ledger.encode(Order.Sign(run)))
        assertEquals("changed", heard.next())
        // Even when the stage itself forgets to leave them out.
        post("/booth/say?from=a", Message.encode(Message.House(Board(listOf(run)), run.day)))
        val said = heard.next()
        assertContains(said, "AAA")
        assertFalse("example.com" in said)
        assertFalse("example.com" in get("/booth/ledger").body())
        assertContains(get("/booth/ledger?for=staff").body(), "fan@example.com")
    }

    @Test
    fun nothing_travels_that_the_game_does_not_know_about() {
        val heard = listen()
        val sealed = Message.encode(Message.Sealed(3, Act.ONE))
        assertEquals(200, post("/booth/say?from=a", sealed.dropLast(1) + ",\"mark\":\"LEFT\"}"))
        assertEquals("a $sealed", heard.next())
    }

    /** A screen whose computer has gone to sleep keeps its line open and reads nothing. */
    @Test
    fun a_frozen_screen_does_not_hold_up_the_others() {
        Socket("localhost", server.port).use { frozen ->
            frozen.receiveBufferSize = 1024
            frozen.getOutputStream().write("GET /booth/listen HTTP/1.1\r\nHost: localhost:${server.port}\r\n\r\n".toByteArray())
            frozen.getInputStream().read()
            val heard = listen()
            val runs = (1..60).map { Runs.credit("AAA", 1).copy(id = "run $it", habit = "x".repeat(900)) }
            val big = Message.encode(Message.House(Board(runs), "2027-03-09"))
            repeat(80) { assertEquals(200, post("/booth/say?from=a", big)) }
            repeat(80) { heard.next() }
        }
    }

    @Test
    fun every_screen_gets_the_news_of_every_change() {
        val heard = listen()
        val runs = (1..12).map { Runs.credit("P${('A'.code + it).toChar()}X", it) }
        runs.map { run -> thread { assertEquals(200, post("/booth/orders", Ledger.encode(Order.Sign(run)))) } }.forEach { it.join() }
        repeat(12) { assertEquals("changed", heard.next()) }
        assertEquals(12, Ledger.decode(get("/booth/ledger").body())!!.board.credits.size)
    }

    @Test
    fun the_same_run_sent_twice_counts_once() {
        val run = Ledger.encode(Order.Sign(Runs.credit("AAA", 1)))
        repeat(2) { assertEquals(200, post("/booth/orders", run)) }
        assertEquals(1, journal.ledger.board.credits.size)
    }

    /** The answer to the first copy was lost, and staff removed the run before the second one arrived. */
    @Test
    fun a_late_second_copy_of_an_order_does_not_bring_a_removed_player_back() {
        val run = Ledger.encode(Order.Sign(Runs.credit("AAA", 1)))
        assertEquals(200, post("/booth/orders?id=one", run))
        assertEquals(200, post("/booth/orders?id=two", Ledger.encode(Order.Remove("run-1"))))
        assertEquals(200, post("/booth/orders?id=one", run))
        assertEquals(0, journal.ledger.board.credits.size)
    }

    @Test
    fun a_refused_run_is_refused_again() {
        val run = Ledger.encode(Order.Sign(Runs.credit("AAA", 1).copy(score = 99_999)))
        repeat(2) { assertEquals(422, post("/booth/orders?id=one", run)) }
    }

    @Test
    fun messages_arrive_in_the_order_they_were_sent() {
        val heard = listen()
        val sent = (0..<40).map { Message.Sealed(it, Act.ONE) }
        sent.forEach { assertEquals(200, post("/booth/say?from=abc", Message.encode(it))) }
        val got = sent.map { heard.next() }
        assertEquals(sent.map { "abc ${Message.encode(it)}" }, got)
    }

    @Test
    fun only_messages_of_the_show_are_passed_on() {
        assertEquals(400, post("/booth/say?from=a", "hello"))
        assertEquals(400, post("/booth/say?from=a", "x".repeat(300_000)))
    }

    @Test
    fun other_web_sites_cannot_reach_the_booth() {
        val order = Ledger.encode(Order.Clear("2027-03-09"))
        assertEquals(403, post("/booth/orders", order, origin = "http://elsewhere.example"))
        assertEquals(200, post("/booth/orders", order, origin = here))
        Socket("localhost", server.port).use {
            assertContains(it.ask("/booth/ledger", "elsewhere.example"), "403")
        }
    }

    @Test
    fun a_screen_that_went_away_does_not_hold_up_the_others() {
        Socket("localhost", server.port).use {
            it.getOutputStream().write("GET /booth/listen HTTP/1.1\r\nHost: localhost:${server.port}\r\n\r\n".toByteArray())
            it.getInputStream().read()
        }
        val heard = listen()
        repeat(3) { assertEquals(200, post("/booth/say?from=a", Message.encode(Message.Hello))) }
        repeat(3) { assertContains(heard.next(), "Hello") }
    }
}
