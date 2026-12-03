package com.bunker.game;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GameEngineTest {

    private final MutableClock clock = new MutableClock();
    private GameEngine engine;
    private Room room;

    @BeforeEach
    void setUp() {
        Map<TraitType, List<String>> traits = new EnumMap<>(TraitType.class);
        for (TraitType type : TraitType.values()) {
            traits.put(type, IntStream.range(0, 16).mapToObj(i -> type + "-" + i).toList());
        }
        CardDeck deck = new CardDeck(traits, List.of(new Scenario("Flood", "Water everywhere", "It rained.", "1 year", List.of("Boat"))));
        engine = new GameEngine(deck, new Random(42), clock);
        room = new Room("ABCDEF");
    }

    private List<Player> joinPlayers(int count) {
        return IntStream.range(0, count).mapToObj(i -> engine.join(room, "p" + i)).toList();
    }

    /** A game past the briefing: round 1, first player's turn. */
    private List<Player> startedGame(int count) {
        List<Player> players = joinPlayers(count);
        engine.start(room, players.get(0).id());
        players.forEach(p -> {
            if (room.phase() == Phase.BRIEFING) engine.skipBriefing(room, p.id());
        });
        return players;
    }

    /** One whole turn: the player reveals the card and ends the turn. */
    private void takeTurn(Player p, TraitType type) {
        engine.reveal(room, p.id(), type);
        engine.endTurn(room, p.id(), p.id());
    }

    /** Players must be given in turn order. */
    private void everyoneRevealsProfession(List<Player> players) {
        players.stream().filter(Player::isAlive).forEach(p -> takeTurn(p, TraitType.PROFESSION));
    }

    private void passTime(int seconds) {
        clock.advance(Duration.ofSeconds(seconds));
        engine.tick(room);
    }

    /** Every alive player votes; voteOf picks the target for each voter. */
    private void everyoneVotes(java.util.function.Function<Player, Player> voteOf) {
        room.alivePlayers().forEach(p -> engine.vote(room, p.id(), voteOf.apply(p).id()));
    }

    // --- lobby ---

    @Test
    void firstPlayerToJoinBecomesHost() {
        List<Player> players = joinPlayers(2);
        assertThat(room.hostId()).isEqualTo(players.get(0).id());
        assertThat(players.get(0).token()).isNotBlank().isNotEqualTo(players.get(1).token());
    }

    @Test
    void nicknamesMustBeUniqueIgnoringCase() {
        engine.join(room, "Alex");
        assertThatThrownBy(() -> engine.join(room, "alex")).isInstanceOf(GameException.class);
    }

    @Test
    void cannotJoinAfterStart() {
        startedGame(4);
        assertThatThrownBy(() -> engine.join(room, "late")).isInstanceOf(GameException.class);
    }

    @Test
    void cannotJoinFullRoom() {
        joinPlayers(GameEngine.MAX_PLAYERS);
        assertThatThrownBy(() -> engine.join(room, "extra")).isInstanceOf(GameException.class);
    }

    @Test
    void onlyHostCanKickInLobby() {
        List<Player> players = joinPlayers(3);
        assertThatThrownBy(() -> engine.kick(room, players.get(1).id(), players.get(2).id()))
                .isInstanceOf(GameException.class);
        engine.kick(room, players.get(0).id(), players.get(2).id());
        assertThat(room.players()).hasSize(2);
    }

    // --- start ---

    @Test
    void onlyHostCanStart() {
        List<Player> players = joinPlayers(4);
        assertThatThrownBy(() -> engine.start(room, players.get(1).id())).isInstanceOf(GameException.class);
    }

    @Test
    void needsAtLeastFourPlayers() {
        List<Player> players = joinPlayers(3);
        assertThatThrownBy(() -> engine.start(room, players.get(0).id())).isInstanceOf(GameException.class);
    }

    @Test
    void startDealsDistinctTraitsAndSetsCapacity() {
        List<Player> players = startedGame(7);

        assertThat(room.phase()).isEqualTo(Phase.REVEAL);
        assertThat(room.round()).isEqualTo(1);
        assertThat(room.capacity()).isEqualTo(3);
        assertThat(room.scenario().title()).isEqualTo("Flood");
        for (Player p : players) {
            assertThat(p.traits()).containsOnlyKeys(TraitType.values());
            assertThat(p.revealed()).isEmpty();
        }
        List<String> professions = players.stream().map(p -> p.traits().get(TraitType.PROFESSION)).toList();
        assertThat(professions).doesNotHaveDuplicates();
    }

    // --- reveal ---

    @Test
    void firstRoundRevealMustBeProfession() {
        List<Player> players = startedGame(4);
        assertThatThrownBy(() -> engine.reveal(room, players.get(0).id(), TraitType.HOBBY))
                .isInstanceOf(GameException.class);
    }

    @Test
    void onlyOneRevealPerRound() {
        List<Player> players = startedGame(4);
        engine.reveal(room, players.get(0).id(), TraitType.PROFESSION);
        assertThatThrownBy(() -> engine.reveal(room, players.get(0).id(), TraitType.PROFESSION))
                .isInstanceOf(GameException.class);
    }

    @Test
    void votingStartsWhenEveryoneRevealed() {
        List<Player> players = startedGame(4);
        everyoneRevealsProfession(players.subList(0, 3));
        assertThat(room.phase()).isEqualTo(Phase.REVEAL);

        takeTurn(players.get(3), TraitType.PROFESSION);
        assertThat(room.phase()).isEqualTo(Phase.VOTING);
    }

    @Test
    void cannotRevealSameTraitTwice() {
        List<Player> players = startedGame(4);
        everyoneRevealsProfession(players);
        everyoneVotes(p -> p == players.get(0) ? players.get(1) : players.get(0));

        assertThatThrownBy(() -> engine.reveal(room, players.get(1).id(), TraitType.PROFESSION))
                .isInstanceOf(GameException.class);
    }

    // --- voting ---

    @Test
    void cannotVoteForSelfOrTwice() {
        List<Player> players = startedGame(4);
        everyoneRevealsProfession(players);
        Player a = players.get(0);
        assertThatThrownBy(() -> engine.vote(room, a.id(), a.id())).isInstanceOf(GameException.class);
        engine.vote(room, a.id(), players.get(1).id());
        assertThatThrownBy(() -> engine.vote(room, a.id(), players.get(2).id())).isInstanceOf(GameException.class);
    }

    @Test
    void majorityVoteEliminatesAndStartsNextRound() {
        List<Player> players = startedGame(5);
        Player target = players.get(4);
        everyoneRevealsProfession(players);
        everyoneVotes(p -> p == target ? players.get(0) : target);

        assertThat(target.isAlive()).isFalse();
        assertThat(room.phase()).isEqualTo(Phase.REVEAL);
        assertThat(room.round()).isEqualTo(2);
        assertThat(room.votes()).isEmpty();
        assertThat(room.lastTally()).containsEntry(target.id(), 4);
    }

    @Test
    void tieLeadsToRevoteAmongTiedPlayersOnly() {
        List<Player> players = startedGame(4);
        Player a = players.get(0), b = players.get(1), c = players.get(2), d = players.get(3);
        everyoneRevealsProfession(players);
        // a and b each get 2 votes
        engine.vote(room, a.id(), b.id());
        engine.vote(room, b.id(), a.id());
        engine.vote(room, c.id(), a.id());
        engine.vote(room, d.id(), b.id());

        assertThat(room.phase()).isEqualTo(Phase.VOTING);
        assertThat(room.candidates()).containsExactlyInAnyOrder(a.id(), b.id());
        assertThatThrownBy(() -> engine.vote(room, a.id(), c.id())).isInstanceOf(GameException.class);

        engine.vote(room, a.id(), b.id());
        engine.vote(room, b.id(), a.id());
        engine.vote(room, c.id(), b.id());
        engine.vote(room, d.id(), b.id());

        assertThat(b.isAlive()).isFalse();
        assertThat(room.candidates()).isEmpty();
    }

    @Test
    void revoteTieMovesOnWithoutElimination() {
        List<Player> players = startedGame(4);
        Player a = players.get(0), b = players.get(1), c = players.get(2), d = players.get(3);
        everyoneRevealsProfession(players);
        for (int i = 0; i < 2; i++) {
            engine.vote(room, a.id(), b.id());
            engine.vote(room, b.id(), a.id());
            engine.vote(room, c.id(), a.id());
            engine.vote(room, d.id(), b.id());
        }
        assertThat(room.alivePlayers()).hasSize(4);
        assertThat(room.phase()).isEqualTo(Phase.REVEAL);
        assertThat(room.round()).isEqualTo(2);
    }

    // --- end of game ---

    @Test
    void gameEndsWhenAlivePlayersFitCapacityAndAllCardsAreShown() {
        List<Player> players = startedGame(4); // capacity 2
        Player a = players.get(0);

        for (int round = 1; round <= 2; round++) {
            TraitType trait = round == 1 ? TraitType.PROFESSION : TraitType.HOBBY;
            room.alivePlayers().forEach(p -> takeTurn(p, trait));
            Player target = room.alivePlayers().get(room.alivePlayers().size() - 1);
            everyoneVotes(p -> p == target ? a : target);
        }

        assertThat(room.phase()).isEqualTo(Phase.FINISHED);
        assertThat(room.alivePlayers()).hasSize(2);
        players.forEach(p -> assertThat(p.revealed()).containsExactlyInAnyOrder(TraitType.values()));
    }

    @Test
    void playersWithNothingLeftToRevealAreSkipped() {
        List<Player> players = startedGame(4);
        players.forEach(p -> {
            for (TraitType t : TraitType.values()) {
                if (t != TraitType.PROFESSION) p.reveal(t, 0);
            }
        });
        everyoneRevealsProfession(players);
        // No player has an unrevealed trait, so after the vote the next round goes straight to voting.
        Player a = players.get(0), b = players.get(1), c = players.get(2), d = players.get(3);
        engine.vote(room, a.id(), b.id());
        engine.vote(room, b.id(), a.id());
        engine.vote(room, c.id(), a.id());
        engine.vote(room, d.id(), b.id());
        engine.vote(room, a.id(), b.id());
        engine.vote(room, b.id(), a.id());
        engine.vote(room, c.id(), a.id());
        engine.vote(room, d.id(), b.id());

        assertThat(room.round()).isEqualTo(2);
        assertThat(room.phase()).isEqualTo(Phase.VOTING);
    }

    @Test
    void hostKickDuringGameEliminatesPlayerAndKeepsGameMoving() {
        List<Player> players = startedGame(5);
        everyoneRevealsProfession(players.subList(0, 4));
        engine.kick(room, players.get(0).id(), players.get(4).id());

        assertThat(players.get(4).isAlive()).isFalse();
        assertThat(room.phase()).isEqualTo(Phase.VOTING);
    }

    // --- briefing ---

    @Test
    void startBeginsWithBriefing() {
        List<Player> players = joinPlayers(4);
        engine.start(room, players.get(0).id());

        assertThat(room.phase()).isEqualTo(Phase.BRIEFING);
        assertThat(room.round()).isZero();
        assertThat(room.deadline()).isEqualTo(clock.instant().plusSeconds(30));
        assertThatThrownBy(() -> engine.reveal(room, players.get(0).id(), TraitType.PROFESSION))
                .isInstanceOf(GameException.class);
    }

    @Test
    void briefingEndsWhenHalfThePlayersSkip() {
        List<Player> players = joinPlayers(4);
        engine.start(room, players.get(0).id());
        engine.skipBriefing(room, players.get(2).id());
        engine.skipBriefing(room, players.get(2).id());
        assertThat(room.phase()).isEqualTo(Phase.BRIEFING);
        assertThat(room.briefingSkips()).containsExactly(players.get(2).id());

        engine.skipBriefing(room, players.get(3).id());
        assertThat(room.phase()).isEqualTo(Phase.REVEAL);
        assertThat(room.round()).isEqualTo(1);
        assertThat(room.turnPlayerId()).isEqualTo(players.get(0).id());
    }

    @Test
    void briefingNeedsHalfRoundedUp() {
        List<Player> players = joinPlayers(5);
        engine.start(room, players.get(0).id());
        assertThat(GameEngine.briefingSkipsNeeded(room)).isEqualTo(3);
    }

    @Test
    void briefingEndsAtDeadline() {
        List<Player> players = joinPlayers(4);
        engine.start(room, players.get(0).id());
        clock.advance(Duration.ofSeconds(29));
        assertThat(engine.tick(room)).isFalse();
        clock.advance(Duration.ofSeconds(1));
        assertThat(engine.tick(room)).isTrue();
        assertThat(room.phase()).isEqualTo(Phase.REVEAL);
    }

    // --- turns ---

    @Test
    void onlyTurnHolderMayReveal() {
        List<Player> players = startedGame(4);
        assertThatThrownBy(() -> engine.reveal(room, players.get(1).id(), TraitType.PROFESSION))
                .isInstanceOf(GameException.class).hasMessageContaining("turn");
    }

    @Test
    void revealKeepsTheTurnUntilEnded() {
        List<Player> players = startedGame(4);
        Player a = players.get(0);
        engine.reveal(room, a.id(), TraitType.PROFESSION);
        assertThat(room.turnPlayerId()).isEqualTo(a.id());
        engine.endTurn(room, a.id(), a.id());
        assertThat(room.turnPlayerId()).isEqualTo(players.get(1).id());
    }

    @Test
    void endTurnWithoutRevealRevealsACard() {
        List<Player> players = startedGame(4);
        engine.endTurn(room, players.get(0).id(), players.get(0).id());
        assertThat(players.get(0).revealed()).containsExactly(TraitType.PROFESSION);
    }

    @Test
    void turnDeadlineRevealsAndPassesOn() {
        List<Player> players = startedGame(4);
        passTime(30);
        assertThat(players.get(0).revealed()).containsExactly(TraitType.PROFESSION);
        assertThat(room.turnPlayerId()).isEqualTo(players.get(1).id());
        assertThat(room.deadline()).isEqualTo(clock.instant().plusSeconds(30));
    }

    @Test
    void staleEndTurnIsIgnored() {
        List<Player> players = startedGame(4);
        Player a = players.get(0);
        engine.endTurn(room, a.id(), a.id());
        engine.endTurn(room, a.id(), a.id());
        assertThat(room.turnPlayerId()).isEqualTo(players.get(1).id());
        assertThat(players.get(1).revealed()).isEmpty();
    }

    @Test
    void othersCannotEndYourTurn() {
        List<Player> players = startedGame(4);
        assertThatThrownBy(() -> engine.endTurn(room, players.get(1).id(), players.get(0).id()))
                .isInstanceOf(GameException.class);
    }

    // --- vote timer ---

    @Test
    void voteDeadlineCountsCastVotes() {
        List<Player> players = startedGame(5);
        everyoneRevealsProfession(players);
        engine.vote(room, players.get(0).id(), players.get(4).id());
        passTime(30);
        assertThat(players.get(4).isAlive()).isFalse();
    }

    @Test
    void voteDeadlineWithNoVotesStartsNextRound() {
        List<Player> players = startedGame(4);
        everyoneRevealsProfession(players);
        passTime(30);
        assertThat(room.alivePlayers()).hasSize(4);
        assertThat(room.phase()).isEqualTo(Phase.REVEAL);
        assertThat(room.round()).isEqualTo(2);
        assertThat(room.log()).contains("Nobody voted: nobody leaves this round");
    }

    @Test
    void idleGameKeepsAdvancing() {
        startedGame(4);
        for (int i = 0; i < 50; i++) {
            passTime(30);
        }
        assertThat(room.round()).isGreaterThan(7); // past the point where every card is on record
    }

    @Test
    void kickingTurnHolderPassesTheTurn() {
        List<Player> players = startedGame(5);
        takeTurn(players.get(0), TraitType.PROFESSION);
        engine.kick(room, players.get(0).id(), players.get(1).id());
        assertThat(room.turnPlayerId()).isEqualTo(players.get(2).id());
    }

    @Test
    void kickDuringBriefingRechecksSkips() {
        List<Player> players = joinPlayers(5);
        engine.start(room, players.get(0).id());
        engine.skipBriefing(room, players.get(0).id());
        engine.skipBriefing(room, players.get(1).id());
        engine.kick(room, players.get(0).id(), players.get(4).id());
        assertThat(room.phase()).isEqualTo(Phase.REVEAL);
    }

    // --- bots ---

    /** A started game against bots, past the briefing: round 1, the human's turn. */
    private Player startedBotGame(int bots) {
        Player me = engine.join(room, "Me");
        engine.addBots(room, bots);
        engine.start(room, me.id());
        engine.skipBriefing(room, me.id());
        return me;
    }

    private Player turnHolder() {
        return room.player(room.turnPlayerId()).orElseThrow();
    }

    @Test
    void addBotsFillsTheRoom() {
        engine.join(room, "Me");
        engine.addBots(room, 3);

        assertThat(room.players()).hasSize(4);
        assertThat(room.players()).filteredOn(Player::isBot).hasSize(3).allMatch(Player::isConnected);
        assertThat(room.players()).extracting(Player::nickname).doesNotHaveDuplicates();
        assertThat(room.isBotGame()).isTrue();
    }

    @Test
    void botCountMustBeThreeToFifteen() {
        engine.join(room, "Me");
        assertThatThrownBy(() -> engine.addBots(room, 2)).isInstanceOf(GameException.class);
        assertThatThrownBy(() -> engine.addBots(room, 16)).isInstanceOf(GameException.class);
        assertThat(room.players()).hasSize(1);
    }

    @Test
    void nobodyJoinsABotGame() {
        engine.join(room, "Me");
        engine.addBots(room, 3);
        assertThatThrownBy(() -> engine.join(room, "Friend"))
                .isInstanceOf(GameException.class).hasMessageContaining("bots");
    }

    @Test
    void botNamesNeverCollideWithYours() {
        engine.join(room, "vera");
        engine.addBots(room, 15);
        assertThat(room.players()).extracting(p -> p.nickname().toLowerCase()).doesNotHaveDuplicates().hasSize(16);
    }

    @Test
    void oneSkipEndsBriefingAgainstBots() {
        Player me = startedBotGame(5);
        assertThat(room.phase()).isEqualTo(Phase.REVEAL);
        assertThat(room.turnPlayerId()).isEqualTo(me.id());
    }

    @Test
    void botRevealsAfterThreeSecondsAndKeepsTheTurn() {
        Player me = startedBotGame(3);
        takeTurn(me, TraitType.PROFESSION);
        Player bot = turnHolder();

        passTime(2);
        assertThat(bot.revealed()).isEmpty();
        passTime(1);
        assertThat(bot.revealed()).containsExactly(TraitType.PROFESSION);
        assertThat(room.turnPlayerId()).isEqualTo(bot.id());
        passTime(27);
        assertThat(room.turnPlayerId()).isNotEqualTo(bot.id());
        assertThat(bot.revealed()).containsExactly(TraitType.PROFESSION);
    }

    @Test
    void humanMaySkipABotTurn() {
        Player me = startedBotGame(3);
        takeTurn(me, TraitType.PROFESSION);
        Player bot = turnHolder();

        engine.endTurn(room, me.id(), bot.id());
        assertThat(bot.revealed()).containsExactly(TraitType.PROFESSION);
        assertThat(room.turnPlayerId()).isNotEqualTo(bot.id());
    }

    @Test
    void botsVoteBeforeTheDeadline() {
        Player me = startedBotGame(3);
        takeTurn(me, TraitType.PROFESSION);
        while (room.phase() == Phase.REVEAL) {
            engine.endTurn(room, me.id(), room.turnPlayerId());
        }
        engine.vote(room, me.id(), room.alivePlayers().get(1).id());
        passTime(6);
        // Everyone voted, so the vote was counted long before its 30 seconds ran out.
        assertThat(room.lastTally().values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(4);
    }

    @Test
    void eliminatedHumanCanStillSkipBots() {
        Player me = startedBotGame(5);
        takeTurn(me, TraitType.PROFESSION);
        while (room.phase() == Phase.REVEAL) {
            engine.endTurn(room, me.id(), room.turnPlayerId());
        }
        me.setAlive(false);
        passTime(30);
        while (room.phase() == Phase.VOTING) {
            passTime(30);
        }
        Player bot = turnHolder();
        engine.endTurn(room, me.id(), bot.id());
        assertThat(room.turnPlayerId()).isNotEqualTo(bot.id());
    }

    @Test
    void botGameFinishesByItself() {
        for (int bots : new int[] {GameEngine.MIN_BOTS, GameEngine.MAX_BOTS}) {
            room = new Room("ABCDEF");
            startedBotGame(bots);
            for (int second = 0; second < 40_000 && room.phase() != Phase.FINISHED; second++) {
                passTime(1);
            }
            assertThat(room.phase()).isEqualTo(Phase.FINISHED);
            assertThat(room.alivePlayers()).hasSize(room.capacity());
        }
    }
}
