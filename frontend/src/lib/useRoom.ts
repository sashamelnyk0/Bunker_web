"use client";

import { Client } from "@stomp/stompjs";
import { useEffect, useRef, useState } from "react";
import { WS_URL } from "./api";
import type { Hand, PublicRoom, Session, TraitType } from "./types";

export type ConnectionStatus = "connecting" | "connected" | "reconnecting";

/**
 * Connects to the game server over STOMP and keeps the room and the player's own hand up to date.
 * stompjs reconnects automatically if the connection drops.
 */
export function useRoom(session: Session) {
  const [room, setRoom] = useState<PublicRoom | null>(null);
  const [hand, setHand] = useState<Hand | null>(null);
  const [status, setStatus] = useState<ConnectionStatus>("connecting");
  const [error, setError] = useState<string | null>(null);
  const clientRef = useRef<Client | null>(null);

  useEffect(() => {
    const { code, playerToken } = session;
    const client = new Client({
      brokerURL: `${WS_URL}?token=${encodeURIComponent(playerToken)}`,
      reconnectDelay: 3000,
      onConnect: () => {
        setStatus("connected");
        client.subscribe(`/topic/rooms/${code}`, (m) => setRoom(JSON.parse(m.body)));
        client.subscribe("/user/queue/private", (m) => setHand(JSON.parse(m.body)));
        client.subscribe("/user/queue/errors", (m) => setError(JSON.parse(m.body).message));
        // Answered once with the current state, so the page can draw before the next change.
        client.subscribe(`/app/rooms/${code}/snapshot`, (m) => {
          const snapshot = JSON.parse(m.body);
          setRoom(snapshot.room);
          setHand(snapshot.hand);
        });
      },
      onWebSocketClose: () => setStatus("reconnecting"),
    });
    client.activate();
    clientRef.current = client;
    return () => {
      clientRef.current = null;
      void client.deactivate();
    };
  }, [session]);

  // Error messages disappear on their own after a few seconds.
  useEffect(() => {
    if (!error) return;
    const timer = setTimeout(() => setError(null), 4000);
    return () => clearTimeout(timer);
  }, [error]);

  function send(action: string, body: object = {}) {
    const client = clientRef.current;
    if (!client?.connected) {
      setError("Not connected to the server yet");
      return;
    }
    client.publish({ destination: `/app/rooms/${session.code}/${action}`, body: JSON.stringify(body) });
  }

  return {
    room,
    hand,
    status,
    error,
    start: () => send("start"),
    skipBriefing: () => send("skip-briefing"),
    /** Names the turn being ended, so a late or double press can't end the next one. */
    endTurn: (turnPlayerId: string) => send("end-turn", { playerId: turnPlayerId }),
    reveal: (trait: TraitType) => send("reveal", { trait }),
    vote: (playerId: string) => send("vote", { playerId }),
    kick: (playerId: string) => send("kick", { playerId }),
  };
}
