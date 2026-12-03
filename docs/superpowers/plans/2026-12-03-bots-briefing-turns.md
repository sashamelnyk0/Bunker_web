# Bots, Catastrophe Briefing and Timed Turns Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a bot game, a skippable 30-second catastrophe briefing and one-at-a-time 30-second turns.

**Architecture:** `GameEngine` takes a `java.time.Clock`, stores one deadline per room and gains `tick(room)`, which handles expired deadlines and moves bots. A `GameClock` component ticks every room twice a second and broadcasts the ones that changed. The browser only displays the remaining seconds the server sends.

**Tech Stack:** Java 21, Spring Boot 4.2 (Jackson 3, `tools.jackson.*`), STOMP; Next.js 16.5, React 19, Tailwind 4.

**Spec:** `docs/superpowers/specs/2026-12-03-bots-briefing-turns-design.md`

## Global Constraints

- Branch `bots-and-timers`. Commit after each task and `git push`; never `git add .claude`; do not merge into or push `main`.
- Briefing, turn and vote each last 30 s. Bots per bot game: 3 to 15, default 3.
- Briefing skips needed: half of the alive human players, rounded up.
- All rules in `GameEngine` (plain Java, no Spring). `RoomService` keeps no messaging dependency. `PublicRoomView` stays the only path to the shared topic and is built only from revealed traits.
- The public view sends seconds left, never a server timestamp.
- No new npm or Maven dependencies. English text. Card and story content is original.
- Frontend design rules: existing colour tokens and fonts, square corners, controls `min-height: 44px`, no new animations, `faded`/`stamp`/`approved` text only on paper. Read `frontend/AGENTS.md` first.
- Backend commands run in `backend/` from Bash: `export JAVA_HOME="$HOME/.jdks/ms-21.0.11" JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/Projects/bunker/backend/target` then `./mvnw -q test`.
- Frontend proof: `npm run lint` and `npm run build` exit 0 in `frontend/`.
- A server or process the user started is never stopped. If 8080 or 3000 is taken, test on 8081 / 3001.

## Review Focus

1. A double press, or a press that arrives after the timer already moved on, ends at most one turn and never the next player's (Task 1).
2. Nobody does anything (all humans away): briefing, turns and votes still advance, and nothing throws with an empty vote (Task 1).
3. A bot game where the human is voted out: the bots finish it, and the human can still skip bot turns (Task 2).
4. A phone whose clock is wrong, or a tab that was asleep: the countdown matches the server after the next update and never shows below 0:00 (Tasks 3, 5).
5. The host removes the player whose turn it is, or a player who had not yet skipped the briefing: the game moves on (Task 1).

---

### Task 1: Briefing, turns and vote timer in the engine

**Files:**
- Modify: `backend/src/main/java/com/bunker/game/{Phase,Room,GameEngine}.java`, `config/GameConfig.java`, `api/GameMessageController.java`
- Test: `backend/src/test/java/com/bunker/game/GameEngineTest.java`, new `game/MutableClock.java`, `api/GameFlowIntegrationTest.java`

**Interfaces — Produces:**
- `Phase.BRIEFING` between `LOBBY` and `REVEAL`.
- `new GameEngine(CardDeck, Random, Clock)`; `GameConfig` declares a `Clock` bean (`Clock.systemUTC()`).
- Constants `BRIEFING_TIME`, `TURN_TIME`, `VOTE_TIME`: `Duration.ofSeconds(30)`.
- `Room`: `Instant deadline()` (null in LOBBY and FINISHED), `String turnPlayerId()` (null outside REVEAL), `Set<String> briefingSkips()`.
- `void skipBriefing(Room, String playerId)`; a repeat press changes nothing.
- `static int briefingSkipsNeeded(Room)`.
- `void endTurn(Room, String requesterId, String turnPlayerId)`.
- `boolean tick(Room)`: true if it changed the room.
- STOMP `/app/rooms/{code}/skip-briefing` (no body) and `/app/rooms/{code}/end-turn` (`{playerId}`).

