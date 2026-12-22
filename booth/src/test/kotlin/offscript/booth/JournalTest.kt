package offscript.booth

import offscript.core.Ledger
import offscript.core.Order
import offscript.core.Settings
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpRequest.BodyPublishers
import java.net.http.HttpResponse.BodyHandlers
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.createDirectory
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JournalTest {
    private val folder: Path = Files.createTempDirectory("off-script")
    private val orders = folder.resolve("orders.jsonl")

    @AfterTest
    fun clean() {
        folder.toFile().deleteRecursively()
    }

    /** Closing only gives the folder back. It saves nothing, so what the next one finds was on the disk before. */
    private fun <T> journal(use: (Journal) -> T): T = Journal(folder).use(use)

    private fun names() = journal { journal -> journal.ledger.board.credits.map { it.name } }

    private fun onDisk() = folder.listDirectoryEntries().filter { it.isRegularFile() && it.name != "in-use" }.joinToString("\n") { it.readText() }

    @Test
    fun the_board_is_there_after_the_program_was_killed() {
        val java = Path.of(System.getProperty("java.home"), "bin", "java").toString()
        val program = ProcessBuilder(
            java, "-cp", System.getProperty("java.class.path"), "offscript.booth.MainKt", "--quiet", "--port", "0", "--data", folder.toString(),
        ).redirectErrorStream(true).start()
        try {
            val address = program.inputStream.bufferedReader().lineSequence().first { "queue's screen" in it }.substringAfter("http://").substringBefore("/")
            val sign = HttpRequest.newBuilder(URI("http://$address/booth/orders"))
                .POST(BodyPublishers.ofString(Ledger.encode(Order.Sign(Runs.credit("AAA", 1))))).build()
            assertEquals(200, HttpClient.newHttpClient().send(sign, BodyHandlers.discarding()).statusCode())
        } finally {
            program.destroyForcibly().waitFor()
        }
        assertEquals(listOf("AAA"), names())
    }

    @Test
    fun every_kind_of_order_is_there_at_the_next_start() {
        val before = journal {
            it.give(Order.Sign(Runs.credit("AAA", 1)))
            it.give(Order.Sign(Runs.credit("BBB", 2)))
            it.give(Order.ToBeat("run-1"))
            it.give(Order.Change(Settings(event = "Finals")))
        }
        assertEquals(before, journal { it.ledger })
    }

    @Test
    fun a_line_cut_short_by_a_power_failure_does_not_spoil_the_next_one() {
        journal { it.give(Order.Sign(Runs.credit("AAA", 1))) }
        orders.appendText("""2 {"type":"offscript.core.Order.Sign","credit":{"id":"x""")
        journal { it.give(Order.Sign(Runs.credit("BBB", 2))) }
        assertEquals(listOf("AAA", "BBB"), names())
    }

    /** The power goes after the new full copy is in place, and before the old orders are deleted. */
    @Test
    fun a_deleted_contact_does_not_come_back_from_an_old_order() {
        journal {
            it.give(Order.Sign(Runs.credit("AAA", 1, contact = "fan@example.com")))
            val old = orders.readText()
            it.give(Order.ForgetContacts())
            orders.writeText(old)
        }
        journal { assertFalse("fan@example.com" in Ledger.encode(it.ledger)) }
        assertFalse("fan@example.com" in onDisk())
        assertEquals(listOf("AAA"), names())
    }

    @Test
    fun a_forgotten_contact_is_gone_from_every_file() {
        folder.resolve("ledger.json").writeText("half a ledger with fan@example.com")
        journal {
            it.give(Order.Sign(Runs.credit("AAA", 1, contact = "fan@example.com")))
            assertContains(onDisk(), "fan@example.com")
            it.give(Order.ForgetContacts())
            assertFalse("fan@example.com" in onDisk())
        }
        assertEquals(listOf("AAA"), names())
    }

    @Test
    fun a_removed_player_is_gone_from_the_disk() {
        journal {
            it.give(Order.Sign(Runs.credit("AAA", 1)))
            it.give(Order.Remove("run-1"))
        }
        assertFalse("AAA" in onDisk())
    }

    @Test
    fun a_run_that_cannot_be_saved_is_not_confirmed_and_can_be_sent_again() = journal {
        // A folder in place of the file makes every write fail.
        orders.createDirectory()
        val run = Order.Sign(Runs.credit("AAA", 1))
        assertFailsWith<IOException> { it.give(run) }
        assertEquals(0, it.ledger.board.credits.size)
        orders.deleteExisting()
        it.give(run)
        assertEquals(1, it.ledger.board.credits.size)
    }

    /** The full copy is in place, and clearing up after it fails. */
    @Test
    fun a_run_signed_after_a_failure_halfway_is_still_there_tomorrow() {
        journal {
            it.give(Order.Sign(Runs.credit("AAA", 1)))
            orders.deleteExisting()
            orders.resolve("in the way").createDirectories()
            assertFailsWith<IOException> { it.give(Order.Remove("run-1")) }
            orders.resolve("in the way").deleteExisting()
            orders.deleteExisting()
            it.give(Order.Sign(Runs.credit("BBB", 2)))
        }
        assertEquals(listOf("BBB"), names())
    }

    @Test
    fun a_second_program_cannot_use_the_same_folder() {
        journal { first ->
            assertFailsWith<FolderInUse> { Journal(folder) }
            first.give(Order.Sign(Runs.credit("AAA", 1)))
        }
        assertEquals(listOf("AAA"), names())
    }

    @Test
    fun starting_again_folds_the_orders_into_the_full_copy() {
        val before = journal { it.give(Order.Sign(Runs.credit("AAA", 1))) }
        journal { assertFalse(orders.exists()) }
        assertEquals(before, journal { it.ledger })
    }

    @Test
    fun a_full_copy_that_cannot_be_read_is_kept_aside() {
        folder.resolve("ledger.json").writeText("not a ledger")
        assertEquals(emptyList(), names())
        assertTrue(folder.listDirectoryEntries("ledger-unreadable-*").single().readText() == "not a ledger")
    }
}
