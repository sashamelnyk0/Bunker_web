package com.bunker.config;

import com.bunker.room.PlayerPrincipal;
import com.bunker.room.RoomBroadcaster;
import com.bunker.room.RoomNotFoundException;
import com.bunker.room.RoomService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.AbstractSubProtocolEvent;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/** Marks players connected/disconnected so others can see who dropped out. */
@Component
public class PresenceListener {

    private final RoomService rooms;
    private final RoomBroadcaster broadcaster;

    public PresenceListener(RoomService rooms, RoomBroadcaster broadcaster) {
        this.rooms = rooms;
        this.broadcaster = broadcaster;
    }

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        update(event, +1);
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        update(event, -1);
    }

    private void update(AbstractSubProtocolEvent event, int delta) {
        if (!(event.getUser() instanceof PlayerPrincipal principal)) {
            return;
        }
        boolean connected = rooms.changeSessions(principal, delta);
        try {
            rooms.update(principal.roomCode(), room -> {
                room.player(principal.playerId()).ifPresent(p -> p.setConnected(connected));
                broadcaster.broadcast(room);
                return null;
            });
        } catch (RoomNotFoundException ignored) {
            // room was cleaned up already
        }
    }
}
