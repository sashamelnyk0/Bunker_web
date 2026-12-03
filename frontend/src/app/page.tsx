"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Button, Panel, TextInput } from "@/components/ui";
import { createRoom, joinRoom } from "@/lib/api";
import { saveSession } from "@/lib/session";

export default function Home() {
  const router = useRouter();
  const [nickname, setNickname] = useState("");
  const [code, setCode] = useState("");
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
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center gap-6 p-6">
      <header className="text-center">
        <h1 className="font-mono text-5xl font-bold tracking-[0.3em] text-amber-400">BUNKER</h1>
        <p className="mt-3 text-stone-400">
          The world is ending. The bunker has room for only half of you. Reveal who you are, argue your case, and vote.
        </p>
      </header>

      <Panel title="Your name">
        <TextInput
          value={nickname}
          maxLength={20}
          placeholder="Nickname"
          onChange={(e) => setNickname(e.target.value)}
          autoFocus
        />
      </Panel>

      <Panel title="New game">
        <Button className="w-full" disabled={!hasName || busy} onClick={() => enter(() => createRoom(nickname))}>
          Create room
        </Button>
      </Panel>

      <Panel title="Join a game">
        <form
          className="flex gap-2"
          onSubmit={(e) => {
            e.preventDefault();
            void enter(() => joinRoom(code, nickname));
          }}
        >
          <TextInput
            value={code}
            maxLength={6}
            placeholder="Room code"
            onChange={(e) => setCode(e.target.value.toUpperCase())}
            className="font-mono uppercase"
          />
          <Button type="submit" variant="secondary" disabled={!hasName || code.length !== 6 || busy}>
            Join
          </Button>
        </form>
      </Panel>

      {error && <p className="rounded border border-red-900 bg-red-950/60 p-3 text-sm text-red-300">{error}</p>}
    </main>
  );
}
