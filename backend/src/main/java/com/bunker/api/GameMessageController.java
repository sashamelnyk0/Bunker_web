package com.bunker.api;

import com.bunker.game.GameEngine;
import com.bunker.game.GameException;
import com.bunker.game.Room;
import com.bunker.game.TraitType;
import com.bunker.room.PlayerPrincipal;
import com.bunker.room.RoomBroadcaster;
import com.bunker.room.RoomNotFoundException;
import com.bunker.room.RoomService;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.messaging.simp.annotation.SubscribeMapping;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.time.Clock;
import java.util.function.Consumer;

/**
 * Player actions over STOMP. Messages go to /app/rooms/{code}/...; the sender is identified by the
 * principal set from their token at CONNECT, never by anything in the message body.
 */
@Controller
public class GameMessageController {

    public record RevealRequest(TraitType trait) {
    }

    public record TargetRequest(String playerId) {
    }

    /** First message a client receives after subscribing: the current state, so it can draw the page. */
    public record Snapshot(PublicRoomView room, PrivateHandView hand) {
    }

    private final RoomService rooms;
    private final GameEngine engine;
    private final RoomBroadcaster broadcaster;

    private final Clock clock;

    public GameMessageController(RoomService rooms, GameEngine engine, RoomBroadcaster broadcaster, Clock clock) {
        this.clock = clock;
        this.rooms = rooms;
        this.engine = engine;
        this.broadcaster = broadcaster;
    }

    @SubscribeMapping("/rooms/{code}/snapshot")
    public Snapshot snapshot(@DestinationVariable String code, Principal principal) {
        PlayerPrincipal me = requireMember(principal, code);
        return rooms.update(code, room -> new Snapshot(PublicRoomView.of(room, clock.instant()),
                PrivateHandView.of(room.player(me.playerId()).orElseThrow(() -> new GameException("Unknown player")))));
    }

    @MessageMapping("/rooms/{code}/start")
    public void start(@DestinationVariable String code, Principal principal) {
        act(code, principal, (room, me) -> engine.start(room, me));
    }

    @MessageMapping("/rooms/{code}/skip-briefing")
    public void skipBriefing(@DestinationVariable String code, Principal principal) {
        act(code, principal, (room, me) -> engine.skipBriefing(room, me));
    }

    /** The body names the turn being ended, so a late or double press can't end the next one. */
    @MessageMapping("/rooms/{code}/end-turn")
    public void endTurn(@DestinationVariable String code, TargetRequest request, Principal principal) {
        act(code, principal, (room, me) -> engine.endTurn(room, me, request.playerId()));
    }

    @MessageMapping("/rooms/{code}/reveal")
    public void reveal(@DestinationVariable String code, RevealRequest request, Principal principal) {
        act(code, principal, (room, me) -> engine.reveal(room, me, request.trait()));
    }

    @MessageMapping("/rooms/{code}/vote")
    public void vote(@DestinationVariable String code, TargetRequest request, Principal principal) {
        act(code, principal, (room, me) -> engine.vote(room, me, request.playerId()));
    }

    @MessageMapping("/rooms/{code}/kick")
    public void kick(@DestinationVariable String code, TargetRequest request, Principal principal) {
        act(code, principal, (room, me) -> engine.kick(room, me, request.playerId()));
    }

    /** Errors go back only to the player who caused them, on /user/queue/errors. */
    @MessageExceptionHandler({GameException.class, RoomNotFoundException.class})
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public ErrorView error(RuntimeException e) {
        return new ErrorView(e.getMessage());
    }

    private interface RoomAction {
        void apply(Room room, String playerId);
    }

    private void act(String code, Principal principal, RoomAction action) {
        PlayerPrincipal me = requireMember(principal, code);
        rooms.update(code, room -> {
            action.apply(room, me.playerId());
            broadcaster.broadcast(room);
            return null;
        });
    }

    private static PlayerPrincipal requireMember(Principal principal, String code) {
        if (!(principal instanceof PlayerPrincipal me) || !me.roomCode().equalsIgnoreCase(code)) {
            throw new GameException("You are not in this room");
        }
        return me;
    }
}
