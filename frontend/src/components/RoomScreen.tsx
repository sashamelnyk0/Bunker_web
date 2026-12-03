"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { joinRoom } from "@/lib/api";
import { clearSession, saveSession, useSession } from "@/lib/session";
import type { Session } from "@/lib/types";
import { useRoom } from "@/lib/useRoom";
import { Button, Panel, TextInput } from "./ui";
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
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center gap-4 p-6">
      <Panel title={`Join room ${code}`}>
        <form
          className="flex gap-2"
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
          <TextInput value={nickname} maxLength={20} placeholder="Nickname" onChange={(e) => setNickname(e.target.value)} autoFocus />
          <Button type="submit" disabled={!nickname.trim() || busy}>
            Join
          </Button>
        </form>
      </Panel>
      {error && <p className="text-sm text-red-300">{error}</p>}
      <Link href="/" className="text-center text-sm text-stone-500 hover:text-amber-300">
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
      <header className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-baseline gap-4">
          <Link href="/" className="font-mono text-2xl font-bold tracking-[0.3em] text-amber-400">
            BUNKER
          </Link>
          <span className="font-mono text-sm text-stone-400">
            Room <span className="text-stone-100">{session.code}</span>
          </span>
        </div>
        <div className="flex items-center gap-3">
          {status !== "connected" && (
            <span className="animate-pulse text-sm text-amber-300">
              {status === "connecting" ? "Connecting…" : "Connection lost, reconnecting…"}
            </span>
          )}
          <Button variant="secondary" onClick={leave}>
            Leave
          </Button>
        </div>
      </header>

      {!room || !hand ? (
        <p className="text-stone-500">
          Loading the room… If this takes long, the room may have expired. <button className="underline" onClick={leave}>Start over</button>
        </p>
      ) : removed ? (
        <Panel title="Removed">
          <p className="mb-3 text-stone-300">The host removed you from this room.</p>
          <Button onClick={leave}>Back to start</Button>
        </Panel>
      ) : room.phase === "LOBBY" ? (
        <Lobby room={room} me={session.playerId} onStart={game.start} onKick={game.kick} />
      ) : room.phase === "FINISHED" ? (
        <Results room={room} me={session.playerId} />
      ) : (
        <GameBoard room={room} hand={hand} me={session.playerId} onReveal={game.reveal} onVote={game.vote} onKick={game.kick} />
      )}

      {error && (
        <div role="alert" className="fixed inset-x-0 bottom-6 mx-auto w-fit max-w-[90vw] rounded border border-red-800 bg-red-950 px-4 py-3 text-sm text-red-200 shadow-lg">
          {error}
        </div>
      )}
    </main>
  );
}
