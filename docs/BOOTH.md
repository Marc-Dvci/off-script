# Set up a booth

## What you need

- A computer with Java 17 or newer. The graphics chip built into a recent processor is enough: the game finds the detail that keeps it fluid
- A screen, a keyboard or three arcade buttons that send `←` `↓` `→`, or a gamepad
- A second screen that faces the line

No network is needed.

## Start

1. Copy `off-script-booth.jar` to the computer. To build it: `./gradlew :booth:boothJar`, then look in `booth/build/libs`.
2. Run `java -jar off-script-booth.jar`. The player's screen opens in the browser. Press `F` for full screen.
3. Open `http://localhost:8099/?view=page` in a second window, move it to the screen that faces the line, and press `F11`.

For Windows computers without Java, `./gradlew :booth:boothApp` makes a folder with a program that brings its own.

To start both screens without browser bars:

```
chrome --kiosk "http://localhost:8099/?booth"
chrome --user-data-dir=line --window-position=1920,0 --kiosk "http://localhost:8099/?view=page"
```

## The line's screen on another computer

Start with `java -jar off-script-booth.jar --lan`. The address to open on the other computer is printed. That computer sees names and scores. Only the booth's own computer can change the board.

## During the day

| What happens | What the game does |
|---|---|
| Nobody plays | The performer dances the best run of the day, and the line's screen shows the board |
| Somebody plays | The line's screen shows the script, the score so far and the score to beat |
| A player presses a key | The rule appears for two seconds, then act one begins |
| A player stops | The light finds them. After three times, the stage resets |
| A player does not sign | The stage resets after 25 seconds |
| A player has signed | The board shows for 9 seconds, then the title returns |
| The computer restarts | The board is still there |

A player's own page appears 57 seconds after the first key. With the signature and the change of players, that is about 70 seconds each, or around 50 players an hour.

## The staff desk

Open `http://localhost:8099/?view=staff` on the booth's computer.

- **Today** says how the day is going: players in each hour, the machine against luck, the hardest and the easiest player to read, the most common habit.
- **Make it the run to beat** puts a run on the title screen and has the stage perform it between players. Invite a Cloud9 player to record one in the morning.
- **Remove** takes a name off the board for good.
- **Download as a spreadsheet** gives one row per run: day, name, score, moves, habit and contact.
- **Ask players for an email** adds a last step after the signature.
- **Forget all contacts** erases them from the computer once you have the file. One that arrives late, from a screen that was cut off, is erased on arrival.
- **Clear today's board** starts again.

## A script to take home

The last page has **Print my script**. With `--kiosk-printing` added to the Chrome line above, it goes straight to the default printer.

## Leave it running

`http://localhost:8099/?understudy=1` plays, signs and starts again by itself. It is a good way to test a computer the night before, because the board starts empty every day.
