package offscript.stage

import kotlinx.browser.document
import kotlinx.browser.window
import offscript.core.Message
import offscript.stage.booth.Desk
import offscript.stage.booth.Keeper
import offscript.stage.booth.Wire
import offscript.stage.booth.joinBooth
import offscript.stage.page.Page
import offscript.stage.page.add
import org.w3c.dom.url.URLSearchParams
import kotlin.js.Promise

/** Every shader, by the name of its file. */
private val SHADERS = listOf(
    "air.frag", "arena.frag", "blur.frag", "coat.frag", "coat.vert", "common.glsl", "crowd.frag", "crowd.vert",
    "depth.frag", "down.frag", "figure.frag", "figure.vert", "final.frag", "floor.frag", "ghost.frag", "haze.frag",
    "light.frag", "light.vert", "mane.frag", "performer.glsl", "screen.vert", "shafts.frag", "strike.frag", "up.frag",
    "world.vert",
)

fun main() {
    val options = URLSearchParams(window.location.search)
    joinBooth(staff = options.get("view") == "staff") { keeper, wire, onServer ->
        if (!onServer) keepOffline()
        when (options.get("view")) {
            "page" -> queueScreen(wire)
            "staff" -> Desk(document.body!!, keeper, ::today)
            else -> stage(options, keeper, wire)
        }
    }
}

private fun queueScreen(wire: Wire) {
    document.title = "Off Script: the queue's screen"
    val page = Page(document.body!!)
    wire.listen(page::hear)
    wire.onJoin { wire.send(Message.Hello) }
}

private fun stage(options: URLSearchParams, keeper: Keeper, wire: Wire) {
    val body = document.body!!
    val both = options.get("view") == "both"
    if (both) body.classList.add("both")
    val place = body.add("main", "stage")
    val page = if (both) Page(body) else null
    val wait = place.add("p", "wait", "Setting the stage.")
    val fonts = listOf("700", "400", "italic 400").map { "$it 40px 'Courier Prime'" }.map { document.asDynamic().fonts.load(it).unsafeCast<Promise<Any>>() }
    val files = SHADERS.map { name -> window.fetch("shaders/$name").then { it.text() }.then { it } }
    Promise.all(fonts.toTypedArray()).then { Promise.all(files.toTypedArray()) }.then { texts ->
        val sources = SHADERS.zip(texts.unsafeCast<Array<String>>().map { it.replace("\r\n", "\n") }).toMap()
        // One picture for the message before the heavy work starts.
        window.requestAnimationFrame {
            window.setTimeout({ open(place, sources, keeper, wire, page, options, wait) }, 0)
        }
    }.catch { fail(wait, it) }
}

private fun open(
    place: org.w3c.dom.HTMLElement, sources: Map<String, String>, keeper: Keeper, wire: Wire, page: Page?, options: URLSearchParams,
    wait: org.w3c.dom.HTMLElement,
) {
    try {
        val app = App(place, sources, keeper, wire, page, options)
        wait.classList.add("gone")
        window.setTimeout({ wait.remove() }, 900)
        window.asDynamic().offScript = app.handle()
        if (options.get("clock") != "manual") app.run()
    } catch (problem: Throwable) {
        fail(wait, problem)
    }
}

private fun fail(wait: org.w3c.dom.HTMLElement, problem: Throwable) {
    console.error(problem.stackTraceToString())
    wait.textContent = problem.message ?: "The stage could not be set up in this browser."
}

/** Keeps a copy of every file, so that the game opens without a network after the first visit. */
private fun keepOffline() {
    val worker = window.navigator.asDynamic().serviceWorker ?: return
    worker.register("sw.js").then({ }, { })
}
