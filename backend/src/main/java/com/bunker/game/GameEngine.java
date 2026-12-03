package com.bunker.game;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * All game rules. Stateless apart from the deck and random source: every method takes the Room it changes.
 * Callers must not use one Room from two threads at once (RoomService locks per room).
 */
public class GameEngine {

    public static final int MIN_PLAYERS = 4;
    public static final int MAX_PLAYERS = 16;
    public static final int MAX_NICKNAME_LENGTH = 20;

    private final CardDeck deck;
    private final Random random;

    public GameEngine(CardDeck deck, Random random) {
        if (deck.maxPlayers() < MAX_PLAYERS) {
            throw new IllegalArgumentException("Deck needs at least " + MAX_PLAYERS + " cards of every trait type");
        }
        this.deck = deck;
        this.random = random;
    }

    // ---------------------------------------------------------------- lobby

    public Player join(Room room, String rawNickname) {
        String nickname = rawNickname == null ? "" : rawNickname.strip();
        if (nickname.isEmpty() || nickname.length() > MAX_NICKNAME_LENGTH) {
            throw new GameException("Nickname must be 1-" + MAX_NICKNAME_LENGTH + " characters");
        }
        if (room.phase() != Phase.LOBBY) {
            throw new GameException("The game has already started");
        }
        if (room.players().size() >= MAX_PLAYERS) {
            throw new GameException("The room is full");
        }
        boolean taken = room.players().stream().anyMatch(p -> p.nickname().equalsIgnoreCase(nickname));
        if (taken) {
            throw new GameException("That nickname is already taken in this room");
        }
        Player player = new Player(UUID.randomUUID().toString(), nickname, UUID.randomUUID().toString());
        room.addPlayer(player);
        if (room.hostId() == null) {
            room.setHostId(player.id());
        }
        return player;
    }

    /** Host removes a player: in the lobby they leave the room; during a game they are eliminated. */
    public void kick(Room room, String requesterId, String targetId) {
        requireHost(room, requesterId);
        Player target = requirePlayer(room, targetId);
        if (target.id().equals(room.hostId())) {
            throw new GameException("The host can't kick themselves");
        }
        switch (room.phase()) {
            case LOBBY -> room.removePlayer(targetId);
            case REVEAL, VOTING -> {
                if (!target.isAlive()) {
                    throw new GameException(target.nickname() + " is already out");
                }
                room.log().add(target.nickname() + " was removed by the host");
                eliminate(room, target);
                // Their vote, and votes for them, no longer count.
                room.votes().remove(targetId);
                room.votes().values().removeIf(targetId::equals);
                room.candidates().remove(targetId);
                if (room.phase() != Phase.FINISHED) {
                    advanceIfReady(room);
                }
            }
            case FINISHED -> throw new GameException("The game is over");
        }
    }

    // ---------------------------------------------------------------- start

    public void start(Room room, String requesterId) {
        requireHost(room, requesterId);
        requirePhase(room, Phase.LOBBY);
        List<Player> players = List.copyOf(room.players());
        if (players.size() < MIN_PLAYERS) {
            throw new GameException("Need at least " + MIN_PLAYERS + " players to start");
        }
        for (TraitType type : TraitType.values()) {
            List<String> cards = deck.draw(type, players.size(), random);
            for (int i = 0; i < players.size(); i++) {
                players.get(i).traits().put(type, cards.get(i));
            }
        }
        room.setScenario(deck.randomScenario(random));
        room.setCapacity(players.size() / 2);
        room.log().add("The doors close. The bunker has room for " + room.capacity() + " of " + players.size() + ".");
        startRound(room, 1);
    }

    // ---------------------------------------------------------------- reveal

    public void reveal(Room room, String playerId, TraitType type) {
        requirePhase(room, Phase.REVEAL);
        Player player = requireAlive(room, playerId);
        if (player.lastRevealRound() == room.round()) {
            throw new GameException("You already revealed a card this round");
        }
        if (room.round() == 1 && type != TraitType.PROFESSION) {
            throw new GameException("In the first round everyone reveals their profession");
        }
        if (player.revealed().contains(type)) {
            throw new GameException("That card is already revealed");
        }
        player.reveal(type, room.round());
        advanceIfReady(room);
    }

    // ---------------------------------------------------------------- voting

