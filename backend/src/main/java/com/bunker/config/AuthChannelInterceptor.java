package com.bunker.config;

import com.bunker.room.PlayerPrincipal;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * The player is already known from the handshake (TokenHandshakeInterceptor). Here we only let them
 * subscribe to their own room and their personal queues, so nobody can listen in on another room.
 */
@Component
public class AuthChannelInterceptor implements ChannelInterceptor {

    private static final Set<String> USER_QUEUES = Set.of("/user/queue/private", "/user/queue/errors");

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && accessor.getCommand() == StompCommand.SUBSCRIBE) {
            if (!(accessor.getUser() instanceof PlayerPrincipal me) || !mayListen(me, accessor.getDestination())) {
                throw new MessageDeliveryException("Not allowed to subscribe to " + accessor.getDestination());
            }
        }
        return message;
    }

    private static boolean mayListen(PlayerPrincipal me, String destination) {
        return USER_QUEUES.contains(destination)
                || ("/topic/rooms/" + me.roomCode()).equals(destination)
                || ("/app/rooms/" + me.roomCode() + "/snapshot").equals(destination);
    }
}
