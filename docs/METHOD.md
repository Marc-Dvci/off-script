# How the machine reads a player

## Before each move

[`Reader`](../core/src/commonMain/kotlin/offscript/core/Reader.kt) gives each of the three marks a chance. The most likely one goes into the script. [`Show`](../core/src/commonMain/kotlin/offscript/core/Show.kt) then decides where the light will land, and seals both before the player can press a key.

Ten voices have an opinion. Nine are simple observers, and each watches this player for one kind of habit:

| Observer | The habit it looks for |
|---|---|
| Staying put | How often the player repeats a mark |
| Step after step | Going round, or there and back, wherever it started |
| After the light | The step the player takes once the light has landed on them, one mark round, or two |
| Favourite | One mark more than the others |
| After one, two and three moves | What usually follows the last moves |
| Where the light was | Going to, or away from, its last place |
| Echo | The last time the recent moves came in this order, and what followed |

Each observer counts what the player did in each situation. When a situation comes up again, its old counts fade a little, so a player who changes habit is caught up with. The first few times, an observer leans on something simpler: "after three moves" starts from what "after two moves" expects, and "staying put" from how often people do.

The tenth voice is [`Experience`](../core/src/commonMain/kotlin/offscript/core/Experience.kt). It has never seen this player either, but it has seen other people, and it knows how habits tend to go on.

The ten opinions are multiplied together, each raised to a weight. After the move, the weights shift towards the voices that expected it. A wait teaches nothing: the next move is read as if it had not happened. No player is stored, and the next one starts from zero.

## What it knows about people

The experience is a small recurrent network with a memory of 32 numbers. It learned from 192 people in [a published experiment](https://github.com/erik-brockbank/rps-bot-manuscript-public) (Brockbank and Vul, 2024, data under CC0). Each of them played 300 rounds of rock, paper, scissors against a program that was predicting their next throw. That is act two: something is reading you, and you can see where it expected you to be.

Two choices keep it about habits and not about rock, paper and scissors. The three names were shuffled during the training, so nothing could be learned about any one of them. And in the game it answers six times, once for each way of naming the marks, and gives the mean. Left, middle and right are treated alike, and [a test](../core/src/commonTest/kotlin/offscript/core/ReaderTest.kt) checks it.

It needs the nine observers beside it. Someone who goes where the light has just been, six times out of ten, is read 40% of the time by the network alone and about 70% by the ten together, because that is their own habit and not a common one.

[`training/train.py`](../training/train.py) downloads the data and works out every number of the reader in a little over a minute. It writes the network into `ExperienceNumbers.kt` and prints the settings of the nine observers:

```
pip install -r training/requirements.txt
python training/train.py
```

The script holds its own copy of the reader, and a test compares the two to eight decimals.

## When it hides

In act one, a line it gives 40% or more is hidden: the light goes to the mark it finds least likely. Below that, the light follows the line. In act two it always follows the line.

## Points

| Move | Act one | Act two |
|---|---:|---:|
| The machine wrote it | 0 | 0 |
| In the light | 0 | 0 |
| Off script | 100 | 200 |
| Off script and quick | up to 150 | up to 300 |

A player who chooses by luck scores about 6,400. One who goes round in the same order seven times out of ten scores about 1,900. These are the medians of 400 played-out runs each, with 350 milliseconds a move.

## Measured on people

The reader was tested on people it had never met, in another experiment. For [an earlier study](https://www.mdpi.com/2073-4336/12/3/70) (Brockbank and Vul, 2021), strangers were paired and played 300 rounds of rock, paper, scissors against each other. Three choices, an opponent, and a reason to be unpredictable: the same situation as on the stage. Each throw became a mark, and the reader met every player fresh.

| First 45 moves of the 124 players in the study's file, 62 pairs | Written correctly |
|---|---:|
| Real players | 45.9% (95% range 43.8 to 48.1) |
| Real players, last 20 of the 45 | 49.3% |
| The same games, with the moves drawn by lot | 33.6% (32.1 to 35.0) |
| Luck | 33.3% |

None of these 124 had a part in choosing the reader's numbers. To run the test on the study's file:

```
./gradlew :core:readPeople --args=/path/to/file.csv
```

The 192 people it learned from were tested as well, a quarter at a time, each quarter by a reader trained on the other three: 47.9% of their first 50 moves (46.3 to 49.4). `python training/train.py --check` repeats it.

## Telling a player their habit

[`Habit`](../core/src/commonMain/kotlin/offscript/core/Habit.kt) checks 16 possible habits after a run. For each one it works out how often luck alone would give a count that high. Testing 16 at once makes a false alarm more likely, so each has to pass a bar 16 times as strict.

A run depends on its own moves, so that sum alone does not settle it. [A test](../core/src/commonTest/kotlin/offscript/core/HabitTest.kt) also plays out 16,000 runs by players who choose by luck, 4,000 at each of four speeds. Between 16 and 27 in 1,000 were told a habit.

## The same answer everywhere

The booth server plays each run again from its key presses and compares the score. The browser and the JVM may round exponentials differently in the last digit, which is enough to flip a close call. [`Numbers`](../core/src/commonMain/kotlin/offscript/core/Numbers.kt) therefore builds them from plus, times and divide, which never differ. The same tests run on both platforms, and one of them compares every chance of every line of a run bit by bit.
