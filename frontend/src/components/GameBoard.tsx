"use client";

import type { Hand, PublicPlayer, PublicRoom, TraitType } from "@/lib/types";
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
}

export default function GameBoard({ room, hand, me, onReveal, onVote, onKick }: Props) {
  const self = room.players.find((p) => p.id === me);
  const alive = room.players.filter((p) => p.alive);
  const isRevote = room.candidates.length > 0;

  return (
    <div className="grid items-start gap-4 lg:grid-cols-[minmax(0,1fr)_19rem]">
      <div className="flex min-w-0 flex-col gap-4">
        <PhaseBanner room={room} self={self} aliveCount={alive.length} isRevote={isRevote} />
        <MyFile
          cards={hand.cards}
          canReveal={room.phase === "REVEAL" && !!self?.alive && !self.revealedThisRound}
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
  if (room.phase === "REVEAL") return player.revealedThisRound ? "Revealed ✓" : "Thinking…";
  return player.hasVoted ? "Voted ✓" : "Voting…";
}

function PhaseBanner({ room, self, aliveCount, isRevote }: { room: PublicRoom; self?: PublicPlayer; aliveCount: number; isRevote: boolean }) {
  const waitingOn = room.players.filter((p) =>
    p.alive && (room.phase === "REVEAL" ? !p.revealedThisRound : !p.hasVoted),
  ).length;

  let instruction: string;
  if (!self?.alive) {
    instruction = "You've been left outside. Watch how the others decide.";
  } else if (room.phase === "REVEAL") {
    instruction = self.revealedThisRound
      ? "Card revealed. Make your case while the others reveal theirs."
      : room.round === 1
        ? "Reveal your profession to the group."
        : "Choose one of your hidden cards to reveal.";
  } else {
    instruction = self.hasVoted
      ? "Vote cast. Waiting for the others."
      : isRevote
        ? "Tie! Vote again, only between the tied players."
        : "Vote for who should stay outside.";
  }

  return (
    <section className="min-w-0 border-l-8 border-manila pl-4">
      <div className="flex flex-wrap items-baseline justify-between gap-x-4">
        <h2 className="font-display text-3xl font-black uppercase text-manila">
          Round {room.round} · {room.phase === "REVEAL" ? "Reveal" : isRevote ? "Revote" : "Vote"}
        </h2>
        <p>
          {aliveCount} left · {room.capacity} seats · waiting on {waitingOn}
        </p>
      </div>
      <p aria-live="polite" className="mt-1 text-xl">
        {instruction}
      </p>
    </section>
  );
}
