import type { PublicRoom } from "@/lib/types";
import PlayerFile from "./PlayerFile";
import { Sheet } from "./ui";

export default function Results({ room, me }: { room: PublicRoom; me: string }) {
  const iSurvived = room.players.some((p) => p.alive && p.id === me);

  return (
    <div className="flex min-w-0 flex-col gap-6">
      <section className="border-l-8 border-manila pl-4">
        <p className="font-display text-2xl font-bold uppercase text-manila">The bunker is sealed</p>
        <h2 className="font-display text-5xl font-black uppercase">{iSurvived ? "You made it inside." : "You were left outside."}</h2>
        {room.scenario && (
          <p className="mt-2 text-lg">
            {room.scenario.title}: {room.scenario.duration}. Will this group survive? Discuss!
          </p>
        )}
      </section>

      <Group room={room} me={me} inside />
      <Group room={room} me={me} inside={false} />

      <Sheet title="How it went">
        <ol className="list-decimal space-y-1 pl-8 font-typed break-words">
          {room.log.map((line, i) => (
            <li key={i}>{line}</li>
          ))}
        </ol>
      </Sheet>
    </div>
  );
}

function Group({ room, me, inside }: { room: PublicRoom; me: string; inside: boolean }) {
  // Number files by position in the whole room, so they match the game board.
  const files = room.players.map((player, i) => ({ player, fileNo: i + 1 })).filter((f) => f.player.alive === inside);

  return (
    <section>
      <h3 className="mb-3 border-b-2 border-paper/30 pb-1 font-display text-2xl font-extrabold uppercase">
        {inside ? "Inside the bunker" : "Left outside"} ({files.length})
      </h3>
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {files.map(({ player, fileNo }) => (
          <PlayerFile key={player.id} player={player} fileNo={fileNo} isMe={player.id === me} stamp={inside ? "inside" : "outside"} />
        ))}
      </div>
    </section>
  );
}
