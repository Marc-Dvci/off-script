package offscript.stage

import kotlinx.browser.document
import kotlinx.browser.window
import offscript.core.Act
import offscript.core.Credit
import offscript.core.Dice
import offscript.core.Mark
import offscript.core.Message
import offscript.core.Order
import offscript.core.Script
import offscript.core.Show
import offscript.core.Summary
import offscript.core.Take
import offscript.stage.booth.Keeper
import offscript.stage.booth.Wire
import offscript.stage.gl.Canvas
import offscript.stage.gl.Vec3
import offscript.stage.page.LastPage
import offscript.stage.page.Page
import offscript.stage.page.Signature
import offscript.stage.page.add
import offscript.stage.scene.Director
import offscript.stage.scene.Lettering
import offscript.stage.scene.Pace
import offscript.stage.scene.Renderer
import offscript.stage.sound.Sound
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.events.KeyboardEvent
import org.w3c.dom.pointerevents.PointerEvent
import org.w3c.dom.url.URLSearchParams
import kotlin.js.Date
import kotlin.math.min
import kotlin.math.sqrt

/** Today at the booth, as 2027-03-09. */
fun today(): String {
    val now = Date()

    fun two(n: Int) = n.toString().padStart(2, '0')
    return "${now.getFullYear()}-${two(now.getMonth() + 1)}-${two(now.getDate())}"
}