**Rules:**
- `start` deals as today, sets BRIEFING with round 0. Enough skips or the deadline starts round 1.
- A round's turns go to the first alive player in join order who has hidden cards and has not revealed this round; when none is left, voting starts.
- `reveal` is allowed only for the turn holder ("It isn't your turn") and does not end the turn.
- `endTurn` with a `turnPlayerId` other than the current holder does nothing, silently. Otherwise the requester must be the holder (else `GameException`).
- Ending a turn (press or deadline) without a reveal reveals Profession in round 1, else a random hidden card.
- At the vote deadline the cast votes are counted. With none: log "Nobody voted: nobody leaves this round" and start the next round. A revote gets a fresh deadline.
- `kick` also works in BRIEFING (drop their skip, recheck the threshold); kicking the turn holder passes the turn on.

- [ ] **Step 1:** Add `MutableClock extends Clock` with `void advance(Duration)`. Update the test helpers so a started game skips the briefing, and reveals go in turn order each followed by `endTurn`. Add tests:

```java
startBeginsWithBriefing                 // phase BRIEFING, round 0, deadline now+30s, nobody can reveal
briefingEndsWhenHalfThePlayersSkip      // 4 players: 1 skip (twice) stays, 2nd player -> REVEAL 1, turn p0
briefingNeedsHalfRoundedUp              // 5 players: needed == 3
briefingEndsAtDeadline                  // advance 29s: tick false; advance 1s: tick true, REVEAL
onlyTurnHolderMayReveal                 // p1 reveal throws
revealKeepsTheTurnUntilEnded            // after reveal turn still p0; endTurn(p0,p0) -> p1
endTurnWithoutRevealRevealsACard        // p0 revealed == {PROFESSION}
turnDeadlineRevealsAndPassesOn          // advance 30s, tick -> p0 has profession, turn p1, new deadline
staleEndTurnIsIgnored                   // endTurn(p0,p0) twice -> turn p1, p1 revealed nothing
othersCannotEndYourTurn                 // endTurn(p1,p0) throws
voteDeadlineCountsCastVotes             // one vote, advance 30s -> that target out
voteDeadlineWithNoVotesStartsNextRound  // everyone alive, REVEAL round 2, log line
idleGameKeepsAdvancing                  // only advance+tick, 50 times: no exception, round > 1
kickingTurnHolderPassesTheTurn
kickDuringBriefingRechecksSkips         // 5 players, 2 skips, kick a non-skipper -> REVEAL
```

- [ ] **Step 2:** Run `./mvnw -q test -Dtest=GameEngineTest`. Expected: compilation failure (missing symbols).
- [ ] **Step 3:** Implement the interfaces and rules; add the two message handlers.
- [ ] **Step 4:** Update `GameFlowIntegrationTest`: after start await `phase("BRIEFING", 0)`, two clients send `skip-briefing`, and each reveal waits for that client's turn, then sends `end-turn`.
- [ ] **Step 5:** Run `./mvnw -q test`. Expected: all pass.
- [ ] **Step 6:** Commit `Add briefing, timed turns and vote timer`, push.

### Task 2: Bots in the engine

**Files:**
- Modify: `backend/src/main/java/com/bunker/game/{Player,Room,GameEngine}.java`
- Test: `GameEngineTest.java`

**Interfaces — Produces:**
- Constants `MIN_BOTS = 3`, `MAX_BOTS = 15`.
- `boolean Player.isBot()`; `boolean Room.isBotGame()` (any player is a bot).
- `void addBots(Room, int count)`: LOBBY only, with exactly the one human; bots are connected, named from a fixed list of at least 16 names, never equal (ignoring case) to the human's nickname.

**Rules:**
- `join` on a bot game throws "This is a game against bots".
- `endTurn`: in a bot game the human, even eliminated, may end a bot's turn.
- A bot reveals a random allowed card 3 s into its turn and keeps the turn. Each bot votes 2 to 6 s into a vote (also a revote), for a random eligible player; with none eligible it does not vote. Both happen inside `tick`.

