package com.bunker.room;

import com.bunker.api.PrivateHandView;
import com.bunker.api.PublicRoomView;
import com.bunker.game.Room;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;

/** Pushes a room's state to its players. Call it while holding the room (inside RoomService.update). */
@Component
public class RoomBroadcaster {

    private final SimpMessagingTemplate messaging;

    private final Clock clock;

    public RoomBroadcaster(SimpMessagingTemplate messaging, Clock clock) {
        this.messaging = messaging;
        this.clock = clock;
    }

    public void broadcast(Room room) {
        messaging.convertAndSend("/topic/rooms/" + room.code(), PublicRoomView.of(room, clock.instant()));
        room.players().forEach(p -> messaging.convertAndSendToUser(p.id(), "/queue/private", PrivateHandView.of(p)));
    }
}
