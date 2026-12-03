import { Suspense } from "react";
import RoomScreen from "@/components/RoomScreen";

// The room code is only known at request time, so the client part that reads it sits inside Suspense
// (required with cacheComponents).
export default function RoomPage() {
  return (
    <Suspense fallback={<p className="p-6 text-stone-500">Opening the bunker door…</p>}>
      <RoomScreen />
    </Suspense>
  );
}