/** The player's screen: joins the keys, the show, the picture, the sound and the board. */
class App(
    private val place: HTMLElement,
    shaders: Map<String, String>,
    private val keeper: Keeper,
    private val wire: Wire,
    private val page: Page?,
    private val options: URLSearchParams,
) {
    private val element = place.add("canvas") as HTMLCanvasElement
    private val canvas = Canvas(element)
    private val renderer = Renderer(canvas, shaders)
    private val sound = Sound()
    private val lettering = Lettering(canvas, renderer)
    private val director: Director
    private val last: LastPage
    private val doors: HTMLElement
    private val beats = mutableListOf<offscript.core.Beat>()
    private var newest: String? = null
    private val pace = Pace()
    private var sharpness = 1.0
    private var pad = BooleanArray(3)
    private var quiet = 0.0
    private val understudy = Dice(options.get("understudy")?.toIntOrNull() ?: 0)
    private var understudyWaits = 1.0
    private var muted = options.get("sound") == "off"
    private var day = today()
    private var untilNextLook = 0.0

    init {
        element.setAttribute("role", "img")
        element.setAttribute("aria-label", "A stage in a dark arena. A performer leaps between three marks while a spotlight tries to land where they will be.")
        resize()
        director = Director(renderer, lettering, sound, { element.width.toDouble() / element.height }, ::tell, ::finish)
        last = LastPage(place, { keeper.ledger.settings }, ::sign, ::today, ::leave) { sound.key() }
        director.touch = window.matchMedia("(pointer: coarse)").matches
        doors = doors()
        settle()
        keeper.onChange { settle() }
        wire.listen { if (it == Message.Hello) welcome() }
        wire.onJoin { welcome() }
        listen()
        house()
    }

    /** Picks up the board and settings, at the start and after every change. */
    private fun settle() {
        day = today()
        director.leader = keeper.ledger.board.leader(day)
        sound.volume = if (muted) 0.0 else keeper.ledger.settings.volume / 100.0
        if (director.scene == Director.Scene.HOUSE && !last.open) house()
    }

    private fun tell(news: Message) {
        // After a wait the next line says the same thing, so the other screen is not told what this one said.
        val message = if (news is Message.Settled && news.beat.waited) Message.Settled(news.beat.copy(read = news.beat.light)) else news
        when (message) {
            is Message.Rise -> if (message.act == Act.ONE) beats.clear()
            is Message.Settled -> beats += message.beat
            else -> Unit
        }
        page?.hear(message)
        wire.send(message)
    }

    private fun house() = tell(Message.House(keeper.ledger.board.withoutContacts(), today(), keeper.ledger.settings.event, newest))

    /** Another screen has just opened: tells it where the show is. */
    private fun welcome() {
        if (director.scene == Director.Scene.HOUSE || last.open) return house()
        wire.send(Message.SoFar(director.act, beats.toList()))
        director.sealed?.let(wire::send)
    }

    private fun finish(show: Show) {
        last.show(show)
        quiet = 0.0
    }

    private fun sign(show: Show, summary: Summary, by: Signature): Pair<offscript.core.Board, String> {
        val now = Date.now().toLong()
        val credit = Credit(
            id = now.toString(36) + "-" + show.seed.toUInt().toString(36),
            name = by.name,
            score = summary.score,
            moves = summary.moves,
            written = summary.written,
            habit = Script.describe(summary.habit),
            day = today(),
            at = now,
            take = Take.of(show).encode(),
            contact = by.contact,
        )
        newest = credit.id
        keeper.give(Order.Sign(credit))
        house()
        return keeper.ledger.board to credit.id
    }

    private fun leave() {
        last.close()
        director.openHouse()
        house()
    }

    // ---------------------------------------------------------------- keys, touch, gamepad

    private fun press(mark: Mark) {
        quiet = 0.0
        sound.wake()
        if (last.open) last.press(mark) else director.press(mark)
    }

    private fun listen() {
        window.addEventListener("keydown", { event ->
            event as KeyboardEvent
            if (event.target is HTMLInputElement || event.ctrlKey || event.metaKey || event.altKey) return@addEventListener
            val mark = KEYS[event.key.lowercase()]
            val typing = last.open && event.key.length == 1 && event.key != " "
            // A held key counts once. On the last page it may run through the letters, but never sign.
            if (event.repeat && !(last.open && last.touched && (mark == Mark.LEFT || mark == Mark.RIGHT))) {
                if (mark != null || event.key == "Enter") event.preventDefault()
                return@addEventListener
            }
            sound.wake()
            when {
                last.open && (typing || event.key == "Enter" || event.key == "Backspace") -> if (last.type(event.key)) event.preventDefault()
                mark != null -> {
                    event.preventDefault()
                    press(mark)
                }
                event.key == "Enter" -> press(Mark.MIDDLE)
                event.key.lowercase() == "f" -> fullScreen()
                event.key.lowercase() == "m" -> mute()
            }
        })
        element.addEventListener("pointerdown", { event ->
            event as PointerEvent
            val across = (event.clientX - place.getBoundingClientRect().left) / place.clientWidth
            press(Mark.entries[(across * 3).toInt().coerceIn(0, 2)])
        })
        window.addEventListener("pointermove", {
            quiet = 0.0
        })
        window.addEventListener("resize", { resize() })
        element.addEventListener("webglcontextlost", {
            it.preventDefault()
            window.location.reload()
        })
    }

    private fun readPad() {
        val pads = window.navigator.asDynamic().getGamepads?.call(window.navigator) ?: return
        val now = BooleanArray(3)
        for (i in 0 until (pads.length as Int)) {
            val one = pads[i] ?: continue

            fun down(button: Int) = one.buttons[button]?.pressed == true
            val x = (one.axes[0] as? Double) ?: 0.0
            now[0] = now[0] || down(14) || down(2) || x < -.6
            now[1] = now[1] || down(13) || down(12) || down(0)
            now[2] = now[2] || down(15) || down(1) || x > .6
        }
        for (mark in Mark.entries) if (now[mark.ordinal] && !pad[mark.ordinal]) press(mark)
        pad = now
    }

    private fun fullScreen() {
        if (document.fullscreenElement == null) document.documentElement?.requestFullscreen() else document.exitFullscreen()
    }

    private fun mute() {
        muted = !muted
        sound.volume = if (muted) 0.0 else keeper.ledger.settings.volume / 100.0
        doors.querySelector("button")!!.textContent = if (muted) "Sound on" else "Sound off"
    }

    /** Ways to the other screens, for whoever sets the booth up. They hide during a run and in the booth itself. */
    private fun doors(): HTMLElement = place.add("nav", "doors") {
        setAttribute("aria-label", "Other screens")
        val both = options.get("view") == "both"
        for ((view, name) in listOf(
            (if (both) "stage" else "both") to (if (both) "Stage only" else "Both screens"), "page" to "The line's screen",
            "staff" to "Staff desk",
        )) {
            (add("a", text = name) as HTMLAnchorElement).apply {
                href = "?view=$view"
                if (view == "page" || view == "staff") target = "_blank"
            }
        }
        add("button", text = if (muted) "Sound on" else "Sound off") { onclick = { mute() } }
    }

    // ---------------------------------------------------------------- every picture

    private fun resize() {
        val ratio = min(window.devicePixelRatio, 2.0)
        val share = pace.detail.screen
        sharpness = share
        val width = place.clientWidth * ratio
        val height = place.clientHeight * ratio
        val shrink = min(1.0, sqrt(MOST_PIXELS / (width * height)))
        element.width = (width * shrink * share).toInt().coerceAtLeast(16)
        element.height = (height * shrink * share).toInt().coerceAtLeast(16)
    }

    fun advance(seconds: Double) {
        untilNextLook -= seconds
        if (untilNextLook < 0 && director.scene == Director.Scene.HOUSE) {
            untilNextLook = 20.0
            // After midnight the board starts empty, even if nobody has touched the booth.
            if (today() != day) settle()
        }
        director.update(seconds)
        last.update(seconds)
        quiet += seconds
        if (options.get("understudy") != null) standIn(seconds)
    }

    fun draw() {
        val seen = director.scene == Director.Scene.HOUSE && !last.open && quiet < 6 && options.get("booth") == null
        doors.classList.toggle("on", seen)
        // The last page covers the stage: nothing to draw behind it.
        pace.crowded = director.scene == Director.Scene.INTERVAL
        if (pace.detail.screen != sharpness) resize()
        if (director.scene != Director.Scene.LAST_PAGE) director.draw(pace.detail)
    }

    /** Plays by itself, to leave the booth running overnight or to test it. */
    private fun standIn(seconds: Double) {
        understudyWaits -= seconds
        if (understudyWaits > 0) return
        understudyWaits = .25 + .45 * understudy.nextDouble()
        when {
            last.open -> if (!last.type("ABCDEFGHKLMNPRTVWXYZ"[understudy.nextInt(20)].toString()) || understudy.nextDouble() < .3) last.type("Enter")
            director.scene == Director.Scene.HOUSE -> director.press(Mark.MIDDLE)
            director.scene == Director.Scene.PLAY -> director.press(Mark.entries[understudy.nextInt(3)])
        }
    }

    fun run() {
        rehearse()
        var before = window.performance.now()

        fun next(now: Double) {
            val seconds = (now - before) / 1000
            before = now
            // Nobody saw the stage for a while, so whoever was playing has gone.
            if (seconds > AWAY && (last.open || director.scene != Director.Scene.HOUSE)) leave()
            readPad()
            advance(seconds.coerceIn(0.0, .1))
            draw()
            pace.watch(seconds, playing = last.open || director.scene != Director.Scene.HOUSE)
            window.requestAnimationFrame(::next)
        }
        window.requestAnimationFrame(::next)
        awake()
    }

    /** Draws a few pictures nobody sees, so that the driver is ready for the first key, and measures how long one takes. */
    private fun rehearse() {
        val start = window.performance.now()
        var shortest = Double.MAX_VALUE
        var pictures = 0
        // A graphics card that was asleep needs some of them to wake up.
        while (pictures < 3 || (shortest > 8 && pictures < 12 && window.performance.now() - start < 350)) {
            val from = window.performance.now()
            draw()
            canvas.finish()
            shortest = min(shortest, window.performance.now() - from)
            pictures++
        }
        pace.start(shortest)
    }

    private fun awake() {
        val lock = window.navigator.asDynamic().wakeLock ?: return

        fun ask() {
            if (document.asDynamic().visibilityState == "visible") lock.request("screen").then({ }, { })
        }
        ask()
        document.addEventListener("visibilitychange", { ask() })
    }

    /** For tests and films: the state of the show, and a clock that moves by hand. */
    fun handle(): dynamic {
        val hand = js("({})")
        hand.tick = { ms: Double ->
            var left = ms
            while (left > 0) {
                val step = min(left, 1000.0 / 60)
                advance(step / 1000)
                left -= step
            }
        }
        hand.draw = { draw() }
        hand.closeUp = { x: Double, y: Double, z: Double, tx: Double, ty: Double, tz: Double, lens: Double ->
            director.closeUp = Triple(Vec3(x, y, z), Vec3(tx, ty, tz), lens)
        }
        hand.way = { way: Int -> director.way = way }
        hand.scene = { if (last.open) "LAST_PAGE" else director.scene.name }
        hand.scale = { pace.detail.share }
        hand.hold = { rung: Int -> pace.hold(rung) }
        hand.waiting = { director.waiting }
        hand.signed = { keeper.ledger.board.credits.size }
        return hand
    }

    private companion object {
        const val MOST_PIXELS = 2560.0 * 1440

        /** Seconds a window can be hidden in the middle of a run. */
        const val AWAY = 12.0

        val KEYS = mapOf(
            "arrowleft" to Mark.LEFT, "a" to Mark.LEFT, "1" to Mark.LEFT,
            "arrowdown" to Mark.MIDDLE, "arrowup" to Mark.MIDDLE, "s" to Mark.MIDDLE, "w" to Mark.MIDDLE, "2" to Mark.MIDDLE, " " to Mark.MIDDLE,
            "arrowright" to Mark.RIGHT, "d" to Mark.RIGHT, "3" to Mark.RIGHT,
        )
    }
}
