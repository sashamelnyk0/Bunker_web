package com.bunker.config;

import com.bunker.room.PlayerPrincipal;
import com.bunker.room.RoomService;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;
import java.util.Optional;

/**
 * Checks the player's token ({@code /ws?token=...}) before the WebSocket opens. A bad token gets HTTP 403
 * straight away, which the browser sees as a failed connection (instead of a socket that never answers).
 */
@Component
public class TokenHandshakeInterceptor implements HandshakeInterceptor {

    static final String PRINCIPAL_ATTRIBUTE = "bunker.principal";

    private final RoomService rooms;

    public TokenHandshakeInterceptor(RoomService rooms) {
        this.rooms = rooms;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String token = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams().getFirst("token");
        Optional<PlayerPrincipal> principal = rooms.authenticate(token);
        if (principal.isEmpty()) {
            response.setStatusCode(HttpStatus.FORBIDDEN);
            return false;
        }
        attributes.put(PRINCIPAL_ATTRIBUTE, principal.get());
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }
}
