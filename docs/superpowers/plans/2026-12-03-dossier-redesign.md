# Dossier Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle every Bunker screen as a civil defence archive: paper personnel files on a concrete desk.

**Architecture:** Design tokens and fonts live in `globals.css` and `layout.tsx`; a small set of primitives in `ui.tsx` carries the look; `PlayerFile` and `MyFile` are the two game-specific components. Data flow, props from `useRoom` and the server are untouched.

**Tech Stack:** Next.js 16.5 (App Router, `cacheComponents`), React 19, Tailwind CSS 4, `next/font/google`.

**Spec:** `docs/superpowers/specs/2026-12-03-dossier-redesign-design.md`

## Global Constraints

- Branch `dossier-redesign`. Commit after each task; never `git add .claude`; do not push.
- No new npm dependencies. No image downloads. No backend, `lib/` or `types.ts` changes.
- Text stays English.
- Colours: desk `#23241f`, paper `#e8dfc8`, manila `#c3a86b`, ink `#1f1d18`, faded `#55503f`, stamp `#9c2b1f`, approved `#2f5d43`.
- Fonts: `Big_Shoulders` (the spec's "Big Shoulders Display" under its current name), `Courier_Prime` (weights 400, 700), `Public_Sans`.
- Text contrast at least 4.5:1. `faded`, `stamp` and `approved` text only on paper; never fade a whole file with opacity.
- Square corners. Controls have a visible focus outline and `min-height: 44px`.
- Only two animations (card goes on record, stamp lands), both inside `@media (prefers-reduced-motion: no-preference)`.
- Read `frontend/AGENTS.md` and `node_modules/next/dist/docs/app/getting-started/fonts.md` before Task 1. If `next dev` rewrites `AGENTS.md`, commit that too.
- No frontend test runner exists and none is added. Each task is proved by `npm run lint`, `npm run build` (both exit 0, run in `frontend/`) and the named browser check.

## Review Focus

1. A 20-character nickname with no spaces: wraps inside its file, no sideways scroll at 375 px (Task 4).
2. The longest card texts in `deck.json`: wrap in full in hand and files, never truncated (Task 4).
3. Opened over plain HTTP on a LAN address, `navigator.clipboard` is missing: the button says "Copy the address bar" and nothing throws (Task 3).
4. You have been eliminated: your file is still readable, with no Reveal or Vote buttons (Task 4).
5. 16 players: all files and the results stay usable on a phone (Tasks 4, 5).

---

### Task 1: Theme and primitives

**Files:**
- Modify: `frontend/src/app/globals.css`, `frontend/src/app/layout.tsx`, `frontend/src/components/ui.tsx`

**Interfaces — Produces:**
- Tailwind colours `desk paper manila ink faded stamp approved`; font utilities `font-display font-typed font-sans`.
- CSS classes `.on-record`, `.stamp-land`, `.grain`.
- `Button(props: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: "primary" | "secondary" | "danger" })`
- `Sheet({ title?: ReactNode; children: ReactNode; className?: string })`: paper surface with a ruled heading.
- `Folder({ tab: ReactNode; children: ReactNode; className?: string })`: manila tab above a paper body.
- `TextInput(props: InputHTMLAttributes<HTMLInputElement> & { label: string })`: visible label bound with `useId`, input as a ruled line.
- `Stamp({ tone: "outside" | "inside" | "host"; children: ReactNode; className?: string })`: rotated bordered display text; `outside` is stamp red, others approved green.
- `Redacted()`: ink bar plus `sr-only` text "not revealed".
- `Panel` stays exported as an alias of `Sheet` until Task 5.

- [ ] **Step 1:** Add the tokens to `@theme`, replace `.hazard` with `.grain` (faint inline SVG noise or CSS gradient on the desk only), add the two animations.
- [ ] **Step 2:** Load the three fonts in `layout.tsx` as CSS variables; drop Geist.
- [ ] **Step 3:** Write the primitives with the signatures above. `secondary` and `danger` buttons are used on paper. `TextInput` requires `label`, so add one to each existing call: "Nickname", "Room code".
- [ ] **Step 4:** Run lint and build. Expected: exit 0.
- [ ] **Step 5:** Commit `Add dossier theme and primitives`.

### Task 2: Home, join by link and room header

**Files:**
- Modify: `frontend/src/app/page.tsx`, `frontend/src/components/RoomScreen.tsx`, `frontend/src/app/room/[code]/page.tsx`

**Interfaces — Consumes:** Task 1 primitives.

- [ ] **Step 1:** Home is one `Folder` with tab "BUNKER": the existing briefing sentence, `TextInput label="Nickname"`, button "Open a new file", then "Room code" with "Join". Handlers and disabled rules unchanged.
- [ ] **Step 2:** `JoinByLink` uses the same folder, tab "Room {code}", with the back link.
- [ ] **Step 3:** Restyle the room header (title, room code in `font-typed`, connection status, Leave), the loading, removed and Suspense fallback states, and the error toast (paper with stamp-red text, keeps `role="alert"`). Home errors get `role="alert"` too.
- [ ] **Step 4:** Lint and build. Browser check at 1280 and 375 px: `document.documentElement.scrollWidth <= innerWidth` is true; Tab reaches name, create, code, join with a visible outline; stopping the backend shows the "Can't reach the game server" note.
- [ ] **Step 5:** Commit `Restyle home, join and room header`.

### Task 3: Lobby

**Files:**
- Modify: `frontend/src/components/Lobby.tsx`

- [ ] **Step 1:** Sign-in sheet: numbered `<ol>` of survivors (online dot with its title, nickname, `Stamp tone="host"` "Host", "(you)", host-only Remove), room code large in `font-typed`, copy button, start button with the existing player-count message.
- [ ] **Step 2:** `copyLink` catches a missing or rejecting clipboard and shows "Copy the address bar" for 2 s.
- [ ] **Step 3:** Lint and build. Browser check: with `Object.defineProperty(navigator,"clipboard",{value:undefined})`, clicking copy shows that label and the console has no error.
- [ ] **Step 4:** Commit `Restyle lobby as a sign-in sheet`.

### Task 4: Game board

**Files:**
- Create: `frontend/src/components/PlayerFile.tsx`, `frontend/src/components/MyFile.tsx`
- Modify: `frontend/src/components/GameBoard.tsx`

**Interfaces — Produces:**
- `PlayerFile({ player: PublicPlayer; fileNo: number; isMe: boolean; status?: string; stamp?: "outside" | "inside"; footer?: ReactNode })`: lists all seven `TRAITS` in order; a missing trait renders `Redacted`; a present one is `font-typed` with `.on-record`. `fileNo` is the 1-based position in `room.players`, shown as "File 03".
- `MyFile({ cards: Card[]; canReveal: boolean; round: number; onReveal: (t: TraitType) => void })`: a grid of seven cards marked "Hidden" or "On record"; the Reveal button follows today's rule `canReveal && !card.revealed && (round > 1 || card.type === "PROFESSION")`.

- [ ] **Step 1:** Write both components. Nicknames and card texts use `break-words` and `min-w-0`.
- [ ] **Step 2:** Rebuild `GameBoard`. DOM order: instruction banner, `MyFile`, player files, scenario memo, log sheet; from `lg` the memo and log form a right column. Keep `PhaseBanner` texts, vote eligibility, status words, last tally, and the remove `confirm`.
- [ ] **Step 3:** Lint and build. Expected: exit 0.
- [ ] **Step 4:** Browser check with bots (Task 6, Step 1), including one 20-character nickname `WWWWWWWWWWWWWWWWWWWW` and a 16-player room: no sideways scroll at 375 px; no element with a card text has `scrollWidth > clientWidth`; after being voted out there are no Reveal or Vote buttons.
- [ ] **Step 5:** Commit `Restyle game board as personnel files`.

### Task 5: Results

**Files:**
- Modify: `frontend/src/components/Results.tsx`, `frontend/src/components/ui.tsx`

**Interfaces — Consumes:** `PlayerFile`, `Stamp`, `Sheet`.

- [ ] **Step 1:** Verdict sheet with today's texts, groups "Inside the bunker (n)" and "Left outside (n)" as `PlayerFile`s stamped `inside` / `outside`, then the numbered log. `fileNo` matches the game board.
- [ ] **Step 2:** Remove the `Panel` alias and any remaining use.
- [ ] **Step 3:** Lint and build. Browser check: finish a bot game; every file shows seven texts and no redaction; no sideways scroll at 375 px.
- [ ] **Step 4:** Commit `Restyle results`.

### Task 6: Full play-through

**Files:**
- Create outside the repo: `bots.mjs` in the session scratchpad
- Modify: `PROJECT_SUMMARY.md` (the manual play-through line and the new look)

- [ ] **Step 1:** `bots.mjs CODE COUNT` joins COUNT players over REST, connects each with `@stomp/stompjs` (loaded through `createRequire` from `frontend/package.json`), reveals when due (Profession in round 1, else first hidden card) and votes for the first eligible other player. Write it before Task 4's browser check. Start the backend with `JAVA_HOME=$HOME/.jdks/ms-21.0.11`.
- [ ] **Step 2:** Play one full 4-player game with 3 bots: create in the browser, start, reveal, vote, reach results. Screenshot home, lobby, board and results at 1280 and 375 px.
- [ ] **Step 3:** Check reduced motion (rules sit inside the media query) and console: no errors.
- [ ] **Step 4:** Run `npm run lint`, `npm run build`, then update `PROJECT_SUMMARY.md`.
- [ ] **Step 5:** Commit `Record dossier redesign play-through`.
