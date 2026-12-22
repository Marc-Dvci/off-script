# Brief for Junie, session 2

Write property tests for the rules of this game. Read .junie/AGENTS.md first, then core/src/commonMain/kotlin/offscript/core/Show.kt, Take.kt, Ledger.kt,
Board.kt, Habit.kt and the existing tests in core/src/commonTest.

Create core/src/commonTest/kotlin/offscript/core/PropertyTest.kt, without a new dependency. Generate cases with `Dice` from a fixed seed. A case is a random
player: any mark at any time, including several presses during one leap, presses at the exact millisecond an act ends, long waits, and leaving. Run at least
2,000 random runs per property, and keep the whole file under 10 seconds on the JVM.

Properties:
1. A run played live and the same run replayed from `Take.of(show).encode()` have the same beats, score and phase, whenever the run reached the curtain.
2. Advancing the clock in one jump or in many small steps between the presses gives the same beats.
3. Beats never overlap: each opens after the one before it has ended, and none opens after its act has ended.
4. A move the machine wrote, or that ends in the light, scores nothing. Every other move scores between the limits in Rules.
5. The line, its light and its closing time do not depend on the press that answers it.
6. Any text at all given to `Take.decode` returns null or a take that encodes back to the same presses. It never throws.
7. After any random list of orders, the ledger holds only credits that check out, no removed credit comes back, and encoding and decoding it changes nothing.
8. `Board.on` is sorted, and the place of every credit is its position in it.

If a property fails because the code is wrong, keep the failing example as a named test marked with @Ignore and a one-line reason, and do not change the code.

Then plant five small bugs, one at a time (for example: the queue of a press survives the end of an act; a caught move scores; the wait counter is not reset; the
light uses the move; a tie goes to the later player), confirm that a property fails for each, and restore the code. Run ./gradlew format and
./gradlew :core:jvmTest :core:jsNodeTest.

Finish with a short summary: the properties with their run counts, any real bug with the shortest example you found, and the result for each planted bug.

# Junie's answer

The session was stopped just before its closing words. This is what its record shows.

- Eight properties in `PropertyTest.kt`, one for each line of the brief, 2,000 random cases each.
- `format`, `:core:jvmTest` and `:core:jsNodeTest` passed.
- Five bugs planted in the rules, one at a time. Each turned the matching test red, and the code was restored each time:

| Planted bug | Test that failed |
|---|---|
| A move that ends in the light scores | `only_unwritten_moves_outside_the_light_score` |
| The light follows the move | `the_line_light_and_closing_time_are_sealed_before_the_answer` |
| Equal scores go to the later player | `boards_are_sorted_and_places_match_positions` |
| The next line opens during the leap | `beats_do_not_overlap_or_open_after_their_act` |
| A removed player stays on the board | `orders_keep_only_checked_credits_and_round_trip_the_ledger` |