    public void vote(Room room, String voterId, String targetId) {
        requirePhase(room, Phase.VOTING);
        Player voter = requireAlive(room, voterId);
        Player target = requireAlive(room, targetId);
        if (voter == target) {
            throw new GameException("You can't vote for yourself");
        }
        if (room.votes().containsKey(voterId)) {
            throw new GameException("You already voted");
        }
        if (!room.candidates().isEmpty() && !room.candidates().contains(targetId)) {
            throw new GameException("In the revote you can only vote for the tied players");
        }
        room.votes().put(voterId, targetId);
        advanceIfReady(room);
    }

    // ---------------------------------------------------------------- flow

    /** Moves the game forward when everyone alive has done what the current phase needs. */
    private void advanceIfReady(Room room) {
        List<Player> alive = room.alivePlayers();
        if (room.phase() == Phase.REVEAL) {
            boolean everyoneDone = alive.stream()
                    .allMatch(p -> p.lastRevealRound() == room.round() || !p.hasUnrevealedTraits());
            if (everyoneDone) {
                startVoting(room);
            }
        } else if (room.phase() == Phase.VOTING) {
            boolean everyoneVoted = alive.stream().allMatch(p -> room.votes().containsKey(p.id()));
            if (everyoneVoted) {
                resolveVote(room);
            }
        }
    }

    private void startRound(Room room, int round) {
        room.setRound(round);
        room.setPhase(Phase.REVEAL);
        room.votes().clear();
        room.candidates().clear();
        advanceIfReady(room); // skips straight to voting if nobody has anything left to reveal
    }

    private void startVoting(Room room) {
        room.setPhase(Phase.VOTING);
        room.votes().clear();
    }

    private void resolveVote(Room room) {
        Map<String, Integer> tally = new HashMap<>();
        room.votes().values().forEach(target -> tally.merge(target, 1, Integer::sum));
        room.lastTally().clear();
        tally.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(e -> room.lastTally().put(e.getKey(), e.getValue()));

        int top = tally.values().stream().max(Integer::compare).orElse(0);
        List<String> leaders = tally.entrySet().stream().filter(e -> e.getValue() == top).map(Map.Entry::getKey).toList();
        boolean isRevote = !room.candidates().isEmpty();

        if (leaders.size() == 1) {
            Player out = room.player(leaders.get(0)).orElseThrow();
            room.log().add(out.nickname() + " was voted out (" + top + " votes)");
            eliminate(room, out);
        } else if (!isRevote) {
            room.log().add("Tie between " + nicknames(room, leaders) + ": revote");
            room.candidates().clear();
            room.candidates().addAll(leaders);
            room.votes().clear();
            return;
        } else {
            room.log().add("Tie again: nobody leaves this round");
        }

        if (room.phase() != Phase.FINISHED) {
            startRound(room, room.round() + 1);
        }
    }

    private void eliminate(Room room, Player player) {
        player.setAlive(false);
        if (room.alivePlayers().size() <= room.capacity()) {
            finish(room);
        }
    }

    private void finish(Room room) {
        room.setPhase(Phase.FINISHED);
        room.votes().clear();
        room.candidates().clear();
        room.players().forEach(Player::revealAll);
        room.log().add("The bunker is sealed with " + nicknames(room, room.alivePlayers().stream().map(Player::id).toList()) + " inside");
    }

    // ---------------------------------------------------------------- checks

    private static String nicknames(Room room, Collection<String> ids) {
        return String.join(", ", ids.stream().map(id -> room.player(id).map(Player::nickname).orElse("?")).toList());
    }

    private static Player requirePlayer(Room room, String playerId) {
        return room.player(playerId).orElseThrow(() -> new GameException("Unknown player"));
    }

    private static Player requireAlive(Room room, String playerId) {
        Player player = requirePlayer(room, playerId);
        if (!player.isAlive()) {
            throw new GameException(player.nickname() + " is no longer in the game");
        }
        return player;
    }

    private static void requireHost(Room room, String playerId) {
        if (!playerId.equals(room.hostId())) {
            throw new GameException("Only the host can do that");
        }
    }

    private static void requirePhase(Room room, Phase phase) {
        if (room.phase() != phase) {
            throw new GameException("You can't do that right now");
        }
    }
}
