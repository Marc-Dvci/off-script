# Brief for Junie, session 4

Review the part of this game that runs in the browser. Read .junie/AGENTS.md first.

Files: stage/src/jsMain/kotlin (App.kt, scene/Director.kt, scene/Renderer.kt, booth/Keeper.kt, page/, body/, sound/) and the browser tests in e2e/.

Look for what could go wrong at a booth in ten hours of play, then for ways a player or a member of staff could get stuck, then for waste on every picture.
Questions worth asking:
- Director.kt: can any order of scenes, key presses, or a scene that ends early leave a later action running in the wrong scene, a pale copy that is never
  removed, or a shape on the graphics card that is freed twice, drawn after it was freed, or never freed?
- App.kt and LastPage.kt: every way a run can end (finished, walked out, not signed, a refused name, the contact step left open, the window resized or hidden
  in the middle, a gamepad unplugged). Does the stage always come back by itself? Can a key held down, or pressed at the moment the page appears, sign by accident?
- Keeper.kt: orders given while the server is away. Can one be lost, doubled, or overwritten by an older ledger?
- Page.kt: does the queue's screen show anything about a sealed line that it should not, in the DOM, in the timing or in the layout?
- Sound.kt: does anything grow for as long as the page is open?
- Is anything worked out again for every picture that could be kept?

Do not change any file. The game can be built with ./gradlew :stage:jsBrowserDistribution. You cannot see it, so reason from the code.

Finish with a list of findings, the most serious first: file and line, what happens, the steps that lead there, and what you would change. Say plainly which of
the questions above you checked and found in order. At most 12 findings, and no style remarks.

# Junie's answer

As written at the end of the session. Line numbers are those of the code it was given.

Reviewed the browser code without changing files. Below, `S` means `stage/src/jsMain/kotlin/offscript/stage`.

#### Changes
- **Findings, most serious first:**
  1. **Retries can restore deleted data** — `S/booth/Keeper.kt:121-131`, `booth/src/main/kotlin/offscript/booth/Server.kt:78-97`. If a sign commits but its response is lost, a retry after staff remove the credit or forget contacts restores them. Persist operation IDs and deduplicate them at the server.
  2. **Pending orders vanish on reload** — `S/booth/Keeper.kt:83-84,104-113`. Sign while the server is down, then reload before it returns: the in-memory retry queue disappears. Persist an outbox before acknowledging orders and replay it on startup.
  3. **Server fallback strands orders** — `S/booth/Keeper.kt:161-175`. If the initial ledger request fails, the page permanently uses a separate browser ledger; later orders never reach the recovered server. Keep a recoverable disconnected server mode or prevent orders until connected.
  4. **Rejected orders look successful** — `S/booth/Keeper.kt:121-125`. A 400, 403 or 422 is treated as delivery; for example, a stage opened over LAN gets a 403 and its optimistic signature disappears on refresh. Accept only successful responses and show actionable rejection errors.
  5. **Browser windows overwrite each other** — `S/booth/Keeper.kt:33-53`. Two windows acting before processing each other's storage events each write their cached whole ledger; the last write loses the other's order. Use transactional shared storage or a single atomic writer.
  6. **Old ledger responses replace newer ones** — `S/booth/Keeper.kt:87-101`. Delay one refresh, let a newer refresh finish, then release the older response: the client displays the older ledger. Version snapshots and reject older revisions.
  7. **A sealed cue can be inferred** — `core/src/commonMain/kotlin/offscript/core/Show.kt:137-150,160-172`, `core/src/commonMain/kotlin/offscript/core/Reader.kt:29-49,93-96,122-132`. After the first move, the deterministic next prediction and light are that move, already visible to the queue. A waited beat also transmits its prediction, which is reused for the next cue. Use private per-cue randomness compatible with replay, and omit waited predictions from queue messages and snapshots.
  8. **A held key can sign accidentally** — `S/App.kt:158-174`, `S/page/LastPage.kt:127-137,218-227`. Hold Enter or a middle-direction key as the last page appears: repeats are accepted and can sign the default `AAA`; with contact enabled, repeated Enter can also finish the empty contact step. Require release and a fresh deliberate confirmation across page transitions.
  9. **Hidden or slow windows delay unattended reset** — `S/App.kt:247-255,279-289`, `S/page/LastPage.kt:245-254`. Hide the tab during a run or last page: animation frames pause, and elapsed time is capped on return, so the walkout or idle timeout has not expired. Track wall-clock inactivity separately and reconcile on visibility changes.
  10. **A joining queue misses the current line** — `S/App.kt:113-115`, `S/page/Page.kt:54-59`, `S/scene/Director.kt:440-443`. Open the queue screen after a line is sealed: the snapshot contains completed beats only, so the current line is absent until settlement. Include its index and act, without the prediction, in the snapshot.
  11. **Scene changes cancel final-move effects** — `S/scene/Director.kt:171-175,499-528`. Move just before an act ends: entering the next scene clears pending snapshot, catch or landing callbacks, although the move counts. Finish move-owned effects across transitions or delay the transition.
  12. **Covered stage still simulates every frame** — `S/App.kt:247-265`, `S/scene/Director.kt:596-627`. On the last page the stage is not drawn, but dancer, cloth, hair and trace updates continue for the whole idle period. Suspend unnecessary simulation while covered.
- **Checked and found in order:** the sealed DOM bar has fixed width and contains no mark; ordinary expired scene copies are released; gamepad presses are edge-detected and unplugging clears their state on the next poll. Visible-page walkout and name/contact/board idle paths return to the house, subject to the timing issue above. Sound keeps a fixed buffer collection and skips stale drum backlog; native audio memory over ten hours remains unverified.

#### Verification
- Static code and browser-test review only; the application and tests were not run, as requested.
