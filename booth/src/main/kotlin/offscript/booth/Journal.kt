package offscript.booth

import offscript.core.Ledger
import offscript.core.Order
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readLines
import kotlin.io.path.readText

/**
 * Keeps the ledger on disk so that pulling the plug loses nothing.
 *
 * Every order is added to the end of a file and forced to the disk before it is confirmed. At the next start the orders
 * are played again on top of the last full copy. A line cut short by a power failure is skipped.
 */
class Journal(folder: Path) {
    private val whole = folder.createDirectories().resolve("ledger.json")
    private val orders = folder.resolve("orders.jsonl")

    var ledger: Ledger = load()
        private set

    private fun load(): Ledger {
        val base = if (whole.exists()) Ledger.decode(whole.readText()) ?: setAside() else Ledger()
        val since = if (orders.exists()) orders.readLines() else emptyList()
        return since.mapNotNull { Ledger.decodeOrder(it) }.fold(base) { ledger, order -> ledger.after(order) }
    }

    /** A full copy that cannot be read is kept for a look later, never overwritten. */
    private fun setAside(): Ledger {
        Files.move(whole, whole.resolveSibling("ledger-unreadable-${System.currentTimeMillis()}.json"))
        return Ledger()
    }

    @Synchronized
    fun give(order: Order): Ledger {
        ledger = ledger.after(order)
        when (order) {
            // What is removed must be gone from the disk too, so these rewrite the full copy.
            is Order.Remove, is Order.Clear, Order.ForgetContacts -> rewrite()
            else -> append(Ledger.encode(order))
        }
        return ledger
    }

    private fun append(line: String) {
        FileOutputStream(orders.toFile(), true).use {
            it.write((line + "\n").toByteArray())
            it.fd.sync()
        }
    }

    /** Writes the full copy beside the old one and swaps them in one step, then starts a new list of orders. */
    @Synchronized
    fun rewrite() {
        val fresh = whole.resolveSibling("ledger.json.new")
        FileOutputStream(fresh.toFile()).use {
            it.write(Ledger.encode(ledger).toByteArray())
            it.fd.sync()
        }
        Files.move(fresh, whole, ATOMIC_MOVE, REPLACE_EXISTING)
        Files.deleteIfExists(orders)
    }
}
