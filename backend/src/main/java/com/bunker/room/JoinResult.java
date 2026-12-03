package com.bunker.room;

/** Returned to the browser that created or joined a room. The token is its secret for the WebSocket. */
public record JoinResult(String code, String playerId, String playerToken) {
}
