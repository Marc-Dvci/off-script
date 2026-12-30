# Off Script: a booth game that reads your next move

[![CI](https://github.com/Marc-Dvci/off-script/actions/workflows/ci.yml/badge.svg)](https://github.com/Marc-Dvci/off-script/actions/workflows/ci.yml)
[![Qodana](https://github.com/Marc-Dvci/off-script/actions/workflows/qodana.yml/badge.svg)](https://github.com/Marc-Dvci/off-script/actions/workflows/qodana.yml)
![173 tests](https://img.shields.io/badge/tests-173-101114)
![Rules: 99% of lines covered](https://img.shields.io/badge/rules_covered-99%25-101114)
[![MIT licence](https://img.shields.io/badge/licence-MIT-101114)](LICENSE)

**A 45-second arcade game for the Cloud9 booth. A machine learns your habits and writes your next move before you make it. Go off script.**

**[Play it in the browser](https://marc-dvci.github.io/off-script/?view=both)**: three keys, both screens, nothing to install.

![Both screens of the game. On the dark stage a performer leaps to the left while a spotlight lands on a pale copy of them in the middle, crossed out in red. On the white page beside it, the machine's lines are typed out, and the wrong ones are corrected in red pencil.](docs/both-screens.jpg)

I peaked Grandmaster in League of Legends solo queue as a Nautilus one-trick. If I can read which way you dodge, you are dead when I hit level 2. This game trains the other side of that.

| | |
|---|---|
| Category | 3, Event Mini Game |
| Controls | Three keys, three arcade buttons, a gamepad or a finger |
| Built with | Kotlin Multiplatform 2.5, Junie and Qodana: one set of rules, compiled for the browser and for the booth server |
| Measured | The machine wrote 46% of the moves of 124 people playing rock, paper, scissors, and 49% once it had seen 25 of them. Luck writes 33% |
| Runs | [In a browser](https://marc-dvci.github.io/off-script/), or offline at a booth from one 3 MB file |

[See it](#see-it) · [Run it](#run-it) · [How it reads you](#how-it-reads-you) · [JetBrains tools](#jetbrains-tools) · [At a booth](#at-a-booth) · [Evidence](#evidence)

## For judges

| Criterion | Where to look |
|---|---|
| Technological implementation | One Kotlin core for two platforms ([`core`](core/src/commonMain/kotlin/offscript/core)), a WebGL 2 renderer written for this game ([`Renderer.kt`](stage/src/jsMain/kotlin/offscript/stage/scene/Renderer.kt), [`haze.frag`](stage/src/jsMain/resources/shaders/haze.frag)), a small neural network in common Kotlin that gives both platforms the same bits ([`Experience.kt`](core/src/commonMain/kotlin/offscript/core/Experience.kt)), a server that replays every run ([`booth`](booth/src/main/kotlin/offscript/booth)), and [what Junie did](AI_SHOWCASE.md) |
| Design | A complete loop from title to board in about 70 seconds a player, two screens with two jobs, a page to take home |
| Potential impact | [Set up a booth](docs/BOOTH.md): offline, a clean reset between players, the day's board, a report of the day and an export for the events team |
| Quality of the idea | The light pretends to be bad at its job, and the line knows before the player does ([the twist](#the-twist)) |
| Presentation | [See it](#see-it), or open the game with `?view=both` to watch both screens at once |

## See it

You stand on a dark stage with three marks. Press left, middle or right. The light lands at the same moment, and it must not land on you.

![A few moves of act one. The performer leaps from mark to mark, the light lands on pale copies of them, and the page beside it types and corrects itself.](docs/play.gif)

The other screen faces the line. Before each move, the machine types where you will go and covers the word with a black bar. The bar lifts when you press the key. If the machine was wrong, a red pencil corrects it, and the score so far moves towards the score to beat.

### The twist

Andre Agassi could read Boris Becker's serve from the way Becker stuck out his tongue. He used it sparingly, so that Becker would not find out: he had to ["resist the temptation of reading his serve"](https://www.balls.ie/tennis/watch-andre-agassi-boris-becker-357560) for most of the match.

The machine does the same. In act one, whenever it is sure of your next move, it points the light somewhere else. You feel quick. The line sees "Knew it. Say nothing." in the margin.

Then the light goes out, and every leap you made hangs in the air at once. The ones the machine wrote are bright.

![The interval. All the player's leaps from act one appear together as pale figures under the words: It wrote 13 of your 25 moves.](docs/interval.gif)

In act two it stops pretending and goes first.

![Act two. The machine wrote RIGHT, and the light and a pale copy are already there while the performer is still in the air.](docs/act-two.jpg)

### Your script

When the time is up, the performer turns round for the first time and bows to you.

![The bow. The performer faces the player with open arms, in a white tailcoat with black lapels and a headset, in front of a dark arena full of lit phones.](docs/bow.jpg)

The run ends on your own page: every line, every correction, the score, and a habit if there is one. Sign it with three letters, and print it if you like.

![The last page of a run with its red corrections, the score and the letters being chosen.](docs/sign.gif)

## Run it

The quickest way is [in your browser](https://marc-dvci.github.io/off-script/?view=both), with nothing to install.

[![Open in GitHub Codespaces](https://github.com/codespaces/badge.svg)](https://codespaces.new/Marc-Dvci/off-script?quickstart=1)

Codespaces builds the booth and opens it in your browser. On your own computer, with JDK 17 or newer installed:

```
./gradlew :booth:run
```

On Windows, use `gradlew.bat :booth:run`. The game opens at `http://localhost:8099`. The first build downloads its tools and takes a few minutes.

| Open | To see |
|---|---|
| `/?view=both` | Both screens in one window, the quickest way to understand the game |
| `/` | The player's screen |
| `/?view=page` | The line's screen, for a second monitor |
| `/?view=staff` | The staff desk |

Keys: `←` `↓` `→` or `A` `S` `D` to move, `F` for full screen, `M` for sound.

## How it reads you

The machine starts every run knowing nothing about you. After each move, nine small observers update what they have seen: what you do after LEFT, after two moves in a row, after being caught, the last time this sequence came up, and so on.

It does know something about people. A small network, written in the same common Kotlin, has watched 192 of them play against a program that was predicting them, which is exactly the situation of act two. It has no idea who you are, but it has seen how habits tend to go on.

Each of the ten gives the three marks a chance. The machine multiplies their opinions, and the ones that have been right about you count for more. Text compressors use the same method to guess the next letter. The idea of a machine that plays against human habits goes back to Claude Shannon and David Hagelbarger at Bell Labs in the 1950s.

One reading takes about a twentieth of a millisecond, on the player's own computer. [The method](docs/METHOD.md) has the details and the measurements, and [one script](training/train.py) rebuilds every number of the reader from public data.

Points come only from moves the machine did not write, so being quick helps and being quick in a pattern does not. Act two counts double.

At the end you are told a habit only when luck does not explain it. Over 16,000 runs by players who choose by luck, 16 to 27 in 1,000 were told one.

## How it is built

This is one real move, from the ten voices to the board:

![Diagram. Before move 16 of a run, ten voices give LEFT, MIDDLE and RIGHT a chance. The reader weighs them to 14, 18 and 68%. The show seals the line under a black bar and, because it is sure and still in act one, points the light LEFT. The core is compiled to Kotlin/JS for the stage and to Kotlin/JVM for the booth, which plays the 47 key presses again, reaches the same 4,451 points and writes the run to the disk before it confirms.](docs/architecture.png)

Everything on the stage is original and made in code when the page opens. The performer is sculpted from simple solids and wrapped in a skin of triangles ([`Sculpt.kt`](stage/src/jsMain/kotlin/offscript/stage/body/Sculpt.kt)). The leaps are poses with springs between them ([`Dancer.kt`](stage/src/jsMain/kotlin/offscript/stage/body/Dancer.kt)), and the coat moves like cloth ([`Coat.kt`](stage/src/jsMain/kotlin/offscript/stage/body/Coat.kt)). The light is added up along each line of sight through the haze, with the performer's shadow in it. The drums, the crowd and the applause are worked out from noise and sine waves ([`Sound.kt`](stage/src/jsMain/kotlin/offscript/stage/sound/Sound.kt)).

## JetBrains tools

| Tool | What it does here |
|---|---|
| Junie | Reviewed the rules, the server and the stage, wrote the property tests, built the report of the day, and planted fifteen bugs to check that the tests catch them. [The record](AI_SHOWCASE.md) has every brief and every answer |
| Kotlin Multiplatform | The rules exist once. The browser plays a run, the server plays it again, and both get the same score to the last bit |
| Kotlin/JS | The whole game in the browser: renderer, animation, cloth, sound, pages |
| Kotlin/JVM | The booth server, on the JDK alone |
| kotlinx.serialization | Every message between the screens and every line on the disk is a typed Kotlin object |
| Kover | Coverage of the rules, with a floor that fails the build |
| Qodana | JetBrains' inspections on every push |

## At a booth

One file runs the booth: `java -jar off-script-booth.jar`. It needs no network and no installation beyond Java.

- **The line stays involved.** People read the machine's mind on their own screen, and learn where it expected the player only once the move is made.
- **It resets by itself.** A player who walks away gives the stage back in a few seconds.
- **The board survives a pulled plug.** Each run is on the disk before the server confirms it.
- **Nobody can type in a score.** The server plays every run again from its key presses and refuses one that does not add up.
- **A pro can be the one to beat.** Staff pick any run, and the stage performs it again between players, move for move.
- **The events team sees how the day went.** The staff desk counts players hour by hour, names the hardest and the easiest to read, and gives everything as a spreadsheet. An optional last step asks players for an email.

[Set up a booth](docs/BOOTH.md) walks through it.

## Evidence

| Claim | Measured or tested by |
|---|---|
| It writes 45.9% of the moves of people it never met (95% range 43.8 to 48.1), against 33.6% when the same moves are drawn by lot | [`People.kt`](core/src/jvmTest/kotlin/offscript/core/People.kt), [method](docs/METHOD.md) |
| Left, middle and right are treated alike, and the game reads a player exactly as the training did | [`ReaderTest`](core/src/commonTest/kotlin/offscript/core/ReaderTest.kt) `the_three_marks_are_treated_alike`, `the_game_reads_a_player_as_the_training_did`, [`ExperienceTest`](core/src/commonTest/kotlin/offscript/core/ExperienceTest.kt) |
| The line's screen never says what a covered word is | [`ScriptTest`](core/src/commonTest/kotlin/offscript/core/ScriptTest.kt) `a_sealed_line_never_says_where`, [`page.spec.ts`](e2e/page.spec.ts) `the bar is as wide for every mark`, `a wait does not tell the other screen what the machine expected` |
| The machine writes before you move | [`ShowTest`](core/src/commonTest/kotlin/offscript/core/ShowTest.kt) `what_the_machine_wrote_does_not_depend_on_the_move_that_follows` |
| Browser and server agree to the last bit | [`ReaderTest`](core/src/commonTest/kotlin/offscript/core/ReaderTest.kt) `the_same_run_gives_the_same_numbers_on_every_platform`, run on both |
| A made-up score is refused | [`ServerTest`](booth/src/test/kotlin/offscript/booth/ServerTest.kt) `a_made_up_score_is_refused` |
| The board survives a hard stop | [`JournalTest`](booth/src/test/kotlin/offscript/booth/JournalTest.kt) `the_board_is_there_after_the_program_was_killed` |
| A run signed while the server is away still reaches the board | [`booth.spec.ts`](e2e/booth.spec.ts) `a run signed while the server is away reaches the board, even if the window is closed first` |
| A name or an email that staff removed never comes back | [`LedgerTest`](core/src/commonTest/kotlin/offscript/core/LedgerTest.kt) `a_run_that_staff_removed_stays_away_when_it_arrives_again`, `a_contact_left_before_staff_forgot_them_all_is_not_kept_when_it_arrives_later` |
| Nothing of one player is left for the next | [`game.spec.ts`](e2e/game.spec.ts) |
| A luck player is almost never told a habit | [`HabitTest`](core/src/commonTest/kotlin/offscript/core/HabitTest.kt) `a_player_who_chooses_by_luck_is_almost_never_accused` |
| It keeps going: 88 runs in a row with nobody at the keys, the page's memory steady under 6 MB | [`soak.mjs`](e2e/soak.mjs) |
| It opens without a network after the first visit | [`game.spec.ts`](e2e/game.spec.ts) |
| It stays fluid on a small computer: 60 pictures a second through a whole run at 1080p, on a graphics chip with two compute units | [`Pace.kt`](stage/src/jsMain/kotlin/offscript/stage/scene/Pace.kt), [`game.spec.ts`](e2e/game.spec.ts) `a computer that cannot keep up gets fewer pixels, soon, and more of them when it can` |

173 tests: 108 on the rules, each run on the JVM and in JavaScript, 26 on the booth server, and 39 in a browser with real key presses. Eight of the tests on the rules play 2,000 random runs each. The rules have 99% of their lines and 89% of their branches covered.

```
./gradlew check                                   # style, rules on both platforms, coverage floor, booth server
cd e2e && npm ci && npx playwright install chromium && npx playwright test   # after ./gradlew :stage:jsBrowserDistribution
```

## Layout

| Folder | Holds |
|---|---|
| [`core`](core) | The reader, the show, the points, the board: common Kotlin, no platform code |
| [`stage`](stage) | The game in the browser |
| [`booth`](booth) | The offline server |
| [`e2e`](e2e) | Browser tests with real key presses |
| [`training`](training) | The script that works out the reader's numbers from public data |
| [`docs`](docs) | The method, the booth guide, the pictures |

## Licence

MIT. The typeface is [Courier Prime](https://quoteunquoteapps.com/courierprime/), under the SIL Open Font License.
