# Off Script: project guidelines

Off Script is a 45-second arcade game for an event booth. A machine learns the player's habits and writes the next move before it is made. The
player leaps between three marks and must not be where the light lands. A second screen shows the people in line the machine's script.

## Layout

| Path | What |
|---|---|
| `core/` | Common Kotlin for the JVM and JavaScript, no platform code: the reader (`Reader.kt`) and what it has seen of other people (`Experience.kt`, with its numbers in `ExperienceNumbers.kt`), a run (`Show.kt`, `Rules.kt`), a run as text and its replay (`Take.kt`), habits (`Habit.kt`), the end of a run (`Summary.kt`), the page's words (`Script.kt`), the board and what staff can change (`Board.kt`, `Ledger.kt`, `Settings.kt`), messages between the screens (`Message.kt`), numbers that never differ between platforms (`Numbers.kt`) |
| `stage/` | Kotlin/JS: the WebGL 2 stage (`scene/`, `gl/`, `body/`), the sound (`sound/`), the pages (`page/`), storage and the staff desk (`booth/`). Shaders are in `resources/shaders` |
| `booth/` | Kotlin/JVM: the offline server (`Server.kt`) and what it keeps on the disk (`Journal.kt`) |
| `e2e/` | Playwright tests on the finished web files |
| `training/` | The Python script that works out the reader's numbers from public data. It has its own copy of the reader, which must give the same chances as `Reader.kt` |

## Commands

```sh
./gradlew check                              # style, tests on both platforms, coverage floor, booth server
./gradlew :core:jvmTest                      # the quick loop
./gradlew format                             # ktlint
```

## Rules

- The line is sealed before the player moves. Nothing the player does may change a line that is already written.
- The line's screen never learns where a sealed move points until the move is made: not from a message, a length or a wording.
- The browser plays a run and the server plays it again. Both must get the same numbers to the last bit, so `core` uses `Numbers`, `Dice` and plain
  arithmetic, never `kotlin.math.exp`, `ln`, `pow` or `kotlin.random`.
- `Show` has no clock. The caller passes the time in milliseconds.
- Points come only from moves the machine did not write and the light did not catch.
- A habit is told only when luck does not explain it.
- Contacts stay on the booth's computer and are never sent to a screen.
- Tests are deterministic: a fixed seed, no real clock, no network. Their names read as specifications. Players for tests are in `Players.kt`.
- Comments say why. Wording is plain and short, in British spelling.
