import type { PublicRoom } from "@/lib/types";
import Countdown from "./Countdown";
import { Button, Sheet } from "./ui";

/** What happened up there, read before the first round. */
export default function Briefing({ room, me, onSkip }: { room: PublicRoom; me: string; onSkip: () => void }) {
  const scenario = room.scenario;
  const self = room.players.find((p) => p.id === me);
  const againstBots = room.players.some((p) => p.bot);
  const skipped = room.briefingSkips.includes(me);
  const tally = `${room.briefingSkips.length}/${room.briefingSkipsNeeded}`;

  if (!scenario) return null;

  return (
    <Sheet className="mx-auto w-full max-w-2xl sm:p-6">
      <div className="flex flex-wrap items-baseline justify-between gap-x-4 border-b-2 border-ink pb-2">
        <h2 className="min-w-0 font-display text-3xl font-black uppercase break-words sm:text-4xl">
          Catastrophe: {scenario.title}
        </h2>
        <Countdown room={room} />
      </div>

      <p className="mt-4 font-typed text-lg leading-relaxed">{scenario.story}</p>

      <p className="mt-4 border-t border-ink/30 pt-3">
        <span className="text-faded">Time underground:</span> {scenario.duration}
      </p>
      <p className="mt-1">
        <span className="text-faded">In the bunker:</span> {scenario.supplies.join(", ")}
      </p>
      <p className="mt-1">
        <span className="text-faded">Beds:</span> {room.capacity} for {room.players.length} people
      </p>

      {self?.alive && (
        <div className="mt-5">
          <Button className="w-full" disabled={skipped} onClick={onSkip}>
            {againstBots ? "Skip" : `${skipped ? "Waiting" : "Skip"} ${tally}`}
          </Button>
          {!againstBots && (
            <p className="mt-2 text-sm text-faded">The story ends early when half of the players press Skip.</p>
          )}
        </div>
      )}
    </Sheet>
  );
}
