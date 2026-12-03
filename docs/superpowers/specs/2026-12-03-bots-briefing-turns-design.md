# Bots, catastrophe briefing and timed turns

Date: 2026-12-03. Size: a project (new rules, server clock, bots, three screens).

## Intent

A person can play alone against bots, every game opens with the story of the
catastrophe, and the table moves at a fixed pace: one player at a time, 30 seconds each.

## Rules (agreed with the user)

**Play with bots.** A separate button on the home screen, with a choice of how many
bots (at least 3, because a game needs 4 players).

**Briefing.** Every game starts with a 30-second text about what happened. It has a
Skip button. With other people it ends early once at least 50% of the players press
Skip; against bots, your one press is enough.

**Turns.** Players reveal one at a time. On your turn you have 30 seconds to reveal a
card and argue your case aloud. Skip ends the turn early. If you have not revealed
when the turn ends (time or Skip), the game reveals a card for you. Bots get turns too.
Voting stays all at once, with its own 30-second limit; a missed vote does not count.

## Details (proposed; correct any of these)

| Case | Behaviour |
|---|---|
| Bot count | 3 to 15, default 3. |
| Bot game | You and the bots only. It starts at once, with no lobby, and nobody can join. |
| "50% of players" | Half of the human players, rounded up: 4 or 3 players need 2, 5 need 3. The button shows the count, for example "Skip 1/2". |
| Turn order | Join order, the same every round, eliminated players left out. |
| Round 1 | The turn reveals Profession; the forced reveal does the same. |
| Forced reveal, later rounds | A random hidden card. |
| Nothing left to reveal | That player gets no turn. If nobody has hidden cards, go straight to voting. |
| Who may press Skip on a turn | The player whose turn it is. In a bot game you may also skip any bot's turn, even after you are voted out. |
| Bot behaviour | Reveals a random allowed card about 3 seconds into its turn and keeps the turn until the 30 seconds end or you press Skip. Votes for a random eligible player within a few seconds. |
| Bot names | From a fixed list, never equal to your nickname. Their files carry a "Bot" stamp. |
| Vote time runs out | The votes already cast are counted. With none at all, nobody leaves and the next round starts. Tie and revote rules are unchanged; a revote gets a fresh 30 seconds. |
| Early finish | Voting still ends as soon as everyone alive has voted. |
| Disconnected player | The clock keeps running; their turn is revealed for them. |
| Refresh in a bot game | The game keeps running and you return to its current state. |
| Host removes a player | As today. Removing the player whose turn it is passes the turn on. |
| Story text | Each of the 6 scenarios gets a new original story of about 60 to 100 words. Today the only text is one short sentence, too little for a briefing. |

## Screens

```
HOME                              BRIEFING
Nickname  ______                  CATASTROPHE: <title>           0:24
[Open a new file]                 <story, a paragraph or two>
Room code ______  [Join]          Duration · Supplies
──────────                        [Skip 1/2]
Bots [-] 3 [+]  [Play with bots]

BOARD (reveal)                    BOARD (vote)
ROUND 2 · Marta's turn   0:18     ROUND 2 · Vote                 0:27
[End turn]   (your turn)          waiting on 2
[Skip turn]  (a bot's turn)
```

The file of the player whose turn it is gets a visible "Speaking" mark. The Reveal
buttons are active only on your turn. The countdown is shown as digits; screen readers
hear turn changes, not every second.

## Approaches

| Approach | Trade-off |
|---|---|
| **A. Server clock with a one-second tick (chosen)** | The engine stores a deadline and takes a clock; a scheduler ticks every running room; bots are ordinary players moved by the same tick. Easy to test with a fake clock. Deadlines are accurate to about a second. |
| B. One scheduled task per deadline | Exact timing, but every early skip must cancel or ignore an old task, an easy source of double turns. |
| C. Timers in the browser | No server scheduler, but a closed or sleeping tab stalls the game and a player can cheat. |

Bots as separate network clients were dropped: they add connections and a second
program for no gain over moving them inside the server.

The user chose the rules; the technical approach is the builder's call.

## Constraints

- All rules stay in `GameEngine` (plain Java) with tests in `GameEngineTest`.
- The scheduler is a component outside `RoomService`, which keeps no messaging
  dependency. Ticking a room takes its lock, broadcasts inside it, and must not count
  as activity, so abandoned rooms are still removed after two hours.
- New phase `BRIEFING` between `LOBBY` and `REVEAL`.
- The public view adds the turn holder, the seconds left (not a server timestamp, so a
  wrong clock on a phone does no harm), the briefing skip count and a bot flag. It
  still carries no hidden cards.
- Skipping the briefing and ending a turn are separate messages. Ending a turn names
  whose turn it ends, so a late or double press cannot skip the next player.
- Existing dossier design rules hold: same colours and fonts, 44 px controls, no new
  animations, no new npm dependencies, English text.

## Non-goals and anti-goals

- No bots in rooms with other humans, no bot difficulty or chat, no settings for the
  30 seconds, no sound.
- A failure would be: a game that stalls because someone is away, a hidden card
  leaking, or a Skip press that skips more than one thing.

## Accepted cost

With many players rounds are long: 16 players take up to 8 minutes of turns. Against
15 bots you either wait or press Skip on each bot.

## Done means

Backend tests pass, `npm run lint` and `npm run build` pass, and one bot game and one
two-human game have been checked in the browser at desktop and phone width.

## Left to the builder

Class layout, exact wording of labels and bot names, and how far into its turn or the
vote each bot acts.
