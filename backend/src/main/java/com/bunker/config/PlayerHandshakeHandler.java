package com.bunker.config;

import org.springframework.http.server.ServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import java.security.Principal;
import java.util.Map;

/** Makes the player found by TokenHandshakeInterceptor the user of the WebSocket session. */
public class PlayerHandshakeHandler extends DefaultHandshakeHandler {
    @Override
    protected Principal determineUser(ServerHttpRequest request, WebSocketHandler wsHandler,
                                      Map<String, Object> attributes) {
        return (Principal) attributes.get(TokenHandshakeInterceptor.PRINCIPAL_ATTRIBUTE);
    }
}
