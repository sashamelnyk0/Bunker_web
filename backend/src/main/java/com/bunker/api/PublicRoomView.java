package com.bunker.api;

import com.bunker.game.Phase;
import com.bunker.game.Player;
import com.bunker.game.Room;
import com.bunker.game.Scenario;
import com.bunker.game.TraitType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What every player in the room may see. Built only from revealed traits: this is the one place that
 * decides what goes on the shared topic, so hidden cards can't leak.
 */
public record PublicRoomView(
        String code,
        String hostId,
        Phase phase,
        int round,
        int capacity,
        Scenario scenario,
        List<PublicPlayer> players,
        Set<String> candidates,
        Map<String, Integer> lastTally,
        List<String> log,
        String turnPlayerId) {

    public record PublicPlayer(
            String id,
            String nickname,
            boolean alive,
            boolean connected,
            boolean revealedThisRound,
            boolean hasVoted,
            Map<TraitType, String> revealedTraits) {
    }

    public static PublicRoomView of(Room room) {
        List<PublicPlayer> players = room.players().stream().map(p -> publicPlayer(room, p)).toList();
        return new PublicRoomView(room.code(), room.hostId(), room.phase(), room.round(), room.capacity(),
                room.scenario(), players, Set.copyOf(room.candidates()), Map.copyOf(room.lastTally()),
                List.copyOf(room.log()), room.turnPlayerId());
    }

    private static PublicPlayer publicPlayer(Room room, Player p) {
        Map<TraitType, String> revealed = new EnumMap<>(TraitType.class);
        p.revealed().forEach(type -> revealed.put(type, p.traits().get(type)));
        return new PublicPlayer(p.id(), p.nickname(), p.isAlive(), p.isConnected(),
                p.lastRevealRound() == room.round() && room.round() > 0,
                room.votes().containsKey(p.id()), revealed);
    }
}
