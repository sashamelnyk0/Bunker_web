"use client";

import type { Hand, PublicPlayer, PublicRoom, TraitType } from "@/lib/types";
import { TRAITS } from "@/lib/types";
import { Button, Panel } from "./ui";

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
    <div className="grid gap-4 lg:grid-cols-[1fr_20rem]">
      <div className="flex flex-col gap-4">
        <PhaseBanner room={room} self={self} aliveCount={alive.length} isRevote={isRevote} />
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
          {room.players.map((p) => (
            <PlayerTile
              key={p.id}
              player={p}
              room={room}
              me={me}
              canVoteFor={
                room.phase === "VOTING" &&
                !!self?.alive &&
                !self.hasVoted &&
                p.alive &&
                p.id !== me &&
                (!isRevote || room.candidates.includes(p.id))
              }
              onVote={() => onVote(p.id)}
              onKick={room.hostId === me && p.id !== me && p.alive ? () => onKick(p.id) : undefined}
            />
          ))}
        </div>
      </div>

      <aside className="flex flex-col gap-4">
        <MyHand room={room} hand={hand} self={self} onReveal={onReveal} />
        {room.scenario && (
          <Panel title="Catastrophe">
            <h3 className="font-semibold text-stone-100">{room.scenario.title}</h3>
            <p className="mt-1 text-sm text-stone-400">{room.scenario.description}</p>
            <p className="mt-2 text-sm">
              <span className="text-stone-500">Time underground:</span> {room.scenario.duration}
            </p>
            <p className="mt-1 text-sm">
              <span className="text-stone-500">In the bunker:</span> {room.scenario.supplies.join(", ")}
            </p>
          </Panel>
        )}
        <Panel title="Log">
          <ol className="flex max-h-60 flex-col-reverse gap-1 overflow-y-auto text-sm text-stone-400">
            {[...room.log].reverse().map((line, i) => (
              <li key={room.log.length - i}>{line}</li>
            ))}
          </ol>
        </Panel>
      </aside>
    </div>
  );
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
    <Panel>
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <p className="font-mono text-sm uppercase tracking-widest text-amber-400">
          Round {room.round} · {room.phase === "REVEAL" ? "Reveal" : isRevote ? "Revote" : "Vote"}
        </p>
        <p className="text-sm text-stone-400">
          {aliveCount} left · {room.capacity} seats · waiting on {waitingOn}
        </p>
      </div>
      <p className="mt-2 text-lg text-stone-100">{instruction}</p>
    </Panel>
  );
}

function MyHand({ room, hand, self, onReveal }: { room: PublicRoom; hand: Hand; self?: PublicPlayer; onReveal: (t: TraitType) => void }) {
  const canReveal = room.phase === "REVEAL" && !!self?.alive && !self.revealedThisRound;

  return (
    <Panel title="Your cards">
      <ul className="flex flex-col gap-2">
        {hand.cards.map((card) => {
          const allowed = canReveal && !card.revealed && (room.round > 1 || card.type === "PROFESSION");
          return (
            <li
              key={card.type}
              className={`flex items-center justify-between gap-2 rounded border px-3 py-2 ${
                card.revealed ? "border-stone-800 bg-stone-900" : "border-amber-900/60 bg-stone-950"
              }`}
            >
              <div className="min-w-0">
                <p className="font-mono text-[10px] uppercase tracking-widest text-stone-500">
                  {card.label} {card.revealed ? "· revealed" : "· hidden"}
                </p>
                <p className="text-sm text-stone-100">{card.text}</p>
              </div>
              {allowed && (
                <Button className="shrink-0 px-3 py-1 text-xs" onClick={() => onReveal(card.type)}>
                  Reveal
                </Button>
              )}
            </li>
          );
        })}
      </ul>
    </Panel>
  );
}

function PlayerTile({
  player,
  room,
  me,
  canVoteFor,
  onVote,
  onKick,
}: {
  player: PublicPlayer;
  room: PublicRoom;
  me: string;
  canVoteFor: boolean;
  onVote: () => void;
  onKick?: () => void;
}) {
  const status = !player.alive
    ? "Outside"
    : room.phase === "REVEAL"
      ? player.revealedThisRound ? "Revealed ✓" : "Thinking…"
      : player.hasVoted ? "Voted ✓" : "Voting…";

  return (
    <div className={`flex flex-col rounded-lg border p-3 ${player.alive ? "border-stone-700 bg-stone-900" : "border-stone-900 bg-stone-950 opacity-50"}`}>
      <div className="mb-2 flex items-center justify-between gap-2">
        <p className="flex items-center gap-2 font-semibold">
          <span className={`h-2 w-2 shrink-0 rounded-full ${player.connected ? "bg-emerald-400" : "bg-stone-600"}`} title={player.connected ? "Online" : "Offline"} />
          <span className={player.alive ? "" : "line-through"}>{player.nickname}</span>
          {player.id === me && <span className="text-xs font-normal text-stone-500">(you)</span>}
        </p>
        <span className="text-xs text-stone-500">{status}</span>
      </div>

      <dl className="flex-1 space-y-1 text-sm">
        {TRAITS.filter((t) => player.revealedTraits[t.type]).map((t) => (
          <div key={t.type}>
            <dt className="inline font-mono text-[10px] uppercase tracking-widest text-stone-500">{t.label}: </dt>
            <dd className="inline text-stone-200">{player.revealedTraits[t.type]}</dd>
          </div>
        ))}
        {Object.keys(player.revealedTraits).length === 0 && <p className="text-stone-600">Nothing revealed yet</p>}
      </dl>

      {room.lastTally[player.id] !== undefined && (
        <p className="mt-2 text-xs text-stone-500">Last vote: {room.lastTally[player.id]} against</p>
      )}

      {(canVoteFor || onKick) && (
        <div className="mt-3 flex gap-2">
          {canVoteFor && (
            <Button variant="danger" className="flex-1 py-1" onClick={onVote}>
              Vote out
            </Button>
          )}
          {onKick && (
            <button
              className="text-xs text-stone-600 hover:text-red-300"
              title="Remove a player who left (host only)"
              onClick={() => {
                if (confirm(`Remove ${player.nickname} from the game?`)) onKick();
              }}
            >
              Remove
            </button>
          )}
        </div>
      )}
    </div>
  );
}
