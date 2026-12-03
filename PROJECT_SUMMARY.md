# Bunker: project summary

This is a summary of what was built in this repository, how it fits together, and what's left.

## The game

Bunker is a web party game of survival and persuasion. A disaster has struck, and the bunker only has room for half of the players. Each player is dealt 7 hidden character cards. Every round, each player reveals one card and argues for their place, then everyone votes someone out. The game ends when the survivors fit the bunker.

All card texts and scenarios are original content written for this project.

## Tech stack

| Part | Technology |
|------|------------|
| Backend | Java 21, Spring Boot 4.2 (Web MVC, WebSocket/STOMP, Validation), Maven wrapper |
| Frontend | Next.js 16.5 (App Router), React 19, TypeScript, Tailwind CSS 4, `@stomp/stompjs` |
| Real-time | STOMP over WebSocket, using Spring's in-memory broker |
| Storage | In memory (no database in the MVP) |

## What was done, step by step

Each step is one git commit.

1. **Scaffold** (`51879c8`): generated the Spring Boot backend in `backend/` and the Next.js app in `frontend/`.
2. **Game engine** (`40c3426`)
   - `GameEngine` holds all the rules as plain Java with no Spring, so it's easy to test.
   - Model classes: `Room`, `Player`, `TraitType`, `Phase`, `Scenario`, `CardDeck`.
   - `cards/deck.json` holds 20 original cards for each of the 7 trait types, plus 6 disaster scenarios.
   - 19 unit tests (`GameEngineTest`).
3. **Server and real-time layer** (`2da0273`)
   - `RoomService` keeps rooms in memory with 6-letter codes, locks each room for every change, and removes rooms idle for 2 hours.
   - REST endpoints create and join rooms.
   - STOMP messages carry player actions (start, reveal, vote, kick). Each player also gets a snapshot of the current state when they subscribe.
   - The player's token is checked during the WebSocket handshake, and a player can only subscribe to their own room.
   - `GameFlowIntegrationTest` plays a full game with 4 real STOMP clients, and checks that a bad token is rejected.
4. **Frontend** (`504e757`)
   - Home page: create a room or join one by code.
   - Lobby: player list, invite link, and a Start button for the host.
   - Game board: your cards with Reveal buttons, the player cards, voting, the scenario and a game log.
   - Results screen: who got into the bunker, with every card shown.
   - Joining from a shared link works, and a page refresh reconnects as the same player.
5. **Documentation** (`918971d`): `CLAUDE.md` with the commands and the architecture.
6. **Cleanup** (`5f7b213`, `5750aaf`): removed the IntelliJ template and the unused scaffold files, and excluded `.idea/` from git.
7. **Published** to GitHub: https://github.com/sashamelnyk0/Bunker_web (branch `main`).

## Game rules as implemented

- 4–16 players. The bunker has room for half of them, rounded down.
- Card types: Profession, Biology, Health, Hobby, Phobia, Baggage, Fact.
- Every game opens with a 30-second briefing about the catastrophe. It ends early when half the human players (rounded up) press Skip.
- Players reveal **one at a time**, with 30 seconds each. Ending a turn (Skip or time) without revealing reveals a card for you.
- Voting has its own 30 seconds; only the votes cast count, and with none nobody leaves.
- **Play with bots:** one person and 3–15 bots. You can skip a bot's turn.
- **Round 1:** everyone reveals their Profession. **Later rounds:** each player picks any one hidden card to reveal.
- When everyone alive has revealed, voting starts. Players can't vote for themselves, and each player votes once.
- The player with the most votes is out. On a **tie**, there's one revote among the tied players only. If that ties too, **nobody** leaves this round.
- Players with nothing left to reveal skip the reveal step.
- The host can remove a player who left, from the lobby or during the game, so the game doesn't get stuck waiting for them.
- When the survivors fit the bunker, the game ends and all cards are shown.

## Look

The frontend is styled as a civil defence archive: paper personnel files on a concrete desk, blacked-out hidden traits and INSIDE / OUTSIDE stamps. See `docs/superpowers/specs/2026-12-03-dossier-redesign-design.md`.

## How it works

```
Browser (Next.js)                         Spring Boot
─────────────────                         ───────────
POST /api/rooms {nickname}          ──►   RoomController → RoomService
   ◄── {code, playerId, playerToken}

WebSocket /ws?token=…               ──►   TokenHandshakeInterceptor (bad token → 403)
SUBSCRIBE /topic/rooms/{code}             public room state (revealed cards only)
SUBSCRIBE /user/queue/private             your own hand
SUBSCRIBE /user/queue/errors              rule-violation messages, only to you
SUBSCRIBE /app/rooms/{code}/snapshot      the current state, once

SEND /app/rooms/{code}/reveal|vote|…  ──► GameMessageController
                                          (GameClock ticks rooms for timers and bots)
                                          → RoomService.update (locks the room)
                                          → GameEngine (rules)
                                          → RoomBroadcaster (pushes new state)
```

**Key decisions:**

- **Hidden cards can't leak.** The public state is built by one mapper (`PublicRoomView`), which uses only revealed cards. The integration test checks this.
- **The server decides who is acting.** It identifies the player from the connection's token, never from data in the message.
- **Bad tokens are rejected at the handshake, not on the STOMP CONNECT frame.** With ordered message processing, a CONNECT rejection never reaches the client, so the page would hang forever.
- **Spring Boot 4.2 instead of 3.x**, because 3.x is no longer offered by the Spring project generator (start.spring.io).

## Verification

- Backend: **51 tests pass** (44 engine tests, 4 integration tests, 2 room service tests, 1 Spring context test).
- Bots and timers check (2026-12-03): games against 3 and 15 bots played to the results in the built-in browser, at desktop and 375 px width; with four humans (three scripted) the briefing showed "Skip 0/2", then "Waiting 1/2", and the second press opened round 1.
- Frontend: `npm run lint` and `npm run build` pass.
- Smoke test against the live servers: 4 bots played a full game through the frontend's STOMP client. The bad token was rejected, the non-host's start was refused, and every card was shown at the end.
- Redesign check (2026-12-03): 4-player and 16-player games played in the built-in browser against bot players on a production build, at desktop and 375 px width.
- **Not yet done:** a play-through with several people in real browsers.

## How to run

```bash
# Backend (needs JDK 21; the java on PATH here is 1.8)
export JAVA_HOME="$HOME/.jdks/ms-21.0.11"
cd backend && ./mvnw spring-boot:run        # http://localhost:8080

# Frontend
cd frontend && npm install && npm run dev   # http://localhost:3000
```

Open 4 or more browser windows (incognito windows or different browsers) to play alone. Tabs of one browser profile share a player.

## Known limitations

- Rooms live in memory, so restarting the backend ends all games.
- There are no accounts or saved game history.
- There's no built-in chat or voice; players are expected to talk on Discord or Telegram.
- Someone who left stays in the game until voted out or removed by the host; their turns just time out.
- With 16 players a round of turns takes up to 8 minutes.

## Possible next steps

- Special action cards (swap a card, protect a player, etc.)
- More card decks and scenarios, and custom decks
- Accounts and game history (PostgreSQL)
- Deployment (backend + frontend, with `bunker.allowed-origins` and `NEXT_PUBLIC_API_URL` set)
