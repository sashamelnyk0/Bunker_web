import type { ReactNode } from "react";
import type { PublicPlayer } from "@/lib/types";
import { TRAITS } from "@/lib/types";
import { Redacted, Stamp } from "./ui";

interface Props {
  player: PublicPlayer;
  /** 1-based position in room.players, so a player keeps the same number all game. */
  fileNo: number;
  isMe: boolean;
  status?: string;
  /** It is this player's turn. */
  speaking?: boolean;
  stamp?: "outside" | "inside";
  footer?: ReactNode;
}

/** One player's personnel file: all seven traits, blacked out until revealed. */
export default function PlayerFile({ player, fileNo, isMe, status, speaking, stamp, footer }: Props) {
  return (
    <article className="flex min-w-0 flex-col">
      <p className="w-fit bg-manila px-3 pt-1 font-display text-sm font-bold uppercase tracking-widest text-ink">
        File {String(fileNo).padStart(2, "0")}
      </p>
      <div
        className={`on-paper paper-shadow relative flex flex-1 flex-col overflow-x-clip border-t-4 border-manila bg-paper p-3 text-ink ${
          speaking ? "outline-4 outline-manila" : ""
        }`}
      >
        <header className="flex items-start justify-between gap-2 border-b-2 border-ink pb-1">
          <h3 className="min-w-0 font-typed text-xl font-bold break-words">
            {player.nickname}
            {isMe && <span className="ml-2 font-sans text-sm font-normal text-faded">(you)</span>}
            {player.bot && (
              <Stamp tone="host" className="ml-2 align-middle">
                Bot
              </Stamp>
            )}
          </h3>
          <p className="flex shrink-0 items-center gap-2 pt-1 text-sm text-faded">
            <span
              className={`h-3 w-3 rounded-full border-2 ${player.connected ? "border-approved bg-approved" : "border-faded"}`}
              role="img"
              aria-label={player.connected ? "Online" : "Offline"}
              title={player.connected ? "Online" : "Offline"}
            />
            {status}
          </p>
        </header>

        <dl className="mt-2 flex-1">
          {TRAITS.map((t) => {
            const text = player.revealedTraits[t.type];
            return (
              <div key={t.type} className="grid grid-cols-[6.5rem_minmax(0,1fr)] items-baseline gap-2 border-b border-ink/20 py-1">
                <dt className="text-sm text-faded">{t.label}</dt>
                <dd className="min-w-0 break-words">
                  {text ? <span className="on-record block font-typed leading-snug">{text}</span> : <Redacted />}
                </dd>
              </div>
            );
          })}
        </dl>

        {stamp && (
          <div className="mt-3 text-right">
            <Stamp tone={stamp} className="stamp-land text-2xl">
              {stamp === "outside" ? "Outside" : "Inside"}
            </Stamp>
          </div>
        )}
        {footer}
      </div>
    </article>
  );
}
