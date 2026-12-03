# Bunker frontend redesign: civil defence dossier

Date: 2026-12-03. Size: a project (every screen changes; no backend work).

## Intent

The current frontend looks generated: identical dark rounded panels, tiny amber
uppercase titles, hidden cards shown as list rows, and the starter font. It should
look designed for this game. The chosen world is a civil defence archive: players
are personnel files on a concrete desk, and someone has to be stamped OUTSIDE.

## Goals

- Every screen (home, join by link, lobby, game board, results) belongs to the same world.
- Your 7 hidden cards read as cards, and revealing one feels like an event.
- Who is in, who is out, what to do now and who we wait for are readable at a glance.
- Works on a phone (375 px) as well as a laptop.

## Non-goals

- No change to game rules, backend, STOMP destinations, `types.ts` or session handling.
- No translation (text stays English), no sound, no new features.

## Anti-goals

- Paper texture or "aged" effects that make text harder to read.
- Decoration with no meaning: fake barcodes, random serial numbers, blinking lights.
- Swapping one template look for another: not every block is a box with a small uppercase title.

## Approaches

| Approach | Trade-off |
|---|---|
| **A. Civil defence dossier (chosen)** | Fits hidden personal cards best; paper surfaces need care to stay readable. |
| B. Blast door: painted steel, stencil, warning lights | Closest to today, so the change would feel small. |
| C. Control room terminal | Simplest, but a familiar look that easily reads as generated again. |

The user picked A.

## Look

| Token | Value | Use |
|---|---|---|
| desk | `#23241f` | page background (dark concrete) |
| paper | `#e8dfc8` | files and cards |
| manila | `#c3a86b` | folder tabs, primary button |
| ink | `#1f1d18` | text on paper |
| faded | `#55503f` | secondary text on paper |
| stamp | `#9c2b1f` | OUTSIDE stamp, vote, errors |
| approved | `#2f5d43` | INSIDE stamp, online |

Text must reach 4.5:1 contrast on its surface.

Type, loaded with `next/font/google`: **Big Shoulders Display** for headings and
stamps, **Courier Prime** for typed card values and the room code, **Public Sans**
for instructions, buttons and long text.

Surfaces are square-cornered paper with a slight shadow. Grain is a very faint CSS
or inline SVG layer; no image downloads.

## Screens

**Home and join by link.** One folder on the desk: title on the tab, a short
briefing, a "name" line to fill in, then "Open a new file" (create) or a room code
with "Join". Join by link is the same folder with only the name line.

**Lobby.** A sign-in sheet: numbered rows of survivors, HOST marked by a stamp,
the room code large with "Copy invite link", and the host's start button.

**Game board.**

```
ROUND 2 · REVEAL        5 alive · 3 seats · waiting on 2
Choose one of your hidden cards to reveal.

┌ FILE 01  MARTA ───────┐ ┌ FILE 02  OLEH ────────┐   ┌ CATASTROPHE ─┐
│ Profession  Welder    │ │ Profession  Nurse     │   │ memo sheet   │
│ Health      ████████  │ │ Health      Asthma    │   ├ LOG ─────────┤
│            [VOTE OUT] │ │            [VOTE OUT] │   │ typed lines  │
└───────────────────────┘ └───────────────────────┘   └──────────────┘

YOUR FILE:  [Profession] [Biology ▒] [Health ▒] [Hobby ▒] ... [Reveal]
```

- Each player file always lists all 7 traits; unrevealed ones are black redaction
  bars (with hidden text "not revealed" for screen readers).
- Your own hand is a strip of 7 cards, placed above the other files, not in the
  sidebar. Each shows its text to you and is marked HIDDEN or ON RECORD.
- Eliminated players keep a legible file with an OUTSIDE stamp.
- The scenario is a memo; the log is a typed sheet. On a phone the order is:
  instruction, your file, players, memo, log.

**Results.** Two groups, INSIDE and OUTSIDE, each file stamped, with all cards
shown and the log below.

## Behaviour

- Motion is limited to two moments: a card turning "on record", and a stamp landing.
  Both are CSS only and off under `prefers-reduced-motion`.
- All current actions, disabled states, the host's remove confirmation, connection
  status and error messages stay.
- Buttons are real buttons with visible focus outlines and at least 44 px touch height.

## Skills

`ui-ux-pro-max` guides accessibility, type and motion. From `design-taste-frontend`
only its anti-generic advice applies; its page rules (photos, one section per
screen) and its build gate are for company websites and are not used.

## Constraints

- Next.js 16.5 with `cacheComponents`; read the bundled docs before changing fonts
  or layout (`frontend/AGENTS.md`). Tailwind 4 tokens go in `globals.css`.
- No new npm dependencies.
- Done means `npm run lint` and `npm run build` pass, and a 4-player game has been
  played through in the browser with screenshots at desktop and phone width.

## Left to the builder

Exact spacing, shadow and grain strength, component split, and wording of small labels.
