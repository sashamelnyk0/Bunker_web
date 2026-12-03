"use client";

import { useEffect, useRef } from "react";
import type { Hand, PublicPlayer, PublicRoom, TraitType } from "@/lib/types";
import Countdown from "./Countdown";
import MyFile from "./MyFile";
import PlayerFile from "./PlayerFile";
import { Button, Sheet } from "./ui";

interface Props {
  room: PublicRoom;
  hand: Hand;
  me: string;
  onReveal: (trait: TraitType) => void;
  onVote: (playerId: string) => void;
  onKick: (playerId: string) => void;
  onEndTurn: (turnPlayerId: string) => void;
}

export default function GameBoard({ room, hand, me, onReveal, onVote, onKick, onEndTurn }: Props) {
  const self = room.players.find((p) => p.id === me);
  const alive = room.players.filter((p) => p.alive);
  const isRevote = room.candidates.length > 0;
  const speaker = room.players.find((p) => p.id === room.turnPlayerId);
  const myTurn = speaker?.id === me;

  return (
    <div className="grid items-start gap-4 lg:grid-cols-[minmax(0,1fr)_19rem]">
      <div className="flex min-w-0 flex-col gap-4">
        <PhaseBanner room={room} self={self} speaker={speaker} aliveCount={alive.length} isRevote={isRevote} onEndTurn={onEndTurn} />
        <MyFile
          cards={hand.cards}
          canReveal={myTurn && !self?.revealedThisRound}
          round={room.round}
          onReveal={onReveal}
        />
        <div className="grid gap-4 sm:grid-cols-2">
          {room.players.map((p, i) => {
            const canVoteFor =
              room.phase === "VOTING" &&
              !!self?.alive &&
              !self.hasVoted &&
              p.alive &&
              p.id !== me &&
              (!isRevote || room.candidates.includes(p.id));
            const canKick = room.hostId === me && p.id !== me && p.alive;
            const tally = room.lastTally[p.id];
            return (
              <PlayerFile
                key={p.id}
                player={p}
                fileNo={i + 1}
                isMe={p.id === me}
                status={statusOf(p, room)}
                speaking={p.id === room.turnPlayerId}
                stamp={p.alive ? undefined : "outside"}
                footer={
                  <>
                    {tally !== undefined && <p className="mt-2 text-sm text-faded">Last vote: {tally} against</p>}
                    {(canVoteFor || canKick) && (
                      <div className="mt-3 flex items-center justify-end gap-3">
                        {canVoteFor && (
                          <Button variant="danger" className="flex-1" onClick={() => onVote(p.id)}>
                            Vote out<span className="sr-only"> {p.nickname}</span>
                          </Button>
                        )}
                        {canKick && (
                          <button
                            className="min-h-11 px-1 text-sm text-faded underline underline-offset-4 hover:text-stamp"
                            title="Remove a player who left (host only)"
                            onClick={() => {
                              if (confirm(`Remove ${p.nickname} from the game?`)) onKick(p.id);
                            }}
                          >
                            Remove
                          </button>
                        )}
                      </div>
                    )}
                  </>
                }
              />
            );
          })}
        </div>
      </div>

      <aside className="flex min-w-0 flex-col gap-4">
        {room.scenario && (
          <Sheet title="Catastrophe">
            <h3 className="font-typed text-lg font-bold">{room.scenario.title}</h3>
            <p className="mt-1">{room.scenario.description}</p>
            <p className="mt-3 border-t border-ink/30 pt-2">
              <span className="text-faded">Time underground:</span> {room.scenario.duration}
            </p>
            <p className="mt-1">
              <span className="text-faded">In the bunker:</span> {room.scenario.supplies.join(", ")}
            </p>
          </Sheet>
        )}
        <Sheet title="Log">
          <ol tabIndex={0} aria-label="Game log" className="flex max-h-72 flex-col-reverse gap-1 overflow-y-auto font-typed text-sm break-words">
            {[...room.log].reverse().map((line, i) => (
              <li key={room.log.length - i}>{line}</li>
            ))}
          </ol>
        </Sheet>
      </aside>
    </div>
  );
}

