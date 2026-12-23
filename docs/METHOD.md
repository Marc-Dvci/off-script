# How the machine reads a player

## Before each move

[`Reader`](../core/src/commonMain/kotlin/offscript/core/Reader.kt) gives each of the three marks a chance. The most likely one goes into the script. [`Show`](../core/src/commonMain/kotlin/offscript/core/Show.kt) then decides where the light will land, and seals both before the player can press a key.

Nine observers have an opinion:

| Observer | The habit it looks for |
|---|---|
| Favourite | One mark more than the others |
| After one, two and three moves | What usually follows the last moves |
| Step after step | Going round, or there and back, wherever it started |
| After the light | The step the player takes once the light has landed on them, one mark round, or two |
| Where the light was | Going to, or away from, its last place |
| Echo | The last time the recent moves came in this order, and what followed |
| Most people | Repeating a mark less often than luck would. It speaks from the second move, when the others still know nothing |

Each observer counts what the player did in each situation. When a situation comes up again, its old counts fade a little, so a player who changes habit is caught up with. The opinions are multiplied together, each raised to a weight. After the move, the weights shift towards the observers that expected it. No player is stored and nothing is trained in advance: the next player starts from zero.

## When it hides

In act one, a line it gives 42% or more is hidden: the light goes to the mark it finds least likely. Below that, the light follows the line. In act two it always follows the line.

## Points

| Move | Act one | Act two |
|---|---:|---:|
| The machine wrote it | 0 | 0 |
| In the light | 0 | 0 |
| Off script | 100 | 200 |
| Off script and quick | up to 150 | up to 300 |

A player who chooses by luck scores about 6,100. One who goes round in the same order seven times out of ten scores about 2,000. These are the medians of 400 played-out runs each, with 350 milliseconds a move.

## Measured on people

The reader was tested on people playing another game. For [a published study](https://www.mdpi.com/2073-4336/12/3/70) (Brockbank and Vul, 2021), strangers were paired and played 300 rounds of rock, paper, scissors against each other. Three choices, an opponent, and a reason to be unpredictable: the same situation as on the stage. Each throw became a mark, and the reader met every player fresh.

| First 45 moves of the 124 players in the study's file, 62 pairs | Written correctly |
|---|---:|
| Real players | 42.1% (95% range 40.0 to 44.2) |
| Real players, last 20 of the 45 | 45.2% |
| The same games, with the moves drawn by lot | 34.1% (32.7 to 35.6) |
| Luck | 33.3% |

The reader's settings were chosen with played-out habits only, before this test, and the test was run once. To run it on the study's file:

```
./gradlew :core:readPeople --args=/path/to/file.csv
```

## Telling a player their habit

[`Habit`](../core/src/commonMain/kotlin/offscript/core/Habit.kt) checks 16 possible habits after a run. For each one it works out how often luck alone would give a count that high. Testing 16 at once makes a false alarm more likely, so each has to pass a bar 16 times as strict.

A run depends on its own moves, so that sum alone does not settle it. [A test](../core/src/commonTest/kotlin/offscript/core/HabitTest.kt) also plays out 16,000 runs by players who choose by luck, 4,000 at each of four speeds. Between 18 and 30 in 1,000 were told a habit.

## The same answer everywhere

The booth server plays each run again from its key presses and compares the score. The browser and the JVM may round exponentials differently in the last digit, which is enough to flip a close call. [`Numbers`](../core/src/commonMain/kotlin/offscript/core/Numbers.kt) therefore builds them from plus, times and divide, which never differ. The same tests run on both platforms, and one of them compares every chance of every line of a run bit by bit.