- [ ] **Step 1:** Tests:

```java
addBotsFillsTheRoom            // 1 + 3 -> 4 players, 3 bots, unique nicknames
botCountMustBeThreeToFifteen   // 2 and 16 throw
nobodyJoinsABotGame
botNamesNeverCollideWithYours  // human takes the first list name, add 15
oneSkipEndsBriefingAgainstBots
botRevealsAfterThreeSecondsAndKeepsTheTurn
humanMaySkipABotTurn
botsVoteBeforeTheDeadline      // advance 6s, tick -> every alive bot voted or the vote resolved
eliminatedHumanCanStillSkipBots
botGameFinishesByItself        // 3 and 15 bots: advance 1s + tick until FINISHED, bounded loop
```

- [ ] **Step 2:** Run `./mvnw -q test -Dtest=GameEngineTest`. Expected: compilation failure.
- [ ] **Step 3:** Implement. Bot due times live on `Room`, reset whenever a turn or vote starts.
- [ ] **Step 4:** Run `./mvnw -q test`. Expected: all pass.
- [ ] **Step 5:** Commit `Add bots`, push.

### Task 3: Server clock, public view, bot game endpoint, stories

**Files:**
- Create: `backend/src/main/java/com/bunker/room/GameClock.java`
- Modify: `room/{RoomService,RoomBroadcaster}.java`, `api/{PublicRoomView,RoomController,GameMessageController}.java`, `game/Scenario.java`, `resources/cards/deck.json`
- Test: `GameFlowIntegrationTest.java`, `GameEngineTest.java` (Scenario constructor), new `room/RoomServiceTest.java`

**Interfaces — Produces:**
- `Scenario(String title, String description, String story, String duration, List<String> supplies)`; each of the 6 scenarios gets an original `story` of 60 to 100 words consistent with its description, duration and supplies.
- `RoomService.createBotGame(String nickname, int bots)` -> `JoinResult`: creates, adds bots and starts under one lock; a bad nickname or count leaves no room and no token.
- `void RoomService.forEachRoom(Consumer<Room>)`: locks each room, does not `touch()`.
- `GameClock`: `@Scheduled(fixedDelay = 500)`; ticks and broadcasts changed rooms inside the lock; one room's exception is logged and does not stop the others. (`@EnableScheduling` is already on `WebConfig`.)
- `POST /api/rooms/bots` `{nickname, bots}` -> 201 `JoinResult`; bad input -> 400 like other `GameException`s.
- `PublicRoomView.of(Room, Instant now)` adds `turnPlayerId`, `int secondsLeft` (rounded up, 0 if no deadline or past), `Set<String> briefingSkips`, `int briefingSkipsNeeded`; `PublicPlayer` adds `boolean bot`. Broadcaster and snapshot pass `clock.instant()`.

- [ ] **Step 1:** Tests: `RoomServiceTest.failedBotGameLeavesNothingBehind` (count 2 throws, `forEachRoom` visits 0 rooms), `forEachRoomDoesNotCountAsActivity` (`lastActivity` unchanged). Integration `aBotGameStartsAtOnceAndOneSkipOpensRoundOne`: POST with 3 bots, snapshot is `BRIEFING`, 4 players of which 3 `bot`, `secondsLeft` in 1..30, `scenario.story` not blank; send `skip-briefing`; await `REVEAL` 1 with `turnPlayerId` = own id; the JSON contains none of any bot's hidden cards (assert every player's `revealedTraits` is empty). Integration `theServerClockMovesBotsOn`: reveal, `end-turn`, then await within 10 s a bot with a revealed profession (give `awaitRoom` a timeout parameter).
- [ ] **Step 2:** Run `./mvnw -q test`. Expected: compilation failure.
- [ ] **Step 3:** Implement; write the six stories.
- [ ] **Step 4:** Run `./mvnw -q test`. Expected: all pass.
- [ ] **Step 5:** Commit `Run the game clock and offer bot games`, push.

