package offscript.stage.sound

import kotlinx.browser.window
import offscript.core.Dice
import org.khronos.webgl.Float32Array
import org.khronos.webgl.get
import org.khronos.webgl.set
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Every sound of the show, worked out from noise and sine waves when the page opens. No recordings are used.
 *
 * The drummer plays along: the busier the crowd, the more it hits.
 */
class Sound {
    private var context: dynamic = null
    private var broken = false
    private var dry: dynamic = null
    private var hall: dynamic = null
    private var murmur: dynamic = null
    private var master: dynamic = null
    private val made = mutableMapOf<String, dynamic>()
    private val dice = Dice(77)

    /** Beats per minute of the drummer, or 0 when silent, and how hard they play. */
    var tempo = 0.0
    var heat = 0.0
    private var nextBeat = 0.0
    private var step = 0

    var volume = .8
        set(value) {
            field = value
            if (context != null) master.gain.setTargetAtTime(value, context.currentTime, .05)
        }

    /** When each clap falls, how loud it is, and its pitch. */
    private val hands = List(420) { Triple(dice.nextDouble().pow(1.4) * 3.0, .25 + .75 * dice.nextDouble(), 700 + 1500 * dice.nextDouble()) }
        .sortedBy { it.first }

    /** One sound: its length, its channels, and what goes into them. */
    private class Recipe(val name: String, val seconds: Double, val channels: Int, val fill: (channel: Int, into: Float32Array) -> Unit)

    private val recipes = mutableListOf<Recipe>()
    private val ready = mutableMapOf<String, List<Float32Array>>()

    init {
        write()
        prepare()
    }

    /** Works the sounds out one by one while the title shows, so that the first key of the day answers at once. */
    private fun prepare() {
        val next = recipes.firstOrNull { it.name !in ready } ?: return
        window.setTimeout({
            cook(next)
            prepare()
        }, 30)
    }

    private fun cook(recipe: Recipe) = ready.getOrPut(recipe.name) {
        List(recipe.channels) { channel -> Float32Array((recipe.seconds * RATE).toInt()).also { recipe.fill(channel, it) } }
    }

    /** Browsers only allow sound after a key or a click, so the first one calls this. */
    fun wake() {
        // A computer without a sound card still plays the game.
        if (context == null && !broken) {
            runCatching { build() }.onFailure {
                context = null
                broken = true
            }
        }
        if (context != null && context.state == "suspended") context.resume()
    }

    private fun build() {
        if (js("!(window.AudioContext || window.webkitAudioContext)").unsafeCast<Boolean>()) return
        val c = js("new (window.AudioContext || window.webkitAudioContext)({latencyHint: 'interactive', sampleRate: 48000})")
        context = c
        master = c.createGain()
        master.gain.value = volume
        val press = c.createDynamicsCompressor()
        press.threshold.value = -16
        press.ratio.value = 5
        press.attack.value = .003
        press.release.value = .18
        master.connect(press)
        // A second, much harder one stops the loudest hits from clipping.
        val limit = c.createDynamicsCompressor()
        limit.threshold.value = -5
        limit.knee.value = 0
        limit.ratio.value = 20
        limit.attack.value = .001
        limit.release.value = .08
        val room = c.createGain()
        room.gain.value = .84
        press.connect(limit)
        limit.connect(room)
        room.connect(c.destination)
        for (recipe in recipes) made[recipe.name] = buffer(cook(recipe))
        dry = c.createGain()
        dry.connect(master)
        hall = c.createConvolver()
        hall.buffer = made.getValue("hall")
        val far = c.createGain()
        far.gain.value = .55
        hall.connect(far)
        far.connect(master)

        val air = c.createBufferSource()
        air.buffer = made.getValue("air")
        air.loop = true
        murmur = c.createGain()
        murmur.gain.value = 0
        for ((f, q, g) in listOf(Triple(420.0, .9, .8), Triple(980.0, 1.4, .35), Triple(2300.0, 1.8, .10))) {
            val filter = c.createBiquadFilter()
            filter.type = "bandpass"
            filter.frequency.value = f
            filter.Q.value = q
            val level = c.createGain()
            level.gain.value = g
            air.connect(filter)
            filter.connect(level)
            level.connect(murmur)
        }
        murmur.connect(hall)
        murmur.connect(dry)
        air.start()
    }

