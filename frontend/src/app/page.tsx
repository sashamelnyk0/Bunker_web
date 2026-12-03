"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Button, Folder, TextInput } from "@/components/ui";
import { createBotGame, createRoom, joinRoom } from "@/lib/api";
import { saveSession } from "@/lib/session";

const MIN_BOTS = 3;
const MAX_BOTS = 15;

export default function Home() {
  const router = useRouter();
  const [nickname, setNickname] = useState("");
  const [code, setCode] = useState("");
  const [bots, setBots] = useState(MIN_BOTS);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function enter(action: () => ReturnType<typeof createRoom>) {
    setBusy(true);
    setError(null);
    try {
      const session = await action();
      saveSession(session);
      router.push(`/room/${session.code}`);
    } catch (e) {
      setError((e as Error).message);
      setBusy(false);
    }
  }

  const hasName = nickname.trim().length > 0;

  return (
    <main className="mx-auto flex w-full max-w-lg flex-1 flex-col justify-center p-4 sm:p-6">
      <Folder tab={<h1 className="text-6xl sm:text-7xl">Bunker</h1>}>
        <p className="text-lg leading-snug">
          The world is ending. The bunker has room for only half of you. Reveal who you are, argue your case, and vote.
        </p>

        <div className="mt-6">
          <TextInput label="Nickname" value={nickname} maxLength={20} onChange={(e) => setNickname(e.target.value)} autoFocus />
        </div>

        <Button className="mt-4 w-full" disabled={!hasName || busy} onClick={() => enter(() => createRoom(nickname))}>
          Open a new file
        </Button>

        <form
          className="mt-6 flex items-end gap-3 border-t border-dashed border-ink/50 pt-4"
          onSubmit={(e) => {
            e.preventDefault();
            void enter(() => joinRoom(code, nickname));
          }}
        >
          <TextInput label="Room code" value={code} maxLength={6} onChange={(e) => setCode(e.target.value.toUpperCase())} className="uppercase tracking-[0.3em]" />
          <Button type="submit" variant="secondary" disabled={!hasName || code.length !== 6 || busy}>
            Join
          </Button>
        </form>

        <div className="mt-6 flex flex-wrap items-end justify-between gap-3 border-t border-dashed border-ink/50 pt-4">
          <div role="group" aria-label="Number of bots">
            <p className="text-sm font-semibold text-faded">Bots</p>
            <div className="flex items-center gap-2">
              <Button variant="secondary" className="w-11" aria-label="Fewer bots" disabled={bots <= MIN_BOTS} onClick={() => setBots(bots - 1)}>
                −
              </Button>
              <output aria-live="polite" className="w-8 text-center font-typed text-2xl font-bold">
                {bots}
              </output>
              <Button variant="secondary" className="w-11" aria-label="More bots" disabled={bots >= MAX_BOTS} onClick={() => setBots(bots + 1)}>
                +
              </Button>
            </div>
          </div>
          <Button variant="secondary" disabled={!hasName || busy} onClick={() => enter(() => createBotGame(nickname, bots))}>
            Play with bots
          </Button>
        </div>

        {error && (
          <p role="alert" className="mt-4 border-l-4 border-stamp pl-3 font-semibold text-stamp">
            {error}
          </p>
        )}
      </Folder>
    </main>
  );
}
