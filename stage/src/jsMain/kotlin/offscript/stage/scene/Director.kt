package offscript.stage.scene

import offscript.core.Act
import offscript.core.Beat
import offscript.core.Credit
import offscript.core.Dice
import offscript.core.Mark
import offscript.core.Message
import offscript.core.Phase
import offscript.core.Rules
import offscript.core.Show
import offscript.core.Summary
import offscript.core.Take
import offscript.stage.body.Choreography
import offscript.stage.body.Coat
import offscript.stage.body.Dancer
import offscript.stage.body.Mane
import offscript.stage.gl.Mat4
import offscript.stage.gl.Vec3
import offscript.stage.gl.approach
import offscript.stage.gl.clamp01
import offscript.stage.gl.mix
import offscript.stage.gl.radians
import offscript.stage.gl.smooth
import offscript.stage.page.grouped
import offscript.stage.sound.Sound
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

/** A number that moves towards its target instead of jumping there. */
private class Glide(var value: Double, private val speed: Double) {
    var target = value

    fun update(dt: Double) {
        value += (target - value) * approach(speed, dt)
    }

    fun jump(to: Double) {
        value = to
        target = to
    }
}

/** Turns a run into theatre: decides at every moment where the light is, what the performer does and who sees what. */
class Director(
    private val renderer: Renderer,
    private val lettering: Lettering,
    private val sound: Sound,
    private val aspect: () -> Double,
    private val tell: (Message) -> Unit,
    private val lastPage: (Show) -> Unit,
) {
    enum class Scene { HOUSE, OPENING, PLAY, INTERVAL, CURTAIN, LAST_PAGE }

    private val rules = Rules()
    private val dancer = Dancer()
    private val coat = Coat()
    private val mane = Mane()
    private val look = Look()
    private val arrivals: Map<Int, Snapshot>
    private val dress: Costume
    private val dice = Dice(5)

    var scene = Scene.HOUSE
        private set
    private var sceneTime = 0.0
    private var time = 0.0
    private var show = Show(1, rules)
    private var clock = 0.0
    private var told = -1

    /** What the house plays to itself while nobody is there. */
    private var demo: List<offscript.core.Press>? = null
    private var demoNext = .9
    private var demoTold = 0
    var leader: Credit? = null
        set(value) {
            if (field?.id != value?.id && scene == Scene.HOUSE) demo = null
            field = value
        }

    /** True when a line is written and the player has not answered yet. */
    val waiting: Boolean get() = scene == Scene.PLAY && clock >= show.cue.opensAt

    val act: Act get() = show.cue.act

    /** The line that is written and not answered yet, for a screen that opens in the middle of a run. */
    val sealed: Message.Sealed? get() = if (waiting) Message.Sealed(show.cue.index, show.cue.act) else null

    /** True when the player has no keyboard. */
    var touch = false

    /** Something to do later in the scene. The end of a leap is done even when the act ends under it. */
    private class Later(val at: Double, val whatever: Boolean, val run: () -> Unit)

    private val later = mutableListOf<Later>()
    private val copies = mutableListOf<Copy>()
    private val trail = mutableListOf<Pair<Snapshot, Beat>>()

    /** The last few instants of a leap, left hanging behind the performer. */
    private val plates: List<Snapshot>
    private val plateAge = DoubleArray(PLATES) { 9.0 }
    private var plate = 0
    private var plateDue = 0.0

    /** Always the same way to leap, for close-ups and films. */
    var way: Int? = null

    /** Escapes in a row. */
    private var streak = 0
    private var puffAge = 9.0

    /** A pale copy, its red strike, and how long it has been there. */
    private class Copy(val ghost: Ghost, val strike: Strike?, val stays: Double) {
        var age = 0.0
    }

    // The follow spot.
    private var spotFrom = 0.0
    private var spotTo = 0.0
    private var spotAge = 9.0
    private var spotTakes = .09
    private val spotPower = Glide(0.0, 16.0)
    private val spotWidth = Glide(1.0, 9.0)
    private var searching = false
    private var struckAt = -9.0

    // The house.
    private val phones = Glide(.12, 3.2)
    private val cheer = Glide(.1, 3.0)
    private val roof = Glide(.0, 3.5)
    private val cool = Glide(1.0, 5.0)
    private val words = Glide(0.0, 9.0)
    private val lens = Glide(40.0, 7.0)
    private val eyeX = Glide(0.0, 4.0)
    private val eyeY = Glide(1.35, 2.0)
    private val eyeZ = Glide(6.2, 2.0)
    private val lookX = Glide(0.0, 5.0)
    private val lookY = Glide(2.0, 2.5)
    private val aura = Glide(0.0, 3.0)
    private val front = Glide(0.0, 3.4)
    private val veil = Glide(1.0, 4.0)
    private var shake = 0.0
    private var flash = 0.0
    private val tapes = DoubleArray(3)
    private var title = 0.0

    init {
        fun settle(seconds: Double) {
            val steps = (seconds * 120).toInt()
            repeat(steps) {
                dancer.update(1.0 / 120)
                coat.step(dancer.joints, 1.0 / 120, seen = it == steps - 1)
                mane.step(dancer.joints, 1.0 / 120, seen = it == steps - 1)
            }
        }
        settle(1.2)
        arrivals = listOf(-1 to Mark.RIGHT, 0 to Mark.MIDDLE, 1 to Mark.LEFT).associate { (way, from) ->
            dancer.stand(from)
            settle(1.0)
            dancer.leap(from, Mark.MIDDLE, false, .34)
            settle(.66)
            way to renderer.snapshot(dancer.joints, coat, mane, dancer.x)
        }
        dancer.stand(Mark.MIDDLE)
        coat.reset()
        mane.reset()
        settle(1.2)
        dress = renderer.costume(coat, mane)
        plates = List(PLATES) { renderer.snapshot(dancer.joints, coat, mane, dancer.x) }
        lettering.printBack()
        openHouse()
    }

    // ---------------------------------------------------------------- scenes

    private fun enter(next: Scene) {
        val unfinished = if (next == Scene.INTERVAL || next == Scene.CURTAIN) later.filter { it.whatever } else emptyList()
        later.clear()
        unfinished.mapTo(later) { Later(it.at - sceneTime, true, it.run) }
        scene = next
        sceneTime = 0.0
    }

    private fun after(seconds: Double, whatever: Boolean = false, run: () -> Unit) {
        later += Later(sceneTime + seconds, whatever, run)
    }

    /** Nobody is playing: the performer dances, the light misses, the name of the game hangs in the haze. */
    fun openHouse() {
        enter(Scene.HOUSE)
        demo = null
        clearStage()
        look.wordTint = Vec3(1.0, 1.0, 1.0)
        title = 0.0
        words.jump(0.0)
        words.target = 1.0
        phones.target = .20
        cheer.target = .15
        roof.target = .30
        cool.target = 1.0
        spotPower.target = .9
        lens.target = 40.0
        eyeY.target = 1.35
        eyeZ.target = 6.6
        lookY.target = 2.25
        sound.tempo = 0.0
        sound.house(.25)
        lettering.ring("", "")
        drawTitle()
    }

    private fun drawTitle() {
        val best = leader
        val note = if (best ==
            null
        ) {
            "45 seconds. Three ${if (touch) "marks" else "keys"}. Be hard to read."
        } else {
            "To beat: ${best.name}, ${best.score.grouped()}"
        }
        lettering.title(clamp01((title - .9) / .55), if (touch) "Tap the stage to play" else "Press \u2190 \u2193 \u2192 to play", note)
    }

    /** Someone stepped up. */
    fun begin() {
        if (scene == Scene.OPENING || scene == Scene.PLAY || scene == Scene.INTERVAL || scene == Scene.CURTAIN) return
        enter(Scene.OPENING)
        clearStage()
        show = Show((dice.nextDouble() * Int.MAX_VALUE).toInt() xor (time * 1000).toInt(), rules)
        clock = 0.0
        told = -1
        streak = 0
        words.jump(0.0)
        look.wordTint = Vec3(1.0, .93, .82)
        spotPower.jump(0.0)
        searching = false
        phones.jump(0.0)
        roof.target = 0.0
        cool.target = .55
        cheer.target = 0.0
        eyeZ.target = 6.2
        lookY.target = 1.95
        dancer.stand(Mark.MIDDLE)
        dancer.change(Choreography.ready, .3)
        coat.reset()
        mane.reset()
        sound.tempo = 0.0
        sound.house(.10)
        lettering.clear()
        tell(Message.Rise(Act.ONE))
        after(.40) {
            sound.lightOn()
            pointAt(0.0, .01)
            spotPower.jump(1.25)
            spotPower.target = 1.0
            flash = .05
            lettering.rule(Mark.entries.map { over(Dancer.place(it)) }, touch)
            words.target = 1.0
            for (i in 0..2) after(.10 + .13 * i) { tapes[i] = 1.6 }
        }
        after(2.30) { words.target = 0.0 }
        after(2.55) {
            enter(Scene.PLAY)
            sound.tempo = 104.0
            sound.house(.35)
        }
    }

    /** Skips what is left of the opening for someone who knows the rule. */
    private fun hurry() {
        if (sceneTime < .7) return
        words.target = 0.0
        enter(Scene.PLAY)
        sound.tempo = 104.0
        sound.house(.35)
    }

    /** Where a mark is on the picture, a little above the floor. */
    private fun over(x: Double): Pair<Double, Double> {
        val view = Mat4.times(Mat4.perspective(radians(wideEnough(40.0)), aspect(), .3, 80.0), Mat4.lookAt(Vec3(0.0, 1.35, 6.2), Vec3(0.0, 1.95, 0.0), Vec3.UP))
        val p = Mat4.project(view, Vec3(x, if (x == 0.0) 2.12 else .55, 0.0))
        return p.x to p.y
    }

    private fun interval() {
        enter(Scene.INTERVAL)
        val summary = Summary.of(show.beats)
        tell(Message.Interval(summary))
        sound.tempo = 0.0
        sound.lightOn()
        sound.house(.06)
        searching = false
        spotPower.jump(0.0)
        cool.target = .30
        roof.target = 0.0
        look.wordTint = Vec3(1.0, .93, .82)
        lettering.ring("", "")
        after(.75) {
            lettering.say("The light was", "pretending.", y = 200.0)
            words.target = 1.0
        }
        after(.9) { dancer.change(if (dancer.x > .1) Choreography.awe.mirrored() else Choreography.awe, 1.1) }
        eyeZ.target = 6.5
        lookY.target = 2.05

        after(.6) { hangLeaps(summary) }
        after(2.15) { words.target = 0.0 }
        after(2.35) {
            lettering.say("It wrote ${summary.written} of", "your ${summary.moves} moves.", size = 84.0, y = 150.0)
            words.target = 1.0
            phones.target = .04
            aura.target = 1.0
        }
        after(4.75) {
            words.target = 0.0
            for (copy in copies) copy.age = copy.stays - .5
            aura.target = 0.0
        }
        after(5.15) {
            lettering.say("Now it goes first.")
            words.jump(0.0)
            words.target = 1.0
            sound.finale()
            roof.target = .85
            dancer.change(Choreography.ready, .5)
            eyeZ.target = 6.0
            lookY.target = 1.95
        }
        after(6.25) {
            words.target = 0.0
            roof.target = .16
            sound.lightOn()
            show.raiseCurtain()
            clock = show.now.toDouble()
            dropTrail()
            tell(Message.Rise(Act.TWO))
            enter(Scene.PLAY)
            sound.tempo = 138.0
            sound.house(.5)
        }
    }

    /** All the leaps of act one, one after the other, each where it belongs in the row. */
    private fun hangLeaps(summary: Summary) {
        val seen = trail.takeLast(26)
        val each = 1.55 / maxOf(1, seen.size)
        // In the order they happened, in two rows, as on a plate by Marey: the back row first, then the front one.
        val row = (seen.size + 1) / 2
        val gap = (WIDEST / maxOf(1, row - 1)).coerceAtMost(.72)
        var written = 0
        seen.forEachIndexed { i, (body, beat) ->
            after(2.35 - .6 + i * each) {
                val front = i >= row
                val along = if (front) i - row else i
                val length = if (front) seen.size - row else row
                val x = (along - (length - 1) / 2.0) * gap * if (front) 1.0 else 1.18
                val z = (if (front) -1.0 else -3.1) + .012 * along
                val tint = if (beat.written) Vec3(1.0, .90, .74) else Vec3(.40, .52, .74)
                copies += Copy(Ghost(body, x, z, if (front) .02 else .92, tint, if (beat.written) .74 else .30), null, 99.0)
                if (beat.written) {
                    written++
                    sound.note(written)
                    phones.target = (phones.target - phones.value * .5 / maxOf(1, summary.written)).coerceAtLeast(.02)
                }
            }
        }
    }

    private fun curtain() {
        enter(Scene.CURTAIN)
        val summary = Summary.of(show.beats)
        tell(Message.Curtain(summary, Take.of(show).encode()))
        searching = false
        sound.tempo = 0.0
        pointAt(dancer.bound, .2)
        spotPower.jump(1.1)
        spotPower.target = .80
        veil.target = .38
        front.target = 1.0
        words.target = 0.0
        roof.target = .55
        phones.target = .15 + .85 * summary.offScript / maxOf(1, summary.moves)
        cheer.target = 1.0
        lettering.ring("", "")
        lookY.target = 1.62
        eyeZ.target = 5.8
        after(.15) { sound.finale() }
        after(.35) {
            dancer.bow()
            sound.applause()
            sound.house(.9)
        }
        after(2.35) { spotWidth.target = 5.0 }
        after(2.75) { lastPage(show) }
        after(3.0) {
            enter(Scene.LAST_PAGE)
            sound.house(.2)
        }
    }

    private fun walkedOut() {
        tell(Message.WalkedOut)
        openHouse()
    }

    private fun clearStage() {
        copies.forEach { copy -> copy.strike?.shape?.free() }
        copies.clear()
        look.ghosts.clear()
        look.strikes.clear()
        dropTrail()
        searching = false
        aura.jump(0.0)
        front.jump(0.0)
        veil.jump(1.0)
        spotWidth.jump(1.0)
        look.ringPower = 0.0
    }

    private fun dropTrail() {
        val gone = trail.map { it.first }
        copies.removeAll { it.ghost.body in gone }
        look.ghosts.removeAll { it.body in gone }
        gone.forEach { renderer.release(it) }
        trail.clear()
    }

    // ---------------------------------------------------------------- the run

    /** The player asks for a mark. */
    fun press(mark: Mark) {
        sound.wake()
        when (scene) {
            Scene.HOUSE -> begin()
            Scene.OPENING -> hurry()
            Scene.PLAY -> {
                tapes[mark.ordinal] = 1.0
                show.press(mark, clock.toInt()).forEach { perform(it, live = true) }
                follow()
            }
            else -> Unit
        }
    }

    private fun play(dt: Double) {
        clock += dt * 1000
        show.advance(clock.toInt()).forEach { perform(it, live = true) }
        follow()
    }

    /** Tells the page about a new line, and moves on when the act is over. */
    private fun follow() {
        when (show.phase) {
            Phase.LEFT -> return walkedOut()
            Phase.INTERVAL -> if (scene == Scene.PLAY) return interval()
            Phase.CURTAIN -> if (scene == Scene.PLAY) return curtain()
            else -> Unit
        }
        if (show.cue.index != told && clock >= show.cue.opensAt) {
            told = show.cue.index
            tell(Message.Sealed(show.cue.index, show.cue.act))
        }
        val seconds = (show.left + 999) / 1000
        val last = show.beats.lastOrNull { it.act == Act.TWO && !it.waited }
        if (show.phase == Phase.ACT_ONE) {
            lettering.ring("ACT ONE", "0:${seconds.toString().padStart(2, '0')}")
        } else {
            lettering.ring(last?.read?.name ?: "ACT TWO", "0:${seconds.toString().padStart(2, '0')}", struck = last != null && last.offScript)
        }
    }

    /** Shows one finished move: the leap, the light, the pale copy where the machine expected the player. */
    private fun perform(beat: Beat, live: Boolean) {
        if (live) tell(Message.Settled(beat))
        val lightX = Dancer.place(beat.light)
        val move = beat.move
        struckAt = time
        searching = false
        if (move == null) {
            streak = 0
            dancer.flinch()
            pointAt(lightX, .06)
            spotPower.jump(1.3)
            spotPower.target = 1.0
            if (live) sound.caught(lightX)
            hurt()
            return
        }
        val goingTo = Dancer.place(move)
        val side = (goingTo - dancer.x).let {
            if (abs(it) < .1) {
                0
            } else if (it > 0) {
                1
            } else {
                -1
            }
        }
        streak = if (beat.caught) 0 else streak + 1
        // Which of the three ways to do it: chosen by the run, so a replay looks the same.
        val kind = way ?: (((show.seed ushr 3) + beat.index * 7 + beat.index / 3) and 0x7fffffff)
        dancer.leap(beat.from, move, beat.caught, rules.travelMs / 1000.0, kind, show = streak > 0 && streak % 5 == 0)
        if (live) sound.leap(goingTo / 2)
        pointAt(lightX, .085)
        spotPower.jump(1.2)
        spotPower.target = 1.0
        if (live) sound.lightOn(lightX / 2)

        val expected = (lightX - Dancer.place(beat.from)).let {
            if (abs(it) < .1) {
                0
            } else if (it > 0) {
                1
            } else {
                -1
            }
        }
        val ghost = Ghost(arrivals.getValue(expected), lightX, power = 0.0)
        if (beat.caught) {
            copies += Copy(ghost, null, .42)
            after(rules.travelMs / 1000.0 - .03) {
                flash = .10
                spotPower.value = 1.7
                shake = 1.0
                if (live) sound.caught(lightX)
                hurt()
            }
        } else {
            val seed = beat.index * 31 + show.seed % 1000
            val (corners, order) = Pencil.scribble(lightX, seed)
            copies += Copy(ghost, Strike(renderer.strikeShape(corners, order)), .62)
            if (live) after(.12) { sound.strike(lightX / 2) }
            if (live && scene == Scene.PLAY) {
                phones.target = (phones.target + .055).coerceAtMost(.95)
                cheer.target = (cheer.target + .09).coerceAtMost(1.0)
            }
        }
        after(rules.travelMs / 1000.0, whatever = true) {
            if (live) sound.land(goingTo / 2)
            shake = maxOf(shake, .35)
            look.puffX = goingTo
            puffAge = 0.0
            look.puffPower = if (side == 0) .7 else 1.0
            tapes[move.ordinal] = maxOf(tapes[move.ordinal], .7)
        }
        if (live && beat.act == Act.ONE) {
            after(.165, whatever = true) { trail += renderer.snapshot(dancer.joints, coat, mane, dancer.x) to beat }
        }
        if (side != 0) look.wind = side * .3
    }

    private fun hurt() {
        lens.value -= 4.0
        if (scene == Scene.PLAY) {
            phones.target *= .30
            cheer.target *= .3
        }
    }

    private fun pointAt(x: Double, seconds: Double) {
        spotFrom = spotX()
        spotTo = x
        spotAge = 0.0
        spotTakes = seconds
    }

    private fun spotX(): Double {
        val t = clamp01(spotAge / spotTakes)
        val over = 1 + 2.2 * (t - 1).pow(3) + 1.2 * (t - 1).pow(2)
        return mix(spotFrom, spotTo, if (t >= 1) 1.0 else over)
    }

    // ---------------------------------------------------------------- the house plays to itself

    private fun playDemo(dt: Double) {
        val presses = demo ?: leader?.let { Take.decode(it.take)?.presses }?.takeIf { it.size > 8 } ?: emptyList()
        if (demo == null) {
            demo = presses
            demoTold = 0
            clock = 0.0
            demoNext = .9
            val best = leader
            show = Show(if (best != null && presses.isNotEmpty()) Take.decode(best.take)!!.seed else (time * 977).toInt() + 3, rules)
            dancer.stand(Mark.MIDDLE)
        }
        clock += dt * 1000
        if (presses.isNotEmpty()) {
            // The best run of the day again, exactly as it was played, with its waits.
            fun until(time: Int) {
                show.advance(time).forEach { perform(it, live = false) }
                if (show.phase == Phase.INTERVAL) {
                    clock = maxOf(clock, rules.actTwoStartsAt.toDouble())
                    show.raiseCurtain()
                }
            }
            // Each press at its own moment first, and only then the time since the last picture.
            while (demoTold < presses.size && presses[demoTold].at <= clock) {
                val press = presses[demoTold++]
                if (press.at >= rules.actTwoStartsAt && show.phase == Phase.ACT_ONE) until(rules.actTwoStartsAt)
                show.press(press.mark, press.at).forEach { perform(it, live = false) }
            }
            until(clock.toInt())
            if (demoTold >= presses.size && !show.running && clock > (presses.last().at + 2500)) demo = null
            return
        }
        demoNext -= dt
        if (demoNext > 0) return
        demoNext = .95 + .8 * dice.nextDouble()
        if (!show.running) {
            demo = null
            return
        }
        val at = maxOf(show.cue.opensAt, show.now)
        val away = Mark.entries.filter { it != show.cue.light }
        show.press(if (dice.nextDouble() < .82) away[dice.nextInt(away.size)] else show.cue.light, at).forEach { perform(it, live = false) }
    }

    // ---------------------------------------------------------------- every picture

    fun update(seconds: Double) {
        val dt = seconds.coerceAtMost(.1)
        time += dt
        sceneTime += dt
        val ready = later.filter { it.at <= sceneTime }
        later.removeAll(ready)
        for (one in ready) one.run()

        if (scene == Scene.LAST_PAGE) {
            // The page covers the stage. Only the drummer has anything left to do.
            sound.update()
            return
        }
        when (scene) {
            Scene.HOUSE -> {
                val before = title
                title += dt
                if (before < 1.6 && title > .9) drawTitle()
                playDemo(dt)
            }
            Scene.PLAY -> play(dt)
            else -> Unit
        }
        moveLight(dt)
        moveCopies(dt)
        dancer.light = spotX()
        dancer.tempo = if (scene == Scene.HOUSE) 88.0 else sound.tempo
        dancer.nerves = if (searching) clamp01((clock - show.cue.opensAt) / (show.cue.closesAt - show.cue.opensAt).toDouble()).pow(2) else 0.0
        dancer.update(dt)
        coat.step(dancer.joints, dt)
        mane.step(dancer.joints, dt)
        leaveTraces(dt)
        look.feet = dancer.joints.feet
        moveCamera(dt)
        sound.heat = cheer.value
        sound.update()
    }

    private fun moveLight(dt: Double) {
        spotAge += dt
        val since = time - struckAt
        if (scene == Scene.PLAY) {
            val cue = show.cue
            val waited = clamp01((clock - cue.opensAt) / (cue.closesAt - cue.opensAt).toDouble())
            if (!searching && clock >= cue.opensAt && since > .30) {
                searching = true
                spotFrom = spotX()
                spotTo = spotFrom
                spotAge = 9.0
            }
            if (searching) {
                // The light looks about between moves, and closes in on a player who waits.
                val wander = sin(time * 2.1 + 1.3 * sin(time * .9)) * 3.1
                val near = waited.pow(2.6)
                val aim = mix(wander, dancer.x, smooth(near * 1.1))
                spotTo += (aim - spotTo) * approach(5.0 + 12 * near, dt)
                spotFrom = spotTo
                spotPower.target = .16 + .55 * near
                spotWidth.target = .80 + .15 * near
            } else {
                spotWidth.target = 1.0
            }
            look.ringX = dancer.x
            look.ringRadius = mix(1.35, .30, smooth(waited))
            look.ringPower = if (clock >= cue.opensAt) (waited - .22).coerceAtLeast(0.0) * 1.5 else 0.0
        } else {
            look.ringPower = 0.0
        }
        for (glide in listOf(spotPower, spotWidth, phones, cheer, roof, cool, words, lens, eyeX, eyeY, eyeZ, lookX, lookY, aura, front, veil)) glide.update(dt)
        look.aura = aura.value
        look.front = front.value
        look.veil = veil.value
        look.spotAim = Vec3(spotX(), .95, 0.0)
        look.spotPower = spotPower.value
        look.spotSpread = .0285 * spotWidth.value
        look.cool = cool.value * (1 - .45 * clamp01(1 - abs(spotX() - dancer.x) / 1.1) * clamp01(spotPower.value))
        look.phones = phones.value
        look.cheer = cheer.value
        look.words = words.value
        look.wordReach = .42 + .10 * sin(time * .7)
        flash *= 1 - approach(11.0, dt)
        // The light surges; the dark stays dark.
        look.exposure = 1 + flash * 5
        look.flash = (spotWidth.value - 1).coerceAtLeast(0.0).pow(2) * .09
        look.wind *= 1 - approach(1.2, dt)
        for (i in tapes.indices) {
            tapes[i] *= 1 - approach(4.5, dt)
            look.tape[i] = .055 + tapes[i] * .85
        }
        look.beams.forEachIndexed { i, beam ->
            val phase = i * 1.05
            val swing = sin(time * (.42 + .05 * i) + phase)
            val x = Arena.LAMPS[i].x * .55 + swing * 3.4
            beam.aim = Vec3(x, 0.0, -1.0 + 2.2 * sin(time * .31 + phase * 2))
            beam.spread = .050
            // In act two the roof beats with the drums.
            val beat = if (sound.tempo > 0) (1 - (time * sound.tempo / 60 + i * .5) % 1.0).pow(2) * (.10 + .30 * cheer.value) else 0.0
            beam.power = roof.value * (.65 + .35 * sin(time * .9 + phase * 3)) + beat
        }
    }

    /** Photographs the leap every few hundredths of a second, and lets the pictures fade. */
    private fun leaveTraces(dt: Double) {
        puffAge += dt
        look.puffAge = puffAge
        plateDue -= dt
        for (i in 0 until PLATES) plateAge[i] += dt
        if (dancer.leaping && plateDue <= 0) {
            plateDue = PLATE_EVERY
            plate = (plate + 1) % PLATES
            renderer.retake(plates[plate], dancer.joints, coat, mane, dancer.x)
            plateAge[plate] = 0.0
        }
        for (i in 0 until PLATES) {
            val fade = 1 - plateAge[i] / PLATE_LASTS
            if (fade > 0 && plateAge[i] > .012) {
                look.ghosts += Ghost(plates[i], plates[i].x, -.05, tint = Vec3(.40, .52, .74), power = fade * fade * .30, solid = false)
            }
        }
    }

    private fun moveCopies(dt: Double) {
        look.ghosts.clear()
        look.strikes.clear()
        val over = mutableListOf<Copy>()
        for (copy in copies) {
            copy.age += dt
            val leaving = copy.age - copy.stays
            val ghost = copy.ghost
            if (leaving > .6) {
                over += copy
                continue
            }
            if (copy.stays < 9) ghost.power = clamp01(copy.age / .07) * .95
            ghost.gone = clamp01(leaving / .55)
            copy.strike?.let {
                it.drawn = clamp01((copy.age - .10) / .17)
                it.fade = 1 - clamp01((leaving - .12) / .35)
                look.strikes += it
            }
            look.ghosts += ghost
        }
        for (copy in over) {
            copies -= copy
            copy.strike?.shape?.free()
        }
    }

    /** Keeps both outer marks in the picture on a narrow screen. */
    private fun wideEnough(degrees: Double): Double {
        val needed = 2 * atan(tan(radians(24.0)) / aspect()) * 180 / PI
        return maxOf(degrees, needed)
    }

    /** A fixed camera for close-ups, instead of the one that follows the show. */
    var closeUp: Triple<Vec3, Vec3, Double>? = null

    private fun moveCamera(dt: Double) {
        shake *= 1 - approach(9.0, dt)
        eyeX.target = when (scene) {
            Scene.HOUSE -> 1.1 * sin(time * .16)
            Scene.INTERVAL -> 1.3 * smooth(sceneTime / 5) - .6
            Scene.CURTAIN -> dancer.x * .62
            else -> dancer.x * .16
        }
        lookX.target = when (scene) {
            Scene.PLAY -> dancer.x * .20
            Scene.CURTAIN -> dancer.x * .74
            else -> 0.0
        }
        lens.target = when (scene) {
            Scene.INTERVAL -> 38.0
            Scene.CURTAIN -> 34.0
            else -> 40.0
        }
        val tremble = shake * .018
        look.eye = Vec3(
            eyeX.value + sin(time * .9) * .012 + sin(time * 61) * tremble,
            eyeY.value + sin(time * .7 + 1) * .010 - shake * .025 + sin(time * 53) * tremble,
            eyeZ.value,
        )
        look.target = Vec3(lookX.value, lookY.value - shake * .02, 0.0)
        look.lens = wideEnough(lens.value)
        look.roll = sin(time * .33) * .004 + sin(time * 47) * shake * .003
        closeUp?.let { (eye, target, degrees) ->
            look.eye = eye + Vec3(dancer.x, 0.0, 0.0)
            look.target = target + Vec3(dancer.x, 0.0, 0.0)
            look.lens = degrees
        }
    }

    fun draw(detail: Detail) {
        dress.coat.update(coat.vertices)
        dress.mane.update(mane.vertices)
        look.ribbon = 1.0
        renderer.draw(look, dancer.joints, dress, time, detail)
    }

    private companion object {
        const val PLATES = 7

        /** How wide the leaps of act one hang across the stage, in metres. */
        const val WIDEST = 5.9
        const val PLATE_EVERY = .034
        const val PLATE_LASTS = .26
    }
}
