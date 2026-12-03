package com.bunker.game;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public class Player {

    private final String id;
    private final String nickname;
    /** Secret the browser keeps to prove it is this player. Never sent to other players. */
    private final String token;
    /** Played by the server; nobody holds its token. */
    private final boolean bot;
    private final Map<TraitType, String> traits = new EnumMap<>(TraitType.class);
    private final Set<TraitType> revealed = EnumSet.noneOf(TraitType.class);
    private boolean alive = true;
    private boolean connected = false;
    /** The round in which this player last revealed a trait (0 = never). */
    private int lastRevealRound = 0;

    public Player(String id, String nickname, String token) {
        this(id, nickname, token, false);
    }

    Player(String id, String nickname, String token, boolean bot) {
        this.bot = bot;
        this.id = id;
        this.nickname = nickname;
        this.token = token;
    }

    public String id() { return id; }
    public String nickname() { return nickname; }
    public String token() { return token; }
    public boolean isBot() { return bot; }
    public Map<TraitType, String> traits() { return traits; }
    public Set<TraitType> revealed() { return revealed; }
    public boolean isAlive() { return alive; }
    public boolean isConnected() { return connected; }
    public int lastRevealRound() { return lastRevealRound; }

    void setAlive(boolean alive) { this.alive = alive; }
    public void setConnected(boolean connected) { this.connected = connected; }

    void reveal(TraitType type, int round) {
        revealed.add(type);
        lastRevealRound = round;
    }

    void revealAll() {
        revealed.addAll(traits.keySet());
    }

    boolean hasUnrevealedTraits() {
        return revealed.size() < traits.size();
    }
}
