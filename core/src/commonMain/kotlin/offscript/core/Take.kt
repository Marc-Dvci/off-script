package offscript.core

/**
 * A run written down: the seed, and every move with its time. It is all the booth needs to check a score, to show the best run of
 * the day again on the stage, or to print the script.
 */
data class Take(val seed: Int, val presses: List<Press>) {
    fun encode(): String {
        val out = StringBuilder(VERSION).append(seed.toUInt().toString(RADIX)).append(SEPARATOR)
        var last = 0
        for (press in presses) {
            out.append(SYMBOLS[press.mark.ordinal]).append((press.at - last).toString(RADIX))
            last = press.at
        }
        return out.toString()
    }

    /** Plays the run again from the start, to the curtain. */
    fun replay(rules: Rules = Rules()): Show {
        val show = Show(seed, rules)
        for (press in presses) {
            if (press.at >= rules.actTwoStartsAt) startActTwo(show)
            show.press(press.mark, press.at)
        }
        startActTwo(show)
        while (show.running) show.advance(show.now + LONG_ENOUGH)
        return show
    }

    private fun startActTwo(show: Show) {
        if (show.phase == Phase.ACT_ONE) show.advance(show.rules.actTwoStartsAt)
        if (show.phase == Phase.INTERVAL) show.raiseCurtain()
    }

    companion object {
        private const val VERSION = "1"
        private const val RADIX = 36
        private const val SEPARATOR = '.'
        private const val SYMBOLS = "LMR"
        private const val LONG_ENOUGH = 60_000
        private const val MOST_PRESSES = 400

        fun of(show: Show): Take = Take(show.seed, show.presses.toList())

        /** Reads a run back, or returns null when the text is not one. */
        fun decode(text: String): Take? {
            if (!text.startsWith(VERSION)) return null
            val cut = text.indexOf(SEPARATOR)
            if (cut < 0) return null
            val seed = text.substring(VERSION.length, cut).toUIntOrNull(RADIX)?.toInt() ?: return null
            val presses = mutableListOf<Press>()
            var at = 0
            var i = cut + 1
            while (i < text.length) {
                val mark = SYMBOLS.indexOf(text[i])
                if (mark < 0) return null
                var end = i + 1
                while (end < text.length && text[end] !in SYMBOLS) end++
                val gap = text.substring(i + 1, end).toIntOrNull(RADIX) ?: return null
                if (gap < 0 || gap > LONG_ENOUGH || presses.size >= MOST_PRESSES) return null
                at += gap
                presses += Press(Mark.entries[mark], at)
                i = end
            }
            return Take(seed, presses)
        }
    }
}
