package com.bunker.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** All card texts and scenarios. Immutable; dealing works on shuffled copies. */
public class CardDeck {

    private final Map<TraitType, List<String>> traits;
    private final List<Scenario> scenarios;

    public CardDeck(Map<TraitType, List<String>> traits, List<Scenario> scenarios) {
        for (TraitType type : TraitType.values()) {
            if (!traits.containsKey(type) || traits.get(type).isEmpty()) {
                throw new IllegalArgumentException("Deck has no cards for " + type);
            }
        }
        if (scenarios.isEmpty()) {
            throw new IllegalArgumentException("Deck has no scenarios");
        }
        this.traits = new EnumMap<>(traits);
        this.scenarios = List.copyOf(scenarios);
    }

    /** Smallest number of cards of any one trait type: the most players a game can deal to. */
    public int maxPlayers() {
        return traits.values().stream().mapToInt(List::size).min().orElse(0);
    }

    /** Returns {@code count} distinct cards of the given type in random order. */
    public List<String> draw(TraitType type, int count, Random random) {
        List<String> cards = new ArrayList<>(traits.get(type));
        if (count > cards.size()) {
            throw new IllegalArgumentException("Not enough " + type + " cards for " + count + " players");
        }
        Collections.shuffle(cards, random);
        return cards.subList(0, count);
    }

    public Scenario randomScenario(Random random) {
        return scenarios.get(random.nextInt(scenarios.size()));
    }
}