### Task 4: Home button and briefing screen

**Files:**
- Create: `frontend/src/components/{Briefing,Countdown}.tsx`
- Modify: `frontend/src/lib/{types,api,useRoom}.ts`, `app/page.tsx`, `components/{RoomScreen,GameBoard}.tsx`

**Interfaces — Produces:**
- `types.ts` mirrors Task 3 (`Phase` gains `"BRIEFING"`).
- `createBotGame(nickname: string, bots: number): Promise<Session>`.
- `useRoom` returns also `skipBriefing()` and `endTurn(turnPlayerId: string)`.
- `Countdown({ room: PublicRoom })`: shows `m:ss`, restarts from `room.secondsLeft` on every new room object, stops at `0:00`, has no live region.

**Screens:**
- Home, below the room-code form behind a dashed rule: "Bots" with `-` / `+` buttons (44 px, `aria-label` "Fewer bots" / "More bots", disabled at 3 and 15), the number, and button "Play with bots" (needs a nickname).
- Briefing: `Sheet` titled "Catastrophe: {title}", the countdown, story, "Time underground", "In the bunker", and one button. Against humans "Skip {n}/{needed}", after your press disabled "Waiting {n}/{needed}"; against bots "Skip".

- [ ] **Step 1:** Types, API, hook, `Countdown`, `Briefing`, home controls; `RoomScreen` renders `Briefing` for that phase.
- [ ] **Step 2:** Run lint and build. Expected: exit 0.
- [ ] **Step 3:** Browser: start a bot game from home; briefing shows story and a falling countdown; Skip opens the board. At 375 px `scrollWidth <= innerWidth` on home and briefing.
- [ ] **Step 4:** Commit `Add bot game button and briefing screen`, push.

### Task 5: Turns on the board

**Files:**
- Modify: `frontend/src/components/{GameBoard,PlayerFile,MyFile,RoomScreen}.tsx`

**Screens:**
- Banner heading "Round N · {name}'s turn" or "Your turn" in REVEAL, "Vote"/"Revote" as today; countdown beside it. "waiting on" stays for voting only.
- Your turn: instruction "Reveal a card, then make your case." before the reveal, "Make your case, or end your turn." after; button "End turn". A bot's turn in a bot game: "Skip turn". Both call `endTurn(room.turnPlayerId)`.
- The polite live region announces turn changes, not the countdown.
- `MyFile` `canReveal` also requires that it is your turn and you have not revealed.
- Statuses in REVEAL: "Speaking" for the holder, "Revealed ✓", "Waiting". The holder's file gets a 4 px manila outline as well as the word.
- Bots' files carry a "Bot" stamp (the green `Stamp` style) beside the nickname; it wraps rather than squeezing a long name.

- [ ] **Step 1:** Implement.
- [ ] **Step 2:** Run lint and build. Expected: exit 0.
- [ ] **Step 3:** Commit `Show turns and timers on the board`, push.

### Task 6: Play-through and docs

**Files:**
- Modify: `CLAUDE.md` (phases, destinations, `GameClock`, bot game), `PROJECT_SUMMARY.md`

- [ ] **Step 1:** Bot game with 3 bots to the results: check your turn, "Skip turn", letting a turn expire (a card is revealed), voting, and being able to skip bots if voted out.
- [ ] **Step 2:** Two humans (second driven by a scratchpad script) plus two more: skip shows "Skip 1/2", the second press opens round 1; no End turn button on another human's turn.
- [ ] **Step 3:** 15 bots at 375 px: no sideways scroll on briefing, board, results; no console errors.
- [ ] **Step 4:** Update docs; run the whole backend suite, lint and build. Expected: all pass.
- [ ] **Step 5:** Commit `Record bots and timers play-through`, push.
