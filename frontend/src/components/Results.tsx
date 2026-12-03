import type { PublicPlayer, PublicRoom } from "@/lib/types";
import { TRAITS } from "@/lib/types";
import { Panel } from "./ui";

export default function Results({ room, me }: { room: PublicRoom; me: string }) {
  const inside = room.players.filter((p) => p.alive);
  const outside = room.players.filter((p) => !p.alive);
  const iSurvived = inside.some((p) => p.id === me);

  return (
    <div className="flex flex-col gap-4">
      <Panel>
        <p className="font-mono text-sm uppercase tracking-widest text-amber-400">The bunker is sealed</p>
        <p className="mt-2 text-2xl text-stone-100">{iSurvived ? "You made it inside." : "You were left outside."}</p>
        {room.scenario && (
          <p className="mt-1 text-stone-400">
            {room.scenario.title}: {room.scenario.duration}. Will this group survive? Discuss!
          </p>
        )}
      </Panel>

      <Group title={`Inside the bunker (${inside.length})`} players={inside} />
      <Group title={`Left outside (${outside.length})`} players={outside} dim />

      <Panel title="How it went">
        <ol className="list-decimal space-y-1 pl-5 text-sm text-stone-400">
          {room.log.map((line, i) => (
            <li key={i}>{line}</li>
          ))}
        </ol>
      </Panel>
    </div>
  );
}

function Group({ title, players, dim = false }: { title: string; players: PublicPlayer[]; dim?: boolean }) {
  return (
    <Panel title={title}>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {players.map((p) => (
          <div key={p.id} className={`rounded border border-stone-800 p-3 ${dim ? "opacity-60" : ""}`}>
            <p className="mb-2 font-semibold text-stone-100">{p.nickname}</p>
            <dl className="space-y-1 text-sm">
              {TRAITS.map((t) => (
                <div key={t.type}>
                  <dt className="inline font-mono text-[10px] uppercase tracking-widest text-stone-500">{t.label}: </dt>
                  <dd className="inline text-stone-300">{p.revealedTraits[t.type]}</dd>
                </div>
              ))}
            </dl>
          </div>
        ))}
      </div>
    </Panel>
  );
}
