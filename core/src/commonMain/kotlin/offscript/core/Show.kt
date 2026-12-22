package offscript.core

import kotlinx.serialization.Serializable

/** The line the machine has written before the player moves, and where it will point the light. */
data class Cue(
    val index: Int,
    val act: Act,
    val opensAt: Int,
    val closesAt: Int,
    val read: Mark,
    val confidence: Double,
    val light: Mark,
) {
    /** True when the machine points the light away from its own prediction, to hide what it knows. */
    val hidden: Boolean get() = read != light
}

/** One finished move, or a wait when [move] is null. */
@Serializable
data class Beat(
    val index: Int,
    val act: Act,
    val opensAt: Int,
    val at: Int,
    val from: Mark,
    val move: Mark?,
    val read: Mark,
    val light: Mark,
    val points: Int,
) {
    val waited: Boolean get() = move == null

    /** The machine wrote this move before it happened. */
    val written: Boolean get() = move == read
    val offScript: Boolean get() = move != null && move != read
    val caught: Boolean get() = move == null || move == light

    /** The machine knew, and pointed the light elsewhere. */
    val letGo: Boolean get() = written && !caught
}

/** One move as it was made: the mark, and the time on the show's clock. */
data class Press(val mark: Mark, val at: Int)

/**
 * One run, from the first step to the curtain. It has no clock of its own: the caller passes the time, so a run can be
 * played in the browser, replayed on the server and tried in a test with the same result.
 */
class Show(val seed: Int, val rules: Rules = Rules()) {
    private val reader = Reader()
    private val dice = Dice(seed)
    private val finished = mutableListOf<Beat>()
    private val accepted = mutableListOf<Press>()
    private var queued: Mark? = null
    private var waits = 0

    var phase: Phase = Phase.ACT_ONE
        private set
    var standingOn: Mark = Mark.MIDDLE
        private set
    var now: Int = 0
        private set
    var cue: Cue = write(Act.ONE, opensAt = 0)
        private set

    val beats: List<Beat> get() = finished
    val presses: List<Press> get() = accepted
    val running: Boolean get() = phase == Phase.ACT_ONE || phase == Phase.ACT_TWO

    /** Milliseconds left in the act. */
    val left: Int get() = (actEnd() - now).coerceAtLeast(0)
    val score: Int get() = finished.sumOf { it.points }

    /** The player presses a key. A press during a leap is kept and used on landing; the last one wins. */
    fun press(mark: Mark, at: Int): List<Beat> {
        // A key cannot be pressed before now, whatever the caller says.
        val time = maxOf(at, now)
        val before = advance(time)
        if (!running) return before
        if (time < cue.opensAt) {
            queued = mark
            return before
        }
        return before + finish(mark, time)
    }

    /** Moves the clock on, and returns every beat that ended by then. */
    fun advance(to: Int): List<Beat> {
        val ended = mutableListOf<Beat>()
        while (running && to >= now) {
            if (cue.opensAt >= actEnd()) {
                if (to < actEnd()) break
                closeAct()
                break
            }
            val waiting = queued
            if (waiting != null && to >= cue.opensAt) {
                queued = null
                ended += finish(waiting, cue.opensAt)
                continue
            }
            if (cue.closesAt <= to) {
                ended += finish(null, cue.closesAt)
                continue
            }
            break
        }
        if (running) now = maxOf(now, to)
        return ended
    }

    /** Ends the interval: the clock restarts at the beginning of act two. */
    fun raiseCurtain() {
        check(phase == Phase.INTERVAL) { "The interval is over or has not begun: $phase" }
        phase = Phase.ACT_TWO
        now = rules.actTwoStartsAt
        queued = null
        cue = write(Act.TWO, now)
    }

    private fun finish(mark: Mark?, at: Int): Beat {
        val sealed = cue
        val beat = Beat(
            index = sealed.index,
            act = sealed.act,
            opensAt = sealed.opensAt,
            at = at,
            from = standingOn,
            move = mark,
            read = sealed.read,
            light = if (mark == null) standingOn else sealed.light,
            points = points(sealed, mark, at),
        )
        finished += beat
        now = maxOf(now, at)
        if (mark == null) {
            waits++
        } else {
            waits = 0
            accepted += Press(mark, at)
            reader.observe(mark, sealed.light)
            standingOn = mark
        }
        if (waits >= rules.waitsToLeave) {
            phase = Phase.LEFT
            return beat
        }
        val next = at + rules.travelMs + if (beat.caught) rules.caughtMs else 0
        cue = write(sealed.act, next)
        return beat
    }

    private fun points(sealed: Cue, mark: Mark?, at: Int): Int {
        if (mark == null || mark == sealed.read || mark == sealed.light) return 0
        val quick = (rules.fastestBonus - (at - sealed.opensAt) / 20).coerceAtLeast(0)
        return (rules.points + quick) * if (sealed.act == Act.TWO) rules.actTwoFactor else 1
    }

    private fun write(act: Act, opensAt: Int): Cue {
        val reading = reader.read()
        val hide = act == Act.ONE && reading.confidence >= rules.hideAbove
        val opening = reader.seen == 0
        val read = if (opening) Mark.entries[dice.nextInt(Mark.SIZE)] else reading.top
        return Cue(
            index = finished.size,
            act = act,
            opensAt = opensAt,
            closesAt = opensAt + patience(act, opensAt),
            read = read,
            confidence = reading.confidence,
            light = if (hide) reading.least else read,
        )
    }

    private fun patience(act: Act, at: Int): Int {
        val range = if (act == Act.ONE) rules.patienceOneMs else rules.patienceTwoMs
        val start = if (act == Act.ONE) 0 else rules.actTwoStartsAt
        val length = if (act == Act.ONE) rules.actOneMs else rules.actTwoMs
        val done = (at - start).coerceIn(0, length)
        return range.last - (range.last - range.first) * done / length
    }

    private fun actEnd(): Int = if (phase == Phase.ACT_ONE) rules.actOneMs else rules.endsAt

    private fun closeAct() {
        now = actEnd()
        queued = null
        phase = if (phase == Phase.ACT_ONE) Phase.INTERVAL else Phase.CURTAIN
    }
}
