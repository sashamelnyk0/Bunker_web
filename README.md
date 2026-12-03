# Bunker

A web party game of survival and persuasion. A catastrophe has struck, and the
bunker has beds for only half of you. Reveal who you are one card at a time, argue
your case, and vote on who stays outside.

Play with friends by sharing a room code, or alone against bots. All card texts and
catastrophes are original content written for this project.

## Features

- **Rooms by code or link**, with no accounts or sign-up
- **4 to 16 players**, or one person against 3 to 15 bots
- **A catastrophe briefing** that opens every game, with a vote to skip it
- **Timed turns**: players speak one at a time, 30 seconds each
- **Secret hands**: other players only ever receive the cards you have revealed
- **Reconnects**: refresh the page and you are back in your seat
- Works on a laptop or a phone, styled as a civil defence archive

## How to play

1. Create a room and invite at least three others, or press **Play with bots**.
2. Read the briefing. It lasts 30 seconds and ends early when half of the players
   (rounded up) press **Skip**. Against bots, your one press is enough.
3. Everyone gets 7 hidden cards: Profession, Biology, Health, Hobby, Phobia,
   Baggage and Fact.
4. **Turns.** On your turn you have 30 seconds to reveal a card and argue why you
   deserve a bed. In round 1 it is your Profession; later it is any hidden card. If
   you reveal nothing, the game reveals a card for you.
5. **Vote.** You have 30 seconds to vote someone out. You can't vote for yourself,
   and only the votes cast are counted.
6. A tie leads to one revote among the tied players. A second tie means nobody
   leaves.
7. The game ends when the survivors fit the bunker, which holds half of the players,
   rounded down. Then every card is shown.

The host can remove a player who has left. The game has no chat or voice, so talk in
person or over a call.

## Tech stack

| Part | Technology |
|------|------------|
| Backend | Java 21, Spring Boot 4.2 (Web MVC, WebSocket/STOMP), Maven wrapper |
| Frontend | Next.js 16.5 (App Router), React 19, TypeScript, Tailwind CSS 4, `@stomp/stompjs` |
| Storage | In memory, no database |

## Getting started

You need **JDK 21** and **Node.js 20.9 or newer**. Start the backend and the frontend
in two terminals.

### Backend (http://localhost:8080)

If `java -version` does not show 21, point `JAVA_HOME` at a JDK 21 first.

```bash
cd backend
./mvnw spring-boot:run
```

On Windows PowerShell:

```powershell
cd backend
$env:JAVA_HOME="C:\path\to\jdk-21"
.\mvnw spring-boot:run
```

### Frontend (http://localhost:3000)

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:3000.

To try a game with several players on one computer, use separate browsers or
incognito windows. Ordinary tabs of one browser profile share a player.

## Configuration

| Setting | Where | Default |
|---------|-------|---------|
| `NEXT_PUBLIC_API_URL` | Frontend environment variable, read at build time | `http://localhost:8080` |
| `bunker.allowed-origins` | `backend/src/main/resources/application.properties`, comma-separated | `http://localhost:3000` |

If you serve the game from another address, set both.

## Tests and checks

```bash
cd backend && ./mvnw test
```

```bash
cd frontend && npm run lint && npm run build
```

The backend tests cover the game rules and play games over real HTTP and WebSocket
connections.

## How it works

```
backend/    Spring Boot server
frontend/   Next.js web app
docs/       design documents and implementation plans
```

- All game rules live in `GameEngine`, plain Java with no Spring, so they are easy to
  test.
- The server owns the clock. It moves expired turns and votes on and plays the bots,
  so a closed browser tab cannot stall a game.
- The browser creates or joins a room over REST, then plays over a STOMP WebSocket.
  The server identifies the player from a secret token, never from message content.
- Card texts and catastrophes are in
  [`backend/src/main/resources/cards/deck.json`](backend/src/main/resources/cards/deck.json).
  Each card type needs at least 16 entries.

More detail is in [PROJECT_SUMMARY.md](PROJECT_SUMMARY.md).

## Known limitations

- Rooms live in memory, so restarting the backend ends all games.
- There are no accounts, chat or saved game history.
- There is no limit on how many games can be created. Add one before putting the
  server on the public internet.
