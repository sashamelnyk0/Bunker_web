import type { Card, TraitType } from "@/lib/types";
import { Button, Sheet } from "./ui";

interface Props {
  cards: Card[];
  canReveal: boolean;
  round: number;
  onReveal: (trait: TraitType) => void;
}

/** Your own seven cards. Only you can read the hidden ones. */
export default function MyFile({ cards, canReveal, round, onReveal }: Props) {
  return (
    <Sheet title="Your file">
      <ul className="grid grid-cols-2 gap-2 sm:grid-cols-3 xl:grid-cols-4">
        {cards.map((card) => {
          const allowed = canReveal && !card.revealed && (round > 1 || card.type === "PROFESSION");
          return (
            <li
              key={card.type}
              className={`flex min-w-0 flex-col gap-1 border-2 p-2 ${
                card.revealed ? "border-ink/30" : allowed ? "border-ink bg-manila/40" : "border-dashed border-ink/60"
              }`}
            >
              <h3 className="font-display text-lg font-extrabold uppercase leading-none">{card.label}</h3>
              <p className="flex-1 font-typed text-[0.9rem] leading-snug break-words sm:text-base">{card.text}</p>
              {card.revealed ? (
                <p className="on-record text-sm font-semibold text-approved">On record</p>
              ) : (
                <p className="text-sm text-faded">Hidden</p>
              )}
              {allowed && (
                <Button className="w-full" onClick={() => onReveal(card.type)}>
                  Reveal<span className="sr-only"> {card.label}</span>
                </Button>
              )}
            </li>
          );
        })}
      </ul>
    </Sheet>
  );
}
