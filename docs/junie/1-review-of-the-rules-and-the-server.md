# Brief for Junie, session 1

Review the rules of this game and its booth server. Read .junie/AGENTS.md first.

Look for wrong results first, then for ways an event could go wrong in a day of 400 players, then for tests that would still pass if the behaviour broke.
Files: everything in core/src/commonMain and booth/src/main, with their tests, and docs/METHOD.md.

Questions worth asking:
- Show.kt and Take.kt: is there any sequence of key presses and times for which a run that was played live gives other beats or another score when it is
  replayed from its text? Think of presses during a leap, at the exact end of an act, and of waits.
- Reader.kt: does an observer ever see something the player has not done yet? Does docs/METHOD.md describe what the code does?
- Habit.kt: is the false alarm bound right for all 16 candidates, and is "luck" the right comparison for each of them?
- Journal.kt: is there a moment when pulling the plug loses a run that was confirmed, or brings back one that staff removed?
- Server.kt: can another web site, or another computer on the network, change the board or read a contact? Can a slow or dead screen hold up the others?
- Board.kt: ties, the day changing at midnight during a run, two players with the same initials, a spreadsheet that opens the export.

Do not change any file. Write small throwaway tests if they help, and delete them.

Finish with a list of findings, the most serious first: file and line, what happens, the exact input or steps that show it, and what you would change. Say
plainly which of the questions above you checked and found in order. At most 12 findings, and no style remarks.

# Junie's answer

As written at the end of the session. Line numbers are those of the code it was given.

Reviewed the game and booth server without changing files. Findings are ordered by severity.

#### Changes
- **1. Contacts reach the local queue screen** — `stage/src/jsMain/kotlin/offscript/stage/Main.kt:23`, `booth/Keeper.kt:138`, `booth/src/main/kotlin/offscript/booth/Server.kt:62–65`: save a contact, then open `?view=page` on the booth computer; its ledger response contains the contact. Give the queue a contact-free endpoint and reserve private data for staff.
  
  **2. A removed run or contact can return after power loss** — `booth/src/main/kotlin/offscript/booth/Journal.kt:28–31,60–67`: sign a player, forget contacts, and interrupt between snapshot replacement and log deletion; replay restores the old contact. After confirmation, unsynchronised directory metadata can also permit this on affected filesystems. Use durable, versioned checkpoints and fault-injection tests.
- **3. A second booth process can erase a confirmed run** — `booth/src/main/kotlin/offscript/booth/Main.kt:27–32`: start a second instance on the same data directory; if the first signs after the second loads but before it rewrites, the second removes that new log entry, even if its port bind then fails. Lock the directory before loading and hold the lock for the process lifetime.
  
  **4. The player can be told a run is saved before it is durable** — `stage/src/jsMain/kotlin/offscript/stage/booth/Keeper.kt:94–97`, `page/LastPage.kt:171–182`: signing updates the board immediately, before the POST finishes; unplugging then loses it. Also, `Journal.kt:40–48` updates memory before a failed write. Await successful persistence before confirming, and publish journal state only after writes succeed.
- **5. One stalled screen can stop the others** — `booth/src/main/kotlin/offscript/booth/Server.kt:95–106`: connect to `/booth/listen`, stop reading, and send messages until its socket fills; synchronous broadcasts then block healthy screens and order responses. Use bounded per-client queues and disconnect slow readers. The existing test closes the socket instead of leaving it stalled.
  
  **6. Staff exports can silently lose contacts** — `Server.kt:74`, `stage/src/jsMain/kotlin/offscript/stage/booth/Keeper.kt:85–90`: save a contact, open the staff desk, change a setting, then export; the contact-free broadcast replaces the private ledger, so the CSV is blank. Refetch authorised private state after invalidation.
- **7. A LAN computer can impersonate the stage** — `Server.kt:47–54,78–83`: with `--lan`, POST a valid `Message.Rise` to `/booth/say` from another computer without an Origin header; queue screens receive the forged message. Authenticate screen roles. This does not itself permit remote board changes or contact reads.
  
  **8. The habit false-alarm calculation is not justified for selected opportunities** — `core/src/commonMain/kotlin/offscript/core/Habit.kt:56–69`: among seven independent random moves, conditional on six `After(LEFT, …)` opportunities, six `LEFT` successes have probability 1/3, not the binomial tail 1/729 used here. Calibrate overlapping, selected opportunities against the appropriate null distribution. This alone does not establish that the actual game exceeds 5%.
- **9. Waits give the wrong light-following count** — `Habit.kt:47,62–63`: make seven RIGHT moves with LEFT lights, separating them with waits whose lights are RIGHT; the code counts 0/6 follows instead of 6/6. Compare each move with the immediately preceding beat, including waits.
  
  **10. Reader memory does not fade as documented** — `core/src/commonMain/kotlin/offscript/core/Reader.kt:41–45`, `docs/METHOD.md:19`: observe LEFT, MIDDLE, RIGHT, LEFT, then 100 MIDDLEs, then LEFT, MIDDLE, RIGHT; the old three-move association retains its full count. Decay by elapsed observations or correct the description. The adaptation test at `ReaderTest.kt:45–51` also passes for an always-uniform reader.
- **11. Midnight leaves yesterday’s board on screen** — `stage/src/jsMain/kotlin/offscript/stage/App.kt:90–95,109`: leave the booth idle across midnight; neither the cached leader nor the queue’s house message refreshes until another event. Refresh on local date change and specify whether a run belongs to its start or signing day.
  
  **12. CSV formula protection misses spreadsheet triggers** — `core/src/commonMain/kotlin/offscript/core/Board.kt:50–53`: export a contact beginning `＝1+1`; it is not neutralised and can be interpreted as a formula in some locales. Handle the full set of spreadsheet triggers and test the intended spreadsheet applications.

#### Verification
- Static review only; no tests were run. No current-move lookahead was found; standard cross-origin requests and direct remote ledger/orders are restricted. Board ordering uses score then timestamp, and distinct IDs preserve duplicate initials. No replay divergence was established for monotonic inputs with default rules.

#### Notes
- The existing replay tests do not explicitly compare overwritten leap queues or exact act-end presses; the cross-platform test checks only one final probability bit pattern, not every reading. The 5% habit guarantee and spreadsheet behaviour need targeted validation.
