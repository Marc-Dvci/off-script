package offscript.core

/** Players made of one habit each, to check that the reader finds it. */
typealias Player = (moves: List<Mark>, lights: List<Mark>, dice: Dice) -> Mark

object Players {
    val luck: Player = { _, _, dice -> Mark.entries[dice.nextInt(3)] }

    fun mostly(share: Double, habit: Player): Player =
        { moves, lights, dice -> if (dice.nextDouble() < share) habit(moves, lights, dice) else luck(moves, lights, dice) }

    val neverStays: Player = { moves, _, dice ->
        if (moves.isEmpty()) luck(moves, moves, dice) else moves.last().shifted(1 + dice.nextInt(2))
    }
    val goesRound: Player = { moves, _, _ -> moves.lastOrNull()?.shifted(1) ?: Mark.LEFT }
    val thereAndBack: Player = { moves, _, _ -> if (moves.lastOrNull() == Mark.LEFT) Mark.RIGHT else Mark.LEFT }
    val followsLight: Player = { _, lights, dice -> lights.lastOrNull() ?: Mark.entries[dice.nextInt(3)] }
    val fourInARow: Player = { moves, _, _ -> listOf(Mark.LEFT, Mark.LEFT, Mark.RIGHT, Mark.MIDDLE)[moves.size % 4] }

    /** Plays a whole run, answering [quickness] milliseconds after each line is written. */
    fun play(player: Player, seed: Int, quickness: Int = 350, rules: Rules = Rules()): Show {
        val show = Show(seed, rules)
        val dice = Dice(seed * 7919 + 13)
        while (show.phase != Phase.CURTAIN) {
            if (show.phase == Phase.INTERVAL) show.raiseCurtain()
            val moves = show.beats.mapNotNull { it.move }
            val lights = show.beats.filter { it.move != null }.map { it.light }
            show.press(player(moves, lights, dice), show.cue.opensAt + quickness)
        }
        return show
    }
}
