package offscript.core

import kotlin.test.Test

class Lab {
    @Test
    fun table() {
        val all = listOf(
            "luck" to Players.luck,
            "never stays" to Players.neverStays,
            "round .7" to Players.mostly(.7, Players.goesRound),
            "back .7" to Players.mostly(.7, Players.thereAndBack),
            "light .6" to Players.mostly(.6, Players.followsLight),
            "four .8" to Players.mostly(.8, Players.fourInARow),
        )
        for ((name, player) in all) {
            var one = 0; var oneN = 0; var caught1 = 0; var two = 0; var twoN = 0; var hid = 0; var score = 0; var habit = 0
            val n = 400
            val scores = mutableListOf<Int>()
            for (seed in 1..n) {
                val show = Players.play(player, seed)
                val (a, b) = show.beats.partition { it.act == Act.ONE }
                one += a.count { it.written }; oneN += a.size; caught1 += a.count { it.caught }; hid += a.count { it.letGo }
                two += b.count { it.written }; twoN += b.size
                scores += show.score
                if (Habit.strongest(show.beats) != null) habit++
            }
            scores.sort()
            fun pc(x: Int, y: Int) = (100.0 * x / y).toInt()
            println("$name: act1 read ${pc(one, oneN)}% caught ${pc(caught1, oneN)}% letgo ${pc(hid, oneN)}% of ${oneN / n}; act2 read ${pc(two, twoN)}% of ${twoN / n}; score ${scores[40]} ${scores[200]} ${scores[360]}; habit ${pc(habit, n)}%")
        }
    }
}
