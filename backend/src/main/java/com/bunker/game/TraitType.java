package com.bunker.game;

/** The kinds of hidden character cards every player is dealt. */
public enum TraitType {
    PROFESSION("Profession"),
    BIOLOGY("Biology"),
    HEALTH("Health"),
    HOBBY("Hobby"),
    PHOBIA("Phobia"),
    BAGGAGE("Baggage"),
    FACT("Fact");

    private final String label;

    TraitType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
