package offscript.booth

import offscript.core.Ledger
import offscript.core.Order
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText

/** Another copy of the program is using the folder. */
class FolderInUse(folder: Path) : IOException("Off Script is already running with $folder")

/**
 * Keeps the ledger on disk so that pulling the plug loses nothing.
 *
 * Every order gets a number, is added to the end of a file and forced to the disk, and only then counts. The full copy
 * says up to which number it goes. At the next start, the orders after that number are played again on top of it, so an
 * order can never be lost, or come back after it was removed, whatever the moment the power went.
 */
class Journal(private val folder: Path) : AutoCloseable {
    private val whole = folder.createDirectories().resolve("ledger.json")
    private val orders = folder.resolve("orders.jsonl")

    /** Held for as long as the program runs: two programs in one folder would erase each other's runs. */
    private val lock: FileChannel = FileChannel.open(folder.resolve("in-use"), CREATE, WRITE)
    private var number = 0L

    /** True when half a line may be left at the end of the orders. */
    private var spoiled = false

    @Volatile
    var ledger: Ledger
        private set

    init {
        val free = try {
            lock.tryLock() != null
        } catch (_: OverlappingFileLockException) {
            false
        }
        if (!free) {
            lock.close()
            throw FolderInUse(folder)
        }
        ledger = load()
        rewrite()
    }

    private fun load(): Ledger {
        var now = Ledger()
        if (whole.exists()) {
            val (upTo, text) = whole.readText().numbered() ?: (0L to "")
            val read = Ledger.decode(text)
            if (read == null) setAside() else now = read.also { number = upTo }
        }
        if (!orders.exists()) return now
        // A line cut short by a power failure was never confirmed, and is skipped.
        for ((n, text) in orders.readText().lineSequence().mapNotNull { it.numbered() }) {
            if (n <= number) continue
            now = now.after(Ledger.decodeOrder(text) ?: continue)
            number = n
        }
        return now
    }

    private fun String.numbered(): Pair<Long, String>? = substringBefore(' ').toLongOrNull()?.let { it to substringAfter(' ') }

    /** A full copy that cannot be read is kept for a look later, never overwritten. */
    private fun setAside() {
        Files.move(whole, folder.resolve("$ASIDE${System.currentTimeMillis()}.json"))
    }

    /** Carries out an order, and returns once it is safe. If it cannot be kept, nothing changes and this throws. */
    @Synchronized
    fun give(order: Order): Ledger {
        val next = ledger.after(order)
        when (order) {
            // What is removed must be gone from the disk too, so these write a new full copy.
            is Order.Remove, is Order.Clear, is Order.ForgetContacts -> {
                write(next, number + 1)
                folder.listDirectoryEntries("$ASIDE*").forEach { Files.delete(it) }
            }
            else -> if (spoiled) {
                write(next, number + 1)
            } else {
                append("${number + 1} ${Ledger.encode(order)}\n")
                number++
                ledger = next
            }
        }
        return next
    }

    private fun append(line: String) {
        val fresh = !orders.exists()
        RandomAccessFile(orders.toFile(), "rw").use { file ->
            val before = file.length()
            try {
                file.seek(before)
                file.write(line.toByteArray())
                file.fd.sync()
            } catch (problem: IOException) {
                // Half a line would spoil the next one.
                spoiled = runCatching { file.setLength(before) }.isFailure
                throw problem
            }
        }
        if (fresh) syncFolder()
    }

    /** Folds everything into a new full copy. */
    @Synchronized
    fun rewrite() = write(ledger, number)

    /** Writes the full copy beside the old one and swaps them in one step, then starts a new list of orders. */
    private fun write(next: Ledger, upTo: Long) {
        val fresh = folder.resolve("${whole.name}.new")
        FileChannel.open(fresh, CREATE, WRITE, TRUNCATE_EXISTING).use {
            val bytes = ByteBuffer.wrap("$upTo ${Ledger.encode(next)}".toByteArray())
            while (bytes.hasRemaining()) it.write(bytes)
            it.force(true)
        }
        Files.move(fresh, whole, ATOMIC_MOVE, REPLACE_EXISTING)
        // The new copy counts from this moment, even if clearing up after it fails.
        number = upTo
        ledger = next
        syncFolder()
        // From here on the old orders are ignored, because the copy is newer than all of them.
        Files.deleteIfExists(orders)
        spoiled = false
        syncFolder()
    }

    /** Makes a new, moved or deleted name permanent. Windows does this by itself and refuses the request. */
    private fun syncFolder() {
        runCatching { FileChannel.open(folder, READ).use { it.force(true) } }
    }

    override fun close() = lock.close()

    private companion object {
        const val ASIDE = "ledger-unreadable-"
    }
}
