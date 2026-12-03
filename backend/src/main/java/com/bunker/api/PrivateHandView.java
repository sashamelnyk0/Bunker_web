package com.bunker.api;

import com.bunker.game.Player;
import com.bunker.game.TraitType;

import java.util.Arrays;
import java.util.List;

/** A player's own cards, sent only to that player. */
public record PrivateHandView(String playerId, List<Card> cards) {

    public record Card(TraitType type, String label, String text, boolean revealed) {
    }

    public static PrivateHandView of(Player player) {
        List<Card> cards = Arrays.stream(TraitType.values())
                .filter(type -> player.traits().containsKey(type))
                .map(type -> new Card(type, type.label(), player.traits().get(type), player.revealed().contains(type)))
                .toList();
        return new PrivateHandView(player.id(), cards);
    }
}
