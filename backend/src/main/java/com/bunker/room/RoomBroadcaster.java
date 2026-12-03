package com.bunker.room;

import com.bunker.api.PrivateHandView;
import com.bunker.api.PublicRoomView;
import com.bunker.game.Room;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/** Pushes a room's state to its players. Call it while holding the room (inside RoomService.update). */
@Component
public class RoomBroadcaster {

    private final SimpMessagingTemplate messaging;

    public RoomBroadcaster(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    public void broadcast(Room room) {
        messaging.convertAndSend("/topic/rooms/" + room.code(), PublicRoomView.of(room));
        room.players().forEach(p -> messaging.convertAndSendToUser(p.id(), "/queue/private", PrivateHandView.of(p)));
    }
}