function statusOf(player: PublicPlayer, room: PublicRoom) {
  if (!player.alive) return "Outside";
  if (room.phase === "REVEAL") {
    if (player.id === room.turnPlayerId) return "Speaking";
    return player.revealedThisRound ? "Revealed ✓" : "Waiting";
  }
  return player.hasVoted ? "Voted ✓" : "Voting…";
}

interface BannerProps {
  room: PublicRoom;
  self?: PublicPlayer;
  /** Whose turn it is during REVEAL. */
  speaker?: PublicPlayer;
  aliveCount: number;
  isRevote: boolean;
  onEndTurn: (turnPlayerId: string) => void;
}

function PhaseBanner({ room, self, speaker, aliveCount, isRevote, onEndTurn }: BannerProps) {
  const revealing = room.phase === "REVEAL";
  const myTurn = !!speaker && speaker.id === self?.id;
  // Your own turn is yours to end; against bots you may also hurry theirs along.
  const canEndTurn = !!speaker && (myTurn || speaker.bot);
  const waitingOn = room.players.filter((p) => p.alive && !p.hasVoted).length;

  let title: string;
  let instruction: string;
  if (revealing) {
    title = myTurn ? "Your turn" : `${speaker?.nickname}’s turn`;
    if (myTurn) {
      instruction = self.revealedThisRound
        ? "Make your case, or end your turn."
        : room.round === 1
          ? "Reveal your profession, then make your case."
          : "Reveal a card, then make your case.";
    } else {
      instruction = `${speaker?.nickname} is speaking.`;
    }
  } else {
    title = isRevote ? "Revote" : "Vote";
    instruction = self?.hasVoted
      ? "Vote cast. Waiting for the others."
      : isRevote
        ? "Tie! Vote again, only between the tied players."
        : "Vote for who should stay outside.";
  }
  if (!self?.alive) {
    instruction = revealing
      ? `You've been left outside. ${speaker?.nickname} is speaking.`
      : "You've been left outside. Watch how the others decide.";
  }

  return (
    <section className="min-w-0 border-l-8 border-manila pl-4">
      <div className="flex flex-wrap items-baseline justify-between gap-x-4">
        <h2 className="min-w-0 font-display text-3xl font-black uppercase break-words text-manila">
          Round {room.round} · {title}
        </h2>
        <Countdown room={room} />
      </div>
      <p>
        {aliveCount} left · {room.capacity} seats{!revealing && ` · waiting on ${waitingOn}`}
      </p>
      <p aria-live="polite" className="mt-1 text-xl break-words">
        {instruction}
      </p>
      {canEndTurn && (
        <EndTurnButton turnPlayerId={speaker.id} label={myTurn ? "End turn" : "Skip turn"} onEndTurn={onEndTurn} />
      )}
    </section>
  );
}

/** How long a new turn ignores the button, so that a press meant for the last turn can't end it. */
const SETTLE_MS = 700;

/**
 * The button stays in place from turn to turn and keeps keyboard focus, so a double click, a double press
 * of Enter or a held key would otherwise end the next turn as well.
 */
function EndTurnButton({ turnPlayerId, label, onEndTurn }: { turnPlayerId: string; label: string; onEndTurn: (id: string) => void }) {
  const turnBegan = useRef(0);

  useEffect(() => {
    turnBegan.current = performance.now();
  }, [turnPlayerId]);

  return (
    <Button
      className="mt-2"
      onKeyDown={(e) => {
        if (e.repeat) e.preventDefault(); // a held key presses once
      }}
      onClick={() => {
        if (performance.now() - turnBegan.current >= SETTLE_MS) onEndTurn(turnPlayerId);
      }}
    >
      {label}
    </Button>
  );
}
