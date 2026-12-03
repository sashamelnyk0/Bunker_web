import type { Session } from "./types";

export const API_URL = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

/** ws://host/ws for http://host, wss:// for https:// */
export const WS_URL = API_URL.replace(/^http/, "ws") + "/ws";

async function post(path: string, nickname: string): Promise<Session> {
  let response: Response;
  try {
    response = await fetch(API_URL + path, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ nickname }),
    });
  } catch {
    throw new Error("Can't reach the game server. Is the backend running?");
  }
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(body.message ?? `Request failed (${response.status})`);
  }
  return body as Session;
}

export function createRoom(nickname: string): Promise<Session> {
  return post("/api/rooms", nickname);
}

export function joinRoom(code: string, nickname: string): Promise<Session> {
  return post(`/api/rooms/${encodeURIComponent(code.toUpperCase())}/join`, nickname);
}
