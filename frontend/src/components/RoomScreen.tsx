"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { joinRoom } from "@/lib/api";
import { clearSession, saveSession, useSession } from "@/lib/session";
import type { Session } from "@/lib/types";
import { useRoom } from "@/lib/useRoom";
import { Button, Folder, Sheet, TextInput } from "./ui";
import Briefing from "./Briefing";
import Lobby from "./Lobby";
import GameBoard from "./GameBoard";
import Results from "./Results";

export default function RoomScreen() {
  const { code: rawCode } = useParams<{ code: string }>();
  const code = rawCode.toUpperCase();
  const session = useSession(code);

  if (session === undefined) {
    return null; // first render on the server: localStorage isn't available yet
  }
  if (session === null) {
    return <JoinByLink code={code} />;
  }
  // A new token (e.g. re-joined) gets a fresh connection and fresh state.
  return <RoomGame key={session.playerToken} session={session} />;
}

/** Someone opened a shared room link without having joined yet. */
function JoinByLink({ code }: { code: string }) {
  const [nickname, setNickname] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  return (
    <main className="mx-auto flex w-full max-w-lg flex-1 flex-col justify-center gap-4 p-4 sm:p-6">
      <Folder tab={<h1>Room {code}</h1>}>
        <form
          className="flex items-end gap-3"
          onSubmit={async (e) => {
            e.preventDefault();
            setBusy(true);
            try {
              saveSession(await joinRoom(code, nickname));
            } catch (err) {
              setError((err as Error).message);
              setBusy(false);
            }
          }}
        >
          <TextInput label="Nickname" value={nickname} maxLength={20} onChange={(e) => setNickname(e.target.value)} autoFocus />
          <Button type="submit" disabled={!nickname.trim() || busy}>
            Join
          </Button>
        </form>
        {error && (
          <p role="alert" className="mt-4 border-l-4 border-stamp pl-3 font-semibold text-stamp">
            {error}
          </p>
        )}
      </Folder>
      <Link href="/" className="text-center underline underline-offset-4 hover:text-manila">
        ← Back to start
      </Link>
    </main>
  );
}

function RoomGame({ session }: { session: Session }) {
  const router = useRouter();
  const game = useRoom(session);
  const { room, hand, status, error } = game;
  const removed = room !== null && !room.players.some((p) => p.id === session.playerId);

  function leave() {
    clearSession(session.code);
    router.push("/");
  }

  return (
    <main className="mx-auto flex w-full max-w-6xl flex-1 flex-col gap-4 p-4 sm:p-6">
      <header className="flex flex-wrap items-center justify-between gap-3 border-b-2 border-paper/30 pb-3">
        <div className="flex flex-wrap items-baseline gap-x-4">
          <Link href="/" className="font-display text-4xl font-black uppercase tracking-wide text-manila">
            Bunker
          </Link>
          <span>
            Room <span className="font-typed text-xl font-bold tracking-widest">{session.code}</span>
          </span>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          {status !== "connected" && (
            <span role="status" className="text-manila">
              {status === "connecting" ? "Connecting…" : "Connection lost, reconnecting…"}
            </span>
          )}
          <Button onClick={leave}>Leave</Button>
        </div>
      </header>

      {!room || !hand ? (
        <p>
          Loading the room… If this takes long, the room may have expired.{" "}
          <button className="min-h-11 underline underline-offset-4 hover:text-manila" onClick={leave}>
            Start over
          </button>
        </p>
      ) : removed ? (
        <Sheet title="Removed" className="max-w-lg">
          <p className="mb-3">The host removed you from this room.</p>
          <Button onClick={leave}>Back to start</Button>
        </Sheet>
      ) : room.phase === "LOBBY" ? (
        <Lobby room={room} me={session.playerId} onStart={game.start} onKick={game.kick} />
      ) : room.phase === "BRIEFING" ? (
        <Briefing room={room} me={session.playerId} onSkip={game.skipBriefing} />
      ) : room.phase === "FINISHED" ? (
        <Results room={room} me={session.playerId} />
      ) : (
        <GameBoard room={room} hand={hand} me={session.playerId} onReveal={game.reveal} onVote={game.vote} onKick={game.kick} onEndTurn={game.endTurn} />
      )}

      {error && (
        <div role="alert" className="paper-shadow fixed inset-x-0 bottom-6 z-10 mx-auto w-fit max-w-[90vw] border-l-8 border-stamp bg-paper px-4 py-3 font-semibold text-stamp">
          {error}
        </div>
      )}
    </main>
  );
}