    private fun write() {
        make("clunk", .22) { t, _ -> noise() * exp(-t * 210) * .8 + sin(2 * PI * (62 * t + 5 * (1 - exp(-t * 40)))) * exp(-t * 24) }
        make("land", .30) { t, _ -> sin(2 * PI * (46 * t + 3.2 * (1 - exp(-t * 34)))) * exp(-t * 17) + noise() * exp(-t * 70) * .25 }
        make("kick", .32) { t, _ -> sin(2 * PI * (44 * t + 4.6 * (1 - exp(-t * 46)))) * exp(-t * 13) }
        make("low", .55) { t, _ -> tanh(1.6 * sin(2 * PI * (76 * t + 2.0 * (1 - exp(-t * 26))))) * exp(-t * 8.5) + noise() * exp(-t * 160) * .18 }
        make("high", .45) { t, _ -> tanh(1.6 * sin(2 * PI * (118 * t + 2.0 * (1 - exp(-t * 28))))) * exp(-t * 10) + noise() * exp(-t * 170) * .18 }
        var smooth = 0.0
        make("brush", .20) { t, _ ->
            val n = noise()
            smooth += (n - smooth) * .55
            (n - smooth) * exp(-t * 22) * (1 - exp(-t * 300))
        }
        var before = 0.0
        make("hat", .07) { t, _ ->
            val n = noise()
            val sharp = n - before
            before = n
            sharp * exp(-t * 85) * .5
        }
        make("wood", .12) { t, _ -> (sin(2 * PI * 820 * t) + .5 * sin(2 * PI * 1310 * t)) * exp(-t * 52) }
        make("key", .05) { t, _ -> noise() * exp(-t * 260) + sin(2 * PI * 240 * t) * exp(-t * 130) * .5 }
        var band = 0.0
        var speed = 0.0
        make("scratch", .30) { t, _ ->
            val n = noise()
            speed += .30 * (n - band) - speed * .42
            band += speed
            band * (.5 + .5 * sin(2 * PI * 11 * t + 1)).pow(1.5) * exp(-t * 4) * 1.6
        }
        var low = 0.0
        make("whoosh", .42) { t, _ ->
            val open = sin(PI * min(1.0, t / .40))
            low += (noise() - low) * (.03 + .16 * open)
            low * open * open * 2.4
        }
        make("gong", 2.6) { t, _ ->
            var sum = 0.0
            for ((f, a, d) in PARTIALS) {
                sum += a * sin(2 * PI * f * t + .6 * sin(2 * PI * 3.1 * t) * exp(-t * 3)) * exp(-t * d)
            }
            tanh(sum * 1.3) * (1 - exp(-t * 500)) * .8 + noise() * exp(-t * 60) * .3
        }
        recipes += Recipe("clap", 3.4, 2, ::clapping)
        make("hall", 2.6, 2) { t, _ -> noise() * exp(-t * 2.7) * (1 - exp(-t * 90)) * .5 }
        make("air", 5.0, 2) { _, _ -> noise() }
    }

    private fun noise() = dice.nextDouble() * 2 - 1

    private fun clapping(channel: Int, into: Float32Array) {
        for ((i, hand) in hands.withIndex()) {
            val (at, loud, pitch) = hand
            if (i % 2 != channel && i % 5 != 0) continue
            val first = (at * RATE).toInt()
            for (n in first until min(first + (.03 * RATE).toInt(), into.length)) {
                val t = (n - first) / RATE
                into[n] = into[n] + (noise() * loud * exp(-t * 190) * (.6 + .4 * sin(2 * PI * pitch * t))).toFloat()
            }
        }
        for (n in 0 until into.length) {
            val t = n / RATE
            into[n] = into[n] * (min(1.0, t * 5) * exp(-maxOf(0.0, t - 1.6) * 1.4) * .5).toFloat()
        }
    }

    private fun buffer(sound: List<Float32Array>): dynamic {
        val out = context.createBuffer(sound.size, sound[0].length, RATE)
        sound.forEachIndexed { channel, data -> out.copyToChannel(data, channel) }
        return out
    }

    private fun make(name: String, seconds: Double, channels: Int = 1, wave: (Double, Int) -> Double) {
        recipes += Recipe(name, seconds, channels) { channel, into -> for (n in 0 until into.length) into[n] = wave(n / RATE, channel).toFloat() }
    }

