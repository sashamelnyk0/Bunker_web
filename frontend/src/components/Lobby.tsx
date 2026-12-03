"use client";

import { useState } from "react";
import type { PublicRoom } from "@/lib/types";
import { Button, Panel } from "./ui";

const MIN_PLAYERS = 4;
const MAX_PLAYERS = 16;

interface Props {
  room: PublicRoom;
  me: string;
  onStart: () => void;
  onKick: (playerId: string) => void;
}

export default function Lobby({ room, me, onStart, onKick }: Props) {
  const [copied, setCopied] = useState(false);
  const isHost = room.hostId === me;
  const count = room.players.length;

  async function copyLink() {
    await navigator.clipboard.writeText(window.location.href);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  }

  return (
    <div className="grid gap-4 md:grid-cols-[2fr_1fr]">
      <Panel title={`Survivors gathering (${count}/${MAX_PLAYERS})`}>
        <ul className="divide-y divide-stone-800">
          {room.players.map((p) => (
            <li key={p.id} className="flex items-center justify-between py-2">
              <span className="flex items-center gap-2">
                <span className={`h-2 w-2 rounded-full ${p.connected ? "bg-emerald-400" : "bg-stone-600"}`} title={p.connected ? "Online" : "Offline"} />
                {p.nickname}
                {p.id === room.hostId && <span className="font-mono text-xs text-amber-400">HOST</span>}
                {p.id === me && <span className="text-xs text-stone-500">(you)</span>}
              </span>
              {isHost && p.id !== me && (
                <button className="text-xs text-stone-500 hover:text-red-300" onClick={() => onKick(p.id)}>
                  Remove
                </button>
              )}
            </li>
          ))}
        </ul>
      </Panel>

      <div className="flex flex-col gap-4">
        <Panel title="Invite">
          <p className="mb-3 text-sm text-stone-400">Share the room code or the link with your friends.</p>
          <p className="mb-3 text-center font-mono text-4xl tracking-[0.3em] text-stone-100">{room.code}</p>
          <Button variant="secondary" className="w-full" onClick={copyLink}>
            {copied ? "Link copied!" : "Copy invite link"}
          </Button>
        </Panel>

        <Panel title="Ready?">
          {isHost ? (
            <>
              <Button className="w-full" disabled={count < MIN_PLAYERS} onClick={onStart}>
                Close the doors and start
              </Button>
              {count < MIN_PLAYERS && (
                <p className="mt-2 text-sm text-stone-500">Need at least {MIN_PLAYERS} players ({MIN_PLAYERS - count} more).</p>
              )}
            </>
          ) : (
            <p className="text-sm text-stone-400">Waiting for the host to start the game…</p>
          )}
        </Panel>
      </div>
    </div>
  );
}
