"use client";

import { useState } from "react";
import type { PublicRoom } from "@/lib/types";
import { Button, Sheet, Stamp } from "./ui";

const MIN_PLAYERS = 4;
const MAX_PLAYERS = 16;

interface Props {
  room: PublicRoom;
  me: string;
  onStart: () => void;
  onKick: (playerId: string) => void;
}

export default function Lobby({ room, me, onStart, onKick }: Props) {
  const [copyLabel, setCopyLabel] = useState("Copy invite link");
  const isHost = room.hostId === me;
  const count = room.players.length;

  async function copyLink() {
    let label = "Link copied!";
    try {
      // navigator.clipboard only exists on https and localhost.
      await navigator.clipboard.writeText(window.location.href);
    } catch {
      label = "Copy the address bar";
    }
    setCopyLabel(label);
    setTimeout(() => setCopyLabel("Copy invite link"), 2000);
  }

  return (
    <div className="grid items-start gap-4 md:grid-cols-[3fr_2fr]">
      <Sheet title={`Survivors gathering (${count}/${MAX_PLAYERS})`}>
        <ol>
          {room.players.map((p, i) => (
            <li key={p.id} className="flex min-h-13 items-center gap-3 border-b border-ink/30 py-1">
              <span className="w-7 shrink-0 font-typed text-faded">{String(i + 1).padStart(2, "0")}</span>
              <span
                className={`h-3 w-3 shrink-0 rounded-full border-2 ${p.connected ? "border-approved bg-approved" : "border-faded"}`}
                role="img"
                aria-label={p.connected ? "Online" : "Offline"}
                title={p.connected ? "Online" : "Offline"}
              />
              <span className="min-w-0 flex-1 font-typed text-lg font-bold break-words">
                {p.nickname}
                {p.id === me && <span className="ml-2 font-sans text-sm font-normal text-faded">(you)</span>}
              </span>
              {p.id === room.hostId && <Stamp tone="host">Host</Stamp>}
              {isHost && p.id !== me && (
                <button className="min-h-11 px-1 text-sm text-faded underline underline-offset-4 hover:text-stamp" onClick={() => onKick(p.id)}>
                  Remove
                </button>
              )}
            </li>
          ))}
        </ol>
      </Sheet>

      <div className="flex min-w-0 flex-col gap-4">
        <Sheet title="Invite">
          <p className="mb-2">Share the room code or the link with your friends.</p>
          <p className="mb-3 text-center font-typed text-5xl font-bold tracking-[0.2em]">{room.code}</p>
          <Button variant="secondary" className="w-full" onClick={copyLink}>
            <span aria-live="polite">{copyLabel}</span>
          </Button>
        </Sheet>

        <Sheet title="Ready?">
          {isHost ? (
            <>
              <Button className="w-full" disabled={count < MIN_PLAYERS} onClick={onStart}>
                Close the doors and start
              </Button>
              {count < MIN_PLAYERS && (
                <p className="mt-2 text-sm text-faded">
                  Need at least {MIN_PLAYERS} players ({MIN_PLAYERS - count} more).
                </p>
              )}
            </>
          ) : (
            <p>Waiting for the host to start the game…</p>
          )}
        </Sheet>
      </div>
    </div>
  );
}
