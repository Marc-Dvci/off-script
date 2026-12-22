package offscript.booth

import java.awt.Desktop
import java.net.NetworkInterface
import java.net.URI
import java.nio.file.Path
import kotlin.system.exitProcess

private const val HELP = """Off Script, for a booth without a network.

  --port 8099        the port to use
  --data booth-data  the folder that keeps the board
  --lan              let another computer on this network show the queue's screen
  --quiet            do not open the browser
"""

fun main(arguments: Array<String>) {
    val options = arguments.toList()

    fun after(name: String) = options.getOrNull(options.indexOf(name) + 1).takeIf { name in options }
    if ("--help" in options) {
        print(HELP)
        return
    }
    val port = after("--port")?.toIntOrNull() ?: 8099
    val lan = "--lan" in options
    val journal = try {
        Journal(Path.of(after("--data") ?: "booth-data"))
    } catch (problem: FolderInUse) {
        System.err.println("${problem.message}. Its screens are at http://localhost:$port")
        exitProcess(1)
    }
    val server = try {
        Server(journal, port, lan).start()
    } catch (_: java.net.BindException) {
        System.err.println("Port $port is taken. Off Script may be running already; otherwise try --port ${port + 1}")
        exitProcess(1)
    }
    val here = "http://localhost:${server.port}"
    println("The player's screen:  $here/?booth")
    println("The queue's screen:   $here/?view=page")
    println("The staff desk:       $here/?view=staff")
    if (lan) addresses().forEach { println("From another computer: http://$it:${server.port}/?view=page") }
    println("Press Ctrl+C to stop. The board is kept in ${after("--data") ?: "booth-data"}.")
    if ("--quiet" !in options && Desktop.isDesktopSupported()) {
        runCatching { Desktop.getDesktop().browse(URI("$here/?booth")) }
    }
    Thread.currentThread().join()
}

private fun addresses(): List<String> = NetworkInterface.networkInterfaces().toList()
    .filter { it.isUp && !it.isLoopback }
    .flatMap { it.inetAddresses().toList() }
    .filter { it.address.size == 4 }
    .map { it.hostAddress }
