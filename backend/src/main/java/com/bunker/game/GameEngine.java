package com.bunker.game;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * All game rules. Stateless apart from the deck, random source and clock: every method takes the Room it changes.
 * Callers must not use one Room from two threads at once (RoomService locks per room).
 */
public class GameEngine {

    public static final int MIN_PLAYERS = 4;
    public static final int MAX_PLAYERS = 16;
    public static final int MAX_NICKNAME_LENGTH = 20;

    public static final Duration BRIEFING_TIME = Duration.ofSeconds(30);
    public static final Duration TURN_TIME = Duration.ofSeconds(30);
    public static final Duration VOTE_TIME = Duration.ofSeconds(30);

    public static final int MIN_BOTS = MIN_PLAYERS - 1;
    public static final int MAX_BOTS = MAX_PLAYERS - 1;
    private static final Duration BOT_REVEAL_DELAY = Duration.ofSeconds(3);
    private static final int BOT_VOTE_MIN_MILLIS = 2000;
    private static final int BOT_VOTE_MAX_MILLIS = 6000;
    private static final List<String> BOT_NAMES = List.of("Vera", "Anton", "Halyna", "Boris", "Nadia", "Taras",
            "Oksana", "Viktor", "Daryna", "Maksym", "Larysa", "Roman", "Sofiia", "Petro", "Yulia", "Danylo", "Iryna");

    private final CardDeck deck;
    private final Random random;
    private final Clock clock;

