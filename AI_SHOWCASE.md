# The first key of the day

A visitor walks up to the booth and presses a key. Off Script froze for 0.6 seconds, on a fast PC, at the only moment when a stranger is
deciding whether the game works.

I hadn't noticed. Junie did, by reading: the first key built every sound in the game before it answered. I measured it, moved the work to the seconds when the title is showing, and the same key now answers in 0.03 seconds.

This page is the record of the JetBrains tools on this project: what I asked for, what came back, and how I checked it.

| Session | Time | Cost | Result |
|---|---:|---:|---|
| [Review of the rules and the server](docs/junie/1-review-of-the-rules-and-the-server.md) | 17.6 min | USD 0.59 | 12 findings |
| [Property tests](docs/junie/2-property-tests.md) | 5.2 min | USD 0.21 | 8 properties of 2,000 random runs each, 5 of 5 planted bugs caught |
| [The day in numbers](docs/junie/3-the-day-in-numbers.md) | 22.7 min | USD 0.30 | A new module with its tests, 4 of 4 planted bugs caught |
| [Review of the stage](docs/junie/4-review-of-the-stage.md) | 18.4 min | USD 0.58 | 12 findings |
| [A second look](docs/junie/5-second-look.md) | 19.2 min | USD 0.83 | The 24 findings checked again, 8 new problems in the fixes |
| [The new reader](docs/junie/6-the-new-reader.md) | 11.9 min | USD 0.45 | A review, tests for the network, 6 of 6 planted bugs caught |
| **Six sessions** | **95.0 min** | **USD 2.96** | |

[`.junie/AGENTS.md`](.junie/AGENTS.md) holds the rules Junie reads first. Each session ran in its own clone of the repository with a written brief. The
table links each brief, with Junie's answer below it.

## The run that came back from the dead

At an event, staff remove a name from the board, or erase the emails once they have the file. The booth writes every change to the disk before it says
yes, so that a pulled plug loses nothing. Junie asked the opposite question: could a pulled plug bring something back?

It could, in three places. An old order could be read again after a new copy had replaced it. A second program started by mistake could write over the
first one. And a message whose answer got lost was sent again a second later, when the player it signed might already have been removed.

Orders now carry a number and a name, the folder belongs to one program at a time, and the server knows a second copy when it sees one. Each case has
its own test, and one of them really kills the program.

## What the line must not know

The line's screen shows a black bar where the machine's guess is. The bar is always the same width, so its length gives nothing away. I had tested that.

Junie read the message behind the bar. When a player waits too long, the line is dropped and the next one says the same thing, and the message about the
dropped line still carried the guess. Nobody could see it on the page. Someone with the developer tools open could. A wait now says only
where the player stands, which everybody can see, and a test listens to the wire.

## I sent the reviewer back

The last session had one job: go through the 24 findings again, then attack my fixes. It found eight new problems in them.

The best one was about the cure for a lost order. When the server is away, the browser now keeps each order and sends it again later. I kept them in one
list. The player's window and the staff's window each held their own copy of that list, so whichever wrote last erased what the other was waiting to send.
Each order now has a place of its own, and a test signs a run and changes a setting while the server cannot be reached, closes both windows, and expects both
to arrive.

Two others had the same root: an order that arrives late can undo what staff decided in the meantime. So the board itself now remembers which runs were taken
off and when contacts were forgotten, and a latecomer changes neither.

## A module from one page of rules

The events team wants to know how the day went. I wrote the rules on one page: what counts as a player, how to treat an hour with nobody in it, who wins
a tie. Junie wrote [`DayReport.kt`](core/src/commonMain/kotlin/offscript/core/DayReport.kt), an example for every rule, and a slow second way of counting that has to
give the same totals on random days. Then it planted four bugs in its own code to see whether its tests would notice.

I changed one thing. One habit is told in two sentences ("You hardly ever stay put. You moved 7 times out of 9."), and my rule cut it in the middle of the
second. Junie had followed the rule and written a test that showed the odd result, which is how I found it.

The report is now the first thing on the staff desk.

## One letter in 7,878

To read people better in act two, I gave the machine a small network that has seen how other people behave. It is trained in Python and it runs in Kotlin, so the same
arithmetic exists twice, and the numbers travel from one to the other as 7,878 letters in a source file.

Junie read the two versions side by side and found them equal. Then it tried to break the Kotlin one without anybody noticing: the move and the light the wrong way
round, one naming of the marks used for all six, a bracket moved in the arithmetic of the memory, one weight that never learns, no floor under the chances. Last, it
changed a single letter. Every one of the six turned a test red.

It also corrected my text. The method page said that the script writes every number of the reader, and it prints some of them for me to copy. The page now says so.

## Bugs on purpose

A test that has never failed might be unable to. So three of the briefs asked for bugs: break the rules in a small way, one at a time, and confirm that a test turns
red. A light that follows the move. A tie that goes to the wrong player. An hour that vanishes from the report. With the six above, the tests caught fifteen out of fifteen.

## Qodana, on every push

Qodana's first run listed 102 problems. I fixed 26: unused constants, an expression that needed brackets to be read correctly, two comparisons that were one range.
The other 76 asked for the newest Kotlin syntax for unpacking values and declaring properties. I set those rules aside in [`qodana.yaml`](qodana.yaml), with the reason beside them.
The build now fails on the first new problem.

## What worked

- Ask how an event could go wrong in a day of 400 players. The best findings came from that sentence.
- Ask for the exact steps that show a problem. "Sign while the server is down, then reload" takes a minute to check and turns into a test.
- Ask what was checked and found in order, so that silence means something.
- Measure before fixing. The frozen first key was a guess in the report, and 0.6 seconds on the clock.
