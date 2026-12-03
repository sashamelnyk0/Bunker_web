import { useMemo, useSyncExternalStore } from "react";
import type { Session } from "./types";

// The player's token is kept in localStorage per room, so refreshing the page reconnects as the same player.

const EVENT = "bunker-session";
const key = (code: string) => `bunker.session.${code.toUpperCase()}`;

export function saveSession(session: Session) {
  localStorage.setItem(key(session.code), JSON.stringify(session));
  window.dispatchEvent(new Event(EVENT));
}

export function clearSession(code: string) {
  localStorage.removeItem(key(code));
  window.dispatchEvent(new Event(EVENT));
}

function subscribe(onChange: () => void) {
  window.addEventListener("storage", onChange);
  window.addEventListener(EVENT, onChange);
  return () => {
    window.removeEventListener("storage", onChange);
    window.removeEventListener(EVENT, onChange);
  };
}

/** The saved session for a room; undefined while rendering on the server, null if there is none. */
export function useSession(code: string): Session | null | undefined {
  const raw = useSyncExternalStore(
    subscribe,
    () => localStorage.getItem(key(code)),
    () => undefined,
  );
  // Parse once per stored string, so the same session object is reused across renders.
  return useMemo(() => {
    if (raw === undefined) return undefined;
    if (raw === null) return null;
    try {
      return JSON.parse(raw) as Session;
    } catch {
      return null;
    }
  }, [raw]);
}