    public GameEngine(CardDeck deck, Random random, Clock clock) {
        if (deck.maxPlayers() < MAX_PLAYERS) {
            throw new IllegalArgumentException("Deck needs at least " + MAX_PLAYERS + " cards of every trait type");
        }
        this.deck = deck;
        this.random = random;
        this.clock = clock;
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
        if (room.isBotGame()) {
            throw new GameException("This is a game against bots");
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

    /** Fills a fresh room, holding only its creator, with computer players. */
    public void addBots(Room room, int count) {
        requirePhase(room, Phase.LOBBY);
        if (room.players().size() != 1) {
            throw new GameException("Bots can only join an empty room");
        }
        if (count < MIN_BOTS || count > MAX_BOTS) {
            throw new GameException("Choose " + MIN_BOTS + " to " + MAX_BOTS + " bots");
        }
        String human = room.players().iterator().next().nickname();
        BOT_NAMES.stream()
                .filter(name -> !name.equalsIgnoreCase(human))
                .limit(count)
                .forEach(name -> {
                    Player bot = new Player(UUID.randomUUID().toString(), name, UUID.randomUUID().toString(), true);
                    bot.setConnected(true);
                    room.addPlayer(bot);
                });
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
            case BRIEFING, REVEAL, VOTING -> {
                if (!target.isAlive()) {
                    throw new GameException(target.nickname() + " is already out");
                }
                room.log().add(target.nickname() + " was removed by the host");
                eliminate(room, target);
                // Their vote, and votes for them, no longer count.
                room.votes().remove(targetId);
                room.votes().values().removeIf(targetId::equals);
                room.candidates().remove(targetId);
                room.briefingSkips().remove(targetId);
                switch (room.phase()) {
                    case BRIEFING -> endBriefingIfSkipped(room);
                    case REVEAL -> {
                        if (targetId.equals(room.turnPlayerId())) {
                            nextTurn(room);
                        }
                    }
                    case VOTING -> resolveIfEveryoneVoted(room);
                    default -> {
                    }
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
        room.briefingSkips().clear();
        room.setPhase(Phase.BRIEFING);
        room.setDeadline(clock.instant().plus(BRIEFING_TIME));
    }

    // ---------------------------------------------------------------- briefing

    /** A vote to cut the briefing short. Pressing twice counts once. */
    public void skipBriefing(Room room, String playerId) {
        requirePhase(room, Phase.BRIEFING);
        requireAlive(room, playerId);
        room.briefingSkips().add(playerId);
        endBriefingIfSkipped(room);
    }

    /** Half of the human players, rounded up. */
    public static int briefingSkipsNeeded(Room room) {
        long humans = room.alivePlayers().stream().filter(p -> !p.isBot()).count();
        return (int) ((humans + 1) / 2);
    }

    private void endBriefingIfSkipped(Room room) {
        if (room.briefingSkips().size() >= briefingSkipsNeeded(room)) {
            startRound(room, 1);
        }
    }

    // ---------------------------------------------------------------- reveal

    public void reveal(Room room, String playerId, TraitType type) {
        requirePhase(room, Phase.REVEAL);
        Player player = requireAlive(room, playerId);
        if (!playerId.equals(room.turnPlayerId())) {
            throw new GameException("It isn't your turn");
        }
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
    }

    /**
     * Ends the turn of {@code turnPlayerId}. Naming the turn makes a late or double press harmless:
     * if that turn is already over, nothing happens.
     */
    public void endTurn(Room room, String requesterId, String turnPlayerId) {
        if (room.phase() != Phase.REVEAL || !room.turnPlayerId().equals(turnPlayerId)) {
            return;
        }
        boolean skippingABot = requirePlayer(room, turnPlayerId).isBot() && !requirePlayer(room, requesterId).isBot();
        if (!requesterId.equals(turnPlayerId) && !skippingABot) {
            throw new GameException("It isn't your turn");
        }
        finishTurn(room);
    }

    /** A player who revealed nothing during the turn has a card revealed for them. */
    private void finishTurn(Room room) {
        Player player = room.player(room.turnPlayerId()).orElseThrow();
        if (player.lastRevealRound() != room.round()) {
            player.reveal(randomAllowedCard(room, player), room.round());
        }
        nextTurn(room);
    }

    private TraitType randomAllowedCard(Room room, Player player) {
        if (room.round() == 1) {
            return TraitType.PROFESSION;
        }
        List<TraitType> hidden = player.traits().keySet().stream().filter(t -> !player.revealed().contains(t)).toList();
        return hidden.get(random.nextInt(hidden.size()));
    }

    /** Gives the turn to the first player in join order who still owes a card this round. */
    private void nextTurn(Room room) {
        room.alivePlayers().stream()
                .filter(p -> p.lastRevealRound() != room.round() && p.hasUnrevealedTraits())
                .findFirst()
                .ifPresentOrElse(p -> {
                    room.setTurnPlayerId(p.id());
                    room.setDeadline(clock.instant().plus(TURN_TIME));
                    room.botDue().clear();
                    if (p.isBot()) {
                        room.botDue().put(p.id(), clock.instant().plus(BOT_REVEAL_DELAY));
                    }
                }, () -> startVoting(room));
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
        resolveIfEveryoneVoted(room);
    }

    // ---------------------------------------------------------------- clock

    /** Acts on whatever time has made due: bot moves and expired deadlines. Returns true if the room changed. */
    public boolean tick(Room room) {
        boolean botActed = moveBots(room);
        if (room.deadline() == null || clock.instant().isBefore(room.deadline())) {
            return botActed;
        }
        switch (room.phase()) {
            case BRIEFING -> startRound(room, 1);
            case REVEAL -> finishTurn(room);
            case VOTING -> resolveVote(room);
            default -> {
                return botActed;
            }
        }
        return true;
    }

    private boolean moveBots(Room room) {
        boolean acted = false;
        if (room.phase() == Phase.REVEAL && botIsDue(room, room.turnPlayerId())) {
            Player bot = room.player(room.turnPlayerId()).orElseThrow();
            if (bot.lastRevealRound() != room.round()) {
                bot.reveal(randomAllowedCard(room, bot), room.round());
                acted = true;
            }
        }
        for (Player bot : room.alivePlayers()) {
            // A bot's vote can end this vote, so check the phase again each time.
            if (room.phase() != Phase.VOTING || !botIsDue(room, bot.id())) {
                continue;
            }
            List<Player> eligible = room.alivePlayers().stream()
                    .filter(p -> p != bot)
                    .filter(p -> room.candidates().isEmpty() || room.candidates().contains(p.id()))
                    .toList();
            if (!eligible.isEmpty() && !room.votes().containsKey(bot.id())) {
                vote(room, bot.id(), eligible.get(random.nextInt(eligible.size())).id());
                acted = true;
            }
        }
        return acted;
    }

    /** True once, when the bot's moment has come. */
    private boolean botIsDue(Room room, String playerId) {
        Instant due = room.botDue().get(playerId);
        if (due == null || clock.instant().isBefore(due)) {
            return false;
        }
        room.botDue().remove(playerId);
        return true;
    }

    // ---------------------------------------------------------------- flow

    private void resolveIfEveryoneVoted(Room room) {
        if (room.alivePlayers().stream().allMatch(p -> room.votes().containsKey(p.id()))) {
            resolveVote(room);
        }
    }

    private void startRound(Room room, int round) {
        room.setRound(round);
        room.setPhase(Phase.REVEAL);
        room.votes().clear();
        room.candidates().clear();
        room.setTurnPlayerId(null);
        nextTurn(room); // goes straight to voting if nobody has anything left to reveal
    }

    private void startVoting(Room room) {
        room.setPhase(Phase.VOTING);
        room.votes().clear();
        room.setTurnPlayerId(null);
        room.setDeadline(clock.instant().plus(VOTE_TIME));
        room.botDue().clear();
        room.alivePlayers().stream().filter(Player::isBot).forEach(bot -> room.botDue().put(bot.id(),
                clock.instant().plusMillis(random.nextInt(BOT_VOTE_MIN_MILLIS, BOT_VOTE_MAX_MILLIS + 1))));
    }

    private void resolveVote(Room room) {
        Map<String, Integer> tally = new HashMap<>();
        room.votes().values().forEach(target -> tally.merge(target, 1, Integer::sum));
        room.lastTally().clear();
        tally.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(e -> room.lastTally().put(e.getKey(), e.getValue()));

        if (tally.isEmpty()) {
            room.log().add("Nobody voted: nobody leaves this round");
            startRound(room, room.round() + 1);
            return;
        }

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
            startVoting(room);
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
        room.setDeadline(null);
        room.setTurnPlayerId(null);
        room.botDue().clear();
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
