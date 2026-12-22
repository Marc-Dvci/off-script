package offscript.booth

import offscript.core.Credit
import offscript.core.Mark
import offscript.core.Phase
import offscript.core.Script
import offscript.core.Show
import offscript.core.Summary
import offscript.core.Take

/** Honest runs for the tests, played through the real rules. */
object Runs {
    fun credit(name: String, seed: Int, contact: String? = null): Credit {
        val show = Show(seed)
        while (show.phase != Phase.CURTAIN) {
            if (show.phase == Phase.INTERVAL) show.raiseCurtain()
            show.press(Mark.entries[(show.beats.size * seed + show.beats.size / 3) % 3], show.cue.opensAt + 260)
        }
        val sum = Summary.of(show.beats)
        val habit = Script.describe(sum.habit)
        return Credit("$name-$seed", name, sum.score, sum.moves, sum.written, habit, "2027-03-09", seed.toLong(), Take.of(show).encode(), contact)
    }
}
