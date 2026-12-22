# Brief for Junie, session 5

Look again at what you found. Read .junie/AGENTS.md first, then docs/junie/1-review-of-the-rules-and-the-server.md and docs/junie/4-review-of-the-stage.md:
your two reviews of this game. The code has changed since.

For each of the 24 findings, say whether it is gone, partly gone or still there, with the file and line that decides it.

Then review the changes themselves, which nobody has reviewed yet. Look for something they broke:
- stage/src/jsMain/kotlin/offscript/stage/booth/Keeper.kt: orders wait in an outbox in the browser and carry a name; the page waits for a server that is away.
- booth/src/main/kotlin/offscript/booth/Server.kt and Journal.kt: a second copy of an order is recognised; the point at which a new full copy counts.
- stage/src/jsMain/kotlin/offscript/stage/scene/Director.kt: the end of a leap is carried into the interval; the best run of the day is performed with its waits;
  nothing moves behind the last page.
- stage/src/jsMain/kotlin/offscript/stage/sound/Sound.kt: the sounds are prepared while the title shows.
- stage/src/jsMain/kotlin/offscript/stage/page/LastPage.kt and App.kt: held keys, and a window that was hidden.
- core/src/commonMain/kotlin/offscript/core/DayReport.kt and stage/src/jsMain/kotlin/offscript/stage/booth/Desk.kt.

Read only. Do not run Gradle, and do not change any file.

Finish with the list of 24 in one line each, then the new problems, the most serious first, at most 8: file and line, the exact steps that show it, and what
you would change. No style remarks.

# Junie's answer

As written at the end of the session. Line numbers are those of the code it was given.

Reviewed all 24 findings and the subsequent changes without modifying files.

#### Changes
- **Earlier findings.** Paths: `B` = `booth/src/main/kotlin/offscript/booth`, `C` = `core/src/commonMain/kotlin/offscript/core`, `T` = `stage/src/jsMain/kotlin/offscript/stage`.  
  Rules/server 1. **Partly gone:** public ledger strips contacts, but pending outbox contacts can reach the queue (`B/Server.kt:75–80`, `T/booth/Keeper.kt:133–155`).  
  Rules/server 2. **Partly gone:** numbered checkpoints prevent old-log replay; directory-sync failures remain suppressed (`B/Journal.kt:60–73,143–145`).  
  Rules/server 3. **Gone:** the directory is locked before loading (`B/Journal.kt:38–58`).  
  Rules/server 4. **Still there:** the client confirms optimistically before storage or server acknowledgement (`T/booth/Keeper.kt:112–115,150–151`).  
  Rules/server 5. **Gone for the reported stall:** listeners have separate bounded queues (`B/Server.kt:127–158`).  
  Rules/server 6. **Gone for the reported broadcast:** staff refetches the private ledger (`B/Server.kt:98–101`, `T/booth/Keeper.kt:91–109,210–217`).  
  Rules/server 7. **Gone for forged Rise:** remote messages are restricted to Hello (`B/Server.kt:109–112`).  
  Rules/server 8. **Still there:** the binomial tail assumes fixed trials despite selected, overlapping opportunities (`C/Habit.kt:56–64,74–90`); exceeding the actual 5% rate is not established.  
  Rules/server 9. **Gone:** following-light counts use the preceding beat, including waits (`C/Habit.kt:66–68`).  
  Rules/server 10. **Partly gone:** documentation now describes recurrence-based fading, but old associations still survive intervening observations (`C/Reader.kt:41–45`, `docs/METHOD.md:19`).  
  Rules/server 11. **Partly gone:** the idle house refreshes on a date change, but only on simulated-time polling (`T/App.kt:93–99,252–258`).  
  Rules/server 12. **Gone for the reported trigger:** full-width formula signs are prefixed (`C/Board.kt:50–58`); spreadsheet behaviour was not tested.  
  Stage 1. **Partly gone:** retries retain IDs, but server deduplication does not survive restart or eviction (`T/booth/Keeper.kt:135–143`, `B/Server.kt:34–36,90,192`).  
  Stage 2. **Partly gone:** an outbox survives reload, but competing tabs and storage failures can lose it (`T/booth/Keeper.kt:133–155`).  
  Stage 3. **Gone for the fallback:** marked pages retry the server instead; initial connection failure now leaves startup waiting (`T/booth/Keeper.kt:200–219`).  
  Stage 4. **Still there:** rejected orders are removed after a console warning (`T/booth/Keeper.kt:159–164`).  
  Stage 5. **Still there:** browser-ledger read–modify–write is not atomic across windows (`T/booth/Keeper.kt:49–55`).  
  Stage 6. **Partly gone:** older-started responses are rejected, but request order does not establish snapshot age (`T/booth/Keeper.kt:99–109`).  
  Stage 7. **Partly gone:** waited predictions are sanitised, but the next cue remains inferable from the first move (`T/App.kt:101–110`, `C/Show.kt:142,160–172`).  
  Stage 8. **Partly gone:** held Enter is filtered across the name-page transition, but repeats can still confirm the contact step (`T/App.kt:164–170`, `T/page/LastPage.kt:142–170`).  
  Stage 9. **Partly gone:** a single long frame gap resets the game, but accumulated hidden time is not measured (`T/App.kt:284–296`).  
  Stage 10. **Gone for the missing bar:** the current seal follows the snapshot (`T/App.kt:116–119`, `T/page/Page.kt:47–49`); an Act Two join can still show the Act One heading.  
  Stage 11. **Partly gone:** landing and some snapshots survive scene changes, but catch and strike-sound callbacks do not (`T/scene/Director.kt:515–542`).  
  Stage 12. **Partly gone:** simulation stops in `LAST_PAGE`, which starts shortly after the page appears (`T/scene/Director.kt:387–389,618–641`).
