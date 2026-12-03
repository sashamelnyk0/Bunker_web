"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Button, Folder, TextInput } from "@/components/ui";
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

        {error && (
          <p role="alert" className="mt-4 border-l-4 border-stamp pl-3 font-semibold text-stamp">
            {error}
          </p>
        )}
      </Folder>
    </main>
  );
}
