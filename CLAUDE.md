# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Bunker is a web party game. Players join a room by code (or play alone against bots), hear the story of the catastrophe, are dealt hidden trait cards, reveal one card per turn and vote players out until the survivors fit the bunker's capacity (half the players, rounded down). The game is original: write new card content yourself; don't copy existing commercial editions.

- `backend/`: Spring Boot **4.2** (Jakarta EE 11, **Jackson 3**: `tools.jackson.*`, not `com.fasterxml`), Java 21, Maven wrapper.
- `frontend/`: Next.js **16.5** (App Router, `cacheComponents` on), React 19, Tailwind 4, `@stomp/stompjs`. Read `frontend/AGENTS.md` first: this Next version differs from older ones, and its docs are bundled in `frontend/node_modules/next/dist/docs/`.

## Commands

The Java on `PATH` is 1.8. Point `JAVA_HOME` at JDK 21 (IntelliJ's is at `~/.jdks/ms-21.0.11`) before running Maven:

```bash
export JAVA_HOME="$HOME/.jdks/ms-21.0.11"
cd backend
./mvnw test                                    # all tests
./mvnw test -Dtest=GameEngineTest              # one class
./mvnw test -Dtest='GameEngineTest#tieLeadsToRevoteAmongTiedPlayersOnly'
./mvnw spring-boot:run                         # http://localhost:8080
```

```bash
cd frontend
npm run dev      # http://localhost:3000 (expects the backend on :8080, override with NEXT_PUBLIC_API_URL)
npm run lint
npm run build
```

To try the game alone, open 4+ windows (incognito windows or other browsers). Each window needs its own localStorage, so ordinary tabs of one browser profile share a player.

## Architecture

**All game rules live in `backend/.../game/GameEngine.java`**, which is plain Java with no Spring. It works on a `Room` passed in and moves the phase forward (`LOBBY → BRIEFING → REVEAL ⇄ VOTING → FINISHED`). The briefing ends when half the humans (rounded up) skip it; REVEAL goes one player at a time in join order; voting ends when every alive player has voted. Each of the three also ends on a 30 s deadline: `tick(room)` handles expired deadlines (revealing a card for a silent turn holder, counting only the cast votes) and moves the bots. The engine gets time from an injected `Clock`, so tests never sleep. It skips REVEAL when nobody has hidden cards left. A tie leads to one revote among the tied players, and a second tie eliminates nobody. Rule changes belong here and in `GameEngineTest`.

**Concurrency:** rooms live in memory in `RoomService`, with no database. All mutation goes through `RoomService.update(code, room -> ...)`, which holds that room's lock. Broadcasting happens inside the same lambda, so every client sees a consistent snapshot. `RoomService` has no messaging dependency on purpose: controllers call `RoomBroadcaster` themselves, which avoids a bean cycle with the WebSocket config. `GameClock` ticks every room twice a second through `RoomService.forEachRoom`, which locks but does not count as activity, so abandoned rooms still expire.

**Auth:** there are no accounts. `POST /api/rooms`, `POST /api/rooms/bots` (`{nickname, bots}`, 3-15, starts at once) and `POST /api/rooms/{code}/join` return `{code, playerId, playerToken}`. The browser opens the WebSocket at `/ws?token=...`. `TokenHandshakeInterceptor` checks the token during the HTTP handshake, answering 403 if it's bad, and `PlayerHandshakeHandler` makes a `PlayerPrincipal` (name = playerId) the session user. Keep this check at the handshake: with `setPreserveReceiveOrder(true)`, an exception thrown on STOMP CONNECT is only logged, and the client hangs without an ERROR frame. `AuthChannelInterceptor` only restricts SUBSCRIBE to the player's own room.

**STOMP destinations:**
- client → `/app/rooms/{code}/{start|skip-briefing|reveal|end-turn|vote|kick}` (`GameMessageController`). The acting player always comes from the principal, never from the message body. `end-turn` names the turn being ended, so a late press does nothing.
- `/app/rooms/{code}/snapshot`: a `@SubscribeMapping` that answers once with `{room, hand}` for the initial render.
- `/topic/rooms/{code}`: `PublicRoomView`. **This is the only path to the shared topic, and it is built only from revealed traits.** Never put `Player.traits()` into it directly. It sends seconds left, not a deadline timestamp, because a client's clock may be wrong. `GameFlowIntegrationTest` asserts that hidden cards don't leak.
- `/user/queue/private`: `PrivateHandView` (the player's own cards). `/user/queue/errors`: `GameException` messages for the player who caused them.

**Card content** is in `backend/src/main/resources/cards/deck.json`. Every trait type needs at least 16 cards (the maximum number of players); `GameEngine` refuses to start otherwise.

**Frontend:** `src/lib/useRoom.ts` owns the STOMP connection and state. `src/lib/session.ts` stores `{code, playerId, playerToken}` per room in localStorage, so a page refresh reconnects as the same player. `src/lib/types.ts` mirrors the backend view records; update both sides together. `/room/[code]/page.tsx` is a server component that wraps the client `RoomScreen` in `<Suspense>`, which `useParams` needs under `cacheComponents`.
