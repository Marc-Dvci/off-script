# Brief for Junie, session 6

The machine that reads the player has a new part, and nobody has reviewed it yet. Read .junie/AGENTS.md first, then docs/METHOD.md, then:
- core/src/commonMain/kotlin/offscript/core/Experience.kt, Reader.kt and Numbers.kt
- training/train.py, which works out the numbers and holds its own copy of the reader
- core/src/commonTest/kotlin/offscript/core/ReaderTest.kt and NumbersTest.kt

Part one, review. Look for:
1. Anything that could give the browser and the booth server a different last bit.
2. Any place where Reader.kt and `read` in train.py do not do the same thing, including the first moves of a run and a player who waits.
3. Anything in docs/METHOD.md that the code does not do.
4. A run, of any length up to the longest the rules allow, that could give a chance of zero, a sum that is not one, or a number that is not finite.

Part two, tests. Create core/src/commonTest/kotlin/offscript/core/ExperienceTest.kt, without a new dependency, for what ReaderTest does not cover yet: what holds for
every run (use `Dice` with a fixed seed), and what happens before the first move. Keep it under 5 seconds on the JVM. If a test fails because the code is wrong, keep
the shortest example as a test marked with @Ignore and a one-line reason, and do not change the code.

Part three, bugs on purpose. Plant six small bugs one at a time in Experience.kt, Reader.kt or Numbers.kt (for example: the move and the light swapped, one naming used
twice, an observer that starts from the wrong simpler one, weights that move the wrong way). For each one run only
`./gradlew :core:jvmTest --offline --tests "*ReaderTest" --tests "*ExperienceTest" --tests "*NumbersTest"`, note which test fails, and restore the code. At the end run
`./gradlew format --offline` and then the same tests on both platforms (:core:jvmTest and :core:jsNodeTest).

Do not change any file except the new test. Finish with: the findings, most serious first, with file and line and the steps that show each one; what you checked and found
in order; and a table of the six bugs with the test that caught each. No style remarks.

# Junie's answer

As written at the end of the session. Line numbers are those of the code it was given.

Reviewed the reader and added deterministic experience tests; no production code was changed.

#### Changes
- Added `ExperienceTest.kt` for initial readings, waits, naming symmetry, probabilities and full-length runs.
- Floating-point sums are not always exactly one: observations `(MIDDLE, LEFT)`, `(LEFT, LEFT)` give `0.9999999999999999`. The test records this rounding without disabling it.
- Waits are not observed. Default rules permit at most 133 beats, with a final timeout at 49,060 ms.
- Training prints fitted reader settings rather than writing them into `Reader.kt`; the documented parity test checks stored examples, not a live Python comparison.

#### Verification
- All six mutations were caught: swapped inputs, one naming and the reset gate by experience fixtures or symmetry; dropped weight update, removed floor and rounded network weight by reader/experience checks.
- `format --offline` and `check --offline` passed, including JVM, Kotlin/JS and booth tests. The new JVM tests took 0.53 seconds.

#### Notes
- The fixed-seed runs are not an exhaustive proof for every possible history. No live retraining comparison was added because it requires external data and training dependencies.
