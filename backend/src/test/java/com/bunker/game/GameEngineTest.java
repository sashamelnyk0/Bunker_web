package com.bunker.game;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GameEngineTest {

    private GameEngine engine;
    private Room room;

    @BeforeEach
    void setUp() {
        Map<TraitType, List<String>> traits = new EnumMap<>(TraitType.class);
        for (TraitType type : TraitType.values()) {
            traits.put(type, IntStream.range(0, 16).mapToObj(i -> type + "-" + i).toList());
        }
        CardDeck deck = new CardDeck(traits, List.of(new Scenario("Flood", "Water everywhere", "1 year", List.of("Boat"))));
        engine = new GameEngine(deck, new Random(42));
        room = new Room("ABCDEF");
    }

    private List<Player> joinPlayers(int count) {
        return IntStream.range(0, count).mapToObj(i -> engine.join(room, "p" + i)).toList();
    }

    private List<Player> startedGame(int count) {
        List<Player> players = joinPlayers(count);
        engine.start(room, players.get(0).id());
        return players;
    }

    private void everyoneRevealsProfession(List<Player> players) {
        players.stream().filter(Player::isAlive).forEach(p -> engine.reveal(room, p.id(), TraitType.PROFESSION));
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

        engine.reveal(room, players.get(3).id(), TraitType.PROFESSION);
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
            room.alivePlayers().forEach(p -> engine.reveal(room, p.id(), trait));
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
}
