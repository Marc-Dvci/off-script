# Brief for Junie, session 3

Build one new module: the day in numbers, for the events team. Read .junie/AGENTS.md first, then Board.kt, Script.kt (describe), Habit.kt and
LedgerTest.kt in core.

At the end of an event the organisers want to know what happened at the booth. Create core/src/commonMain/kotlin/offscript/core/DayReport.kt:

    data class DayReport(
        val players: Int,            // signed runs on that day
        val moves: Int,              // all their moves together
        val written: Int,            // how many of those the machine wrote
        val luck: Int,               // how many luck would have written: a third of the moves, rounded to the nearest
        val hours: List<Hour>,       // one for each hour from the first run to the last, empty hours included
        val hardest: Credit?,        // the run with the smallest share of written moves
        val easiest: Credit?,        // the run with the largest share
        val habits: List<HabitCount>, // the most common first, at most three
        val unread: Int,             // players the machine found no habit for
        val contacts: Int,           // players who left one
    )
    data class Hour(val hour: Int, val players: Int)          // hour 0 to 23
    data class HabitCount(val habit: String, val players: Int)

    fun Board.report(day: String, hourOf: (Long) -> Int): DayReport
    fun DayReport.sentences(): List<String>

Rules:
- `hourOf` turns Credit.at into the local hour. The core knows no time zone. An event may run past midnight, but Credit.day already says which day a run
  belongs to, and hours are counted within that day only.
- A run with no moves counts as a player and is never the hardest or the easiest.
- Equal shares: the run with more moves wins, then the earlier one.
- Credit.habit is a sentence such as "After LEFT, you go RIGHT. 7 times out of 9." For the count, only the part before the numbers matters:
  "After LEFT, you go RIGHT". "No habit found. The machine has nothing on you." goes to `unread`. Equal counts: alphabetical order.
- `sentences` gives plain English for the staff desk, one fact each, in this order: players and the busiest hour ("47 players. The busiest hour was 14:00 to
  15:00, with 12."), the machine against luck ("The machine wrote 1,204 of 2,731 moves. Luck would write 910."), hardest and easiest to read by name and
  share in whole percent, the most common habit with its count, the players without a habit, the contacts. Leave out a sentence that has nothing to say.
  One player is "1 player". An empty day gives the single sentence "Nobody has signed yet." Thousands have a comma.
- Nothing in the report or the sentences may contain a contact, only how many there are.

Write core/src/commonTest/kotlin/offscript/core/DayReportTest.kt: an example test for each rule, names that read as specifications, and one property test
over random boards from a fixed seed (Dice) that checks the totals against a slow, separate way of counting written in the test.

Do not change any existing file and do not add a dependency. Run ./gradlew format and ./gradlew :core:jvmTest :core:jsNodeTest. Then plant four small bugs, one
at a time (an empty hour is left out; the count of a habit includes its numbers; luck rounds down; the easiest ignores the number of moves in a tie), confirm
that a test fails for each, and restore the code.

Finish with a short summary: what you built, the tests, the result for each planted bug, and anything in the rules that was unclear.

# Junie's answer

As written at the end of the session. Line numbers are those of the code it was given.

Built the daily report and privacy-safe staff summaries.

#### Changes
- Added deterministic aggregation and cross-platform tests.
- Removed contacts from returned credits.

#### Verification
- Format and full Gradle check passed, including JVM and JavaScript tests.
- Tests caught all four planted bugs: empty hours, habit grouping, luck rounding and easiest-run ties.

#### Notes
- The brief leaves busiest-hour ties and midnight display unspecified; ties choose the earliest hour, and the final hour ends at 24:00.
