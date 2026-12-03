"use client";

import { useEffect, useState } from "react";
import type { PublicRoom } from "@/lib/types";

/** Counts down from the seconds the server last sent. Every room update sets it right again. */
export default function Countdown({ room }: { room: PublicRoom }) {
  const [passed, setPassed] = useState({ room, seconds: 0 });

  useEffect(() => {
    const start = Date.now();
    const timer = setInterval(() => setPassed({ room, seconds: Math.floor((Date.now() - start) / 1000) }), 250);
    return () => clearInterval(timer);
  }, [room]);

  const left = Math.max(0, room.secondsLeft - (passed.room === room ? passed.seconds : 0));

  return (
    // role="timer" is not announced on every change, which would drown out everything else.
    <span role="timer" className="font-typed text-3xl font-bold tabular-nums">
      <span className="sr-only">Time left </span>
      {Math.floor(left / 60)}:{String(left % 60).padStart(2, "0")}
    </span>
  );
}
