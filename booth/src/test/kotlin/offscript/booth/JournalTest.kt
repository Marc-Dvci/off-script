package offscript.booth

import offscript.core.Order
import offscript.core.Settings
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JournalTest {
    private val folder: Path = Files.createTempDirectory("off-script")

    @AfterTest
    fun clean() {
        folder.toFile().deleteRecursively()
    }

    @Test
    fun the_board_is_there_after_the_program_was_killed() {
        val journal = Journal(folder)
        journal.give(Order.Sign(Runs.credit("AAA", 1)))
        journal.give(Order.Sign(Runs.credit("BBB", 2)))
        journal.give(Order.Change(Settings(event = "Finals")))
        // Nothing is closed or saved here: the next start finds only what was already on the disk.
        val again = Journal(folder)
        assertEquals(journal.ledger, again.ledger)
        assertEquals("Finals", again.ledger.settings.event)
    }

    @Test
    fun a_line_cut_short_by_a_power_failure_is_skipped() {
        Journal(folder).give(Order.Sign(Runs.credit("AAA", 1)))
        folder.resolve("orders.jsonl").appendText("""{"type":"offscript.core.Order.Sign","credit":{"id":"x""")
        assertEquals(listOf("AAA"), Journal(folder).ledger.board.credits.map { it.name })
    }

    @Test
    fun starting_again_folds_the_orders_into_the_full_copy() {
        val journal = Journal(folder)
        journal.give(Order.Sign(Runs.credit("AAA", 1)))
        journal.rewrite()
        assertEquals(listOf("ledger.json"), folder.listDirectoryEntries().map { it.name })
        assertEquals(journal.ledger, Journal(folder).ledger)
    }

    @Test
    fun a_forgotten_contact_is_gone_from_the_disk() {
        val journal = Journal(folder)
        journal.give(Order.Sign(Runs.credit("AAA", 1, contact = "fan@example.com")))
        assertTrue(folder.resolve("orders.jsonl").readText().contains("fan@example.com"))
        journal.give(Order.ForgetContacts)
        assertFalse(folder.listDirectoryEntries().any { "fan@example.com" in it.readText() })
        assertEquals(1, Journal(folder).ledger.board.credits.size)
    }

    @Test
    fun a_removed_player_is_gone_from_the_disk() {
        val journal = Journal(folder)
        journal.give(Order.Sign(Runs.credit("AAA", 1)))
        journal.give(Order.Remove("AAA-1"))
        assertFalse(folder.listDirectoryEntries().any { "AAA" in it.readText() })
    }

    @Test
    fun a_full_copy_that_cannot_be_read_is_kept_aside() {
        folder.resolve("ledger.json").writeText("not a ledger")
        val journal = Journal(folder)
        assertEquals(0, journal.ledger.board.credits.size)
        assertTrue(folder.listDirectoryEntries().any { it.name.startsWith("ledger-unreadable") && it.readText() == "not a ledger" })
    }
}
