package com.bunker.room;

import java.security.Principal;

/** Who a WebSocket connection belongs to. The name is the player id, used for /user/... destinations. */
public record PlayerPrincipal(String playerId, String roomCode) implements Principal {
    @Override
    public String getName() {
        return playerId;
    }
}