- **New problems, most serious first.**  
  1. **Outbox loses orders** — `T/booth/Keeper.kt:89,133–151`. Open stage and staff in the same profile, block order POSTs, sign, then change a setting; the second tab overwrites the first tab’s stored list. Closing both loses the sign. Use transactional per-order storage and a coordinated sender.  
  2. **Pending contacts reach the queue** — `T/booth/Keeper.kt:95–96,133–155`, `T/Main.kt:25–28`. Block a sign POST containing an email, then open the queue in the same profile and origin: its keeper loads the contact-bearing outbox. Isolate private submissions from queue-accessible storage.  
  3. **Retries can restore removed data after restart** — `B/Server.kt:34–36,90,102,192`, `B/Journal.kt:95,128`. Lose a successful sign response, remove that run, restart the server, then retry the original sign: its ID is forgotten and the run returns. Persist request identities and outcomes with journal state.  
  4. **Offline signs can undo contact deletion** — `T/booth/Keeper.kt:118–125,159–170`. Hold a stage sign POST, forget contacts from another client, then release the older sign: its contact is added after deletion. Coordinate delivery and use deletion tombstones covering pending orders.  
  5. **A checkpoint can commit despite a 507** — `B/Journal.kt:132–139`, `B/Server.kt:92–104`. Obstruct `orders.jsonl` with a nonempty directory and remove a run: the snapshot changes before cleanup fails, but the server reports failure without remembering the ID. After re-signing, retrying that removal deletes the new entry. Record the committed outcome and ID before reporting cleanup failure.  
  6. **A hung POST blocks subsequent orders** — `T/booth/Keeper.kt:118–125,159–170`. Hold one orders request open indefinitely, then sign another player: later orders and refreshes wait behind it. Add deadlines and retry with the same ID.  
  7. **The best-run replay changes history** — `T/scene/Director.kt:580–590`. Record a move at 2,399 ms, then replay across a frame reaching 2,406 ms: advancing first creates a 2,400 ms wait and queues the move for the next cue. Apply recorded presses in timestamp order before advancing the frame.  
  8. **A midnight refresh can fail** — `T/booth/Desk.kt:60–66,75–77`. Refresh as `today()` changes between filtering credits and building the report: yesterday’s nonempty credits lead to an empty report, and `maxOf` throws. Capture the day once per refresh and handle an empty report.

#### Verification
- Static review only; no files changed and no Gradle or tests run, as requested.