    private fun hit(name: String, loud: Double, pan: Double = 0.0, rate: Double = 1.0, room: Double = .3, at: Double = 0.0) {
        if (context == null || context.state != "running") return
        val source = context.createBufferSource()
        source.buffer = made[name]
        source.playbackRate.value = rate
        val level = context.createGain()
        level.gain.value = loud
        val side = context.createStereoPanner()
        side.pan.value = pan.coerceIn(-1.0, 1.0)
        source.connect(level)
        level.connect(side)
        side.connect(dry)
        if (room > 0) {
            val send = context.createGain()
            send.gain.value = room
            side.connect(send)
            send.connect(hall)
        }
        source.start(maxOf(at, context.currentTime as Double))
    }

    private fun wobble(size: Double) = 1 + (dice.nextDouble() - .5) * size

    fun lightOn(pan: Double = 0.0) = hit("clunk", .85, pan * .5, room = .5)

    fun leap(pan: Double) = hit("whoosh", .42, pan * .6, wobble(.3), room = .15)

    fun land(pan: Double) = hit("land", .55, pan * .6, wobble(.15), room = .25)

    fun strike(pan: Double) = hit("scratch", .34, pan * .6, wobble(.3), room = .08)

    fun caught(pan: Double) {
        hit("gong", .55, pan * .4, 1.0, room = .5)
        hit("low", .8, pan * .4, .8, room = .4)
    }

    fun key() = hit("key", .20, 0.0, wobble(.3), room = .05)

    fun note(index: Int) = hit("wood", .30, 0.0, .62 * 2.0.pow(SCALE[index % SCALE.size] / 12.0 + index / SCALE.size * .5), room = .6)

    fun applause() = hit("clap", .8, room = .6)

    fun finale() {
        hit("gong", .8, room = .8)
        hit("kick", .9, room = .5)
    }

    /** How loud the house is, from 0 to 1. */
    fun house(level: Double) {
        if (context != null) murmur.gain.setTargetAtTime(level * .16, context.currentTime, .35)
    }

    /** Called for every picture: keeps the drummer a fraction of a second ahead. */
    fun update() {
        if (context == null || tempo <= 0 || context.state != "running") {
            nextBeat = 0.0
            return
        }
        val now = context.currentTime as Double
        if (nextBeat < now - .5) nextBeat = now + .05
        val eighth = 60 / tempo / 2
        while (nextBeat < now + .14) {
            drum(step, nextBeat, eighth)
            nextBeat += eighth
            step++
        }
    }

    private fun drum(step: Int, at: Double, eighth: Double) {
        val place = step % 8
        val busy = heat.coerceIn(0.0, 1.0)

        fun chance(p: Double) = dice.nextDouble() < p
        val swing = if (step % 2 == 1) eighth * .16 else 0.0
        if (place == 0 || (place == 5 && chance(.4 + .4 * busy)) || (place == 3 && chance(.25 * busy))) hit("kick", .62, room = .12, at = at + swing)
        if (place == 2 || place == 6) hit("brush", .40 + .2 * busy, .15, wobble(.1), .2, at + swing)
        if (chance(.35 + .5 * busy)) hit("hat", .16 + .1 * busy, .3, wobble(.2), .05, at + swing)
        if (place % 2 == 1 &&
            chance(.18 + .5 * busy)
        ) {
            hit(if (chance(.5)) "low" else "high", .26 + .26 * busy, if (place < 4) -.35 else .35, wobble(.08), .3, at + swing)
        }
        if (place == 7 && chance(.5 * busy)) for (i in 0..2) hit("high", .22 + .1 * i, .3 - .3 * i, 1.0 - .1 * i, .3, at + swing + i * eighth / 3)
    }

    private companion object {
        /** Samples a second, asked of the browser too: it fits them to the speakers. */
        const val RATE = 48_000.0

        /** The gong: the pitch of each partial, how loud it is, and how fast it dies away. */
        val PARTIALS = listOf(Triple(55.0, 1.0, 1.3), Triple(82.6, .7, 1.8), Triple(110.7, .5, 2.4), Triple(164.0, .35, 3.4), Triple(233.0, .22, 5.0))
        val SCALE = intArrayOf(0, 3, 5, 7, 10)
    }
}
