package com.bunker.game;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * State of one game. Not thread-safe by itself: RoomService serializes all access to a room.
 */
public class Room {

    private final String code;
    private String hostId;
    private final Map<String, Player> players = new LinkedHashMap<>();
    private Phase phase = Phase.LOBBY;
    private int round = 0;
    private Scenario scenario;
    private int capacity;
    /** When the current briefing, turn or vote runs out; null in the lobby and after the game. */
    private Instant deadline;
    /** Whose turn it is during REVEAL, otherwise null. */
    private String turnPlayerId;
    /** Players who pressed Skip on the briefing. */
    private final Set<String> briefingSkips = new HashSet<>();
    /** botId -> when that bot will act in the current turn or vote. */
    private final Map<String, Instant> botDue = new LinkedHashMap<>();
    /** voterId -> targetId for the current vote. */
    private final Map<String, String> votes = new LinkedHashMap<>();
    /** Players who may be voted for; empty means every alive player. Set during a tie-break revote. */
    private final Set<String> candidates = new HashSet<>();
    /** targetId -> votes received in the last finished vote, for showing results. */
    private final Map<String, Integer> lastTally = new LinkedHashMap<>();
    /** Human-readable history of what happened, newest last. */
    private final List<String> log = new ArrayList<>();
    private Instant lastActivity = Instant.now();

    public Room(String code) {
        this.code = code;
    }

    public String code() { return code; }
    public String hostId() { return hostId; }
    public Collection<Player> players() { return players.values(); }
    public Phase phase() { return phase; }
    public int round() { return round; }
    public Scenario scenario() { return scenario; }
    public int capacity() { return capacity; }
    public Instant deadline() { return deadline; }
    public String turnPlayerId() { return turnPlayerId; }
    public Set<String> briefingSkips() { return briefingSkips; }
    Map<String, Instant> botDue() { return botDue; }
    public boolean isBotGame() { return players.values().stream().anyMatch(Player::isBot); }
    public Map<String, String> votes() { return votes; }
    public Set<String> candidates() { return candidates; }
    public Map<String, Integer> lastTally() { return lastTally; }
    public List<String> log() { return log; }
    public Instant lastActivity() { return lastActivity; }

    public Optional<Player> player(String id) {
        return Optional.ofNullable(players.get(id));
    }

    public List<Player> alivePlayers() {
        return players.values().stream().filter(Player::isAlive).toList();
    }

    public void touch() { lastActivity = Instant.now(); }

    void setHostId(String hostId) { this.hostId = hostId; }
    void addPlayer(Player player) { players.put(player.id(), player); }
    void removePlayer(String id) { players.remove(id); }
    void setPhase(Phase phase) { this.phase = phase; }
    void setRound(int round) { this.round = round; }
    void setScenario(Scenario scenario) { this.scenario = scenario; }
    void setCapacity(int capacity) { this.capacity = capacity; }
    void setDeadline(Instant deadline) { this.deadline = deadline; }
    void setTurnPlayerId(String turnPlayerId) { this.turnPlayerId = turnPlayerId; }
}
