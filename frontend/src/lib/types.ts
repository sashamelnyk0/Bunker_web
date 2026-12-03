// Mirrors the backend's PublicRoomView / PrivateHandView (com.bunker.api).

export type Phase = "LOBBY" | "BRIEFING" | "REVEAL" | "VOTING" | "FINISHED";

export type TraitType = "PROFESSION" | "BIOLOGY" | "HEALTH" | "HOBBY" | "PHOBIA" | "BAGGAGE" | "FACT";

export const TRAITS: { type: TraitType; label: string }[] = [
  { type: "PROFESSION", label: "Profession" },
  { type: "BIOLOGY", label: "Biology" },
  { type: "HEALTH", label: "Health" },
  { type: "HOBBY", label: "Hobby" },
  { type: "PHOBIA", label: "Phobia" },
  { type: "BAGGAGE", label: "Baggage" },
  { type: "FACT", label: "Fact" },
];

export interface Scenario {
  title: string;
  description: string;
  /** The longer account shown in the briefing. */
  story: string;
  duration: string;
  supplies: string[];
}

export interface PublicPlayer {
  id: string;
  nickname: string;
  alive: boolean;
  connected: boolean;
  bot: boolean;
  revealedThisRound: boolean;
  hasVoted: boolean;
  revealedTraits: Partial<Record<TraitType, string>>;
}

export interface PublicRoom {
  code: string;
  hostId: string;
  phase: Phase;
  round: number;
  capacity: number;
  scenario: Scenario | null;
  players: PublicPlayer[];
  /** Players who can be voted for in a tie-break revote; empty means anyone alive. */
  candidates: string[];
  /** playerId -> votes received in the last finished vote. */
  lastTally: Record<string, number>;
  log: string[];
  /** Whose turn it is during REVEAL, otherwise null. */
  turnPlayerId: string | null;
  /** Time left in the briefing, turn or vote when this update was sent. */
  secondsLeft: number;
  /** Players who pressed Skip on the briefing, and how many it takes. */
  briefingSkips: string[];
  briefingSkipsNeeded: number;
}

export interface Card {
  type: TraitType;
  label: string;
  text: string;
  revealed: boolean;
}

export interface Hand {
  playerId: string;
  cards: Card[];
}

/** What the browser keeps per room so a refresh reconnects as the same player. */
export interface Session {
  code: string;
  playerId: string;
  playerToken: string;
}
