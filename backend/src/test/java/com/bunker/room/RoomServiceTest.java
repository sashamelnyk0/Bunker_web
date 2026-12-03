package com.bunker.room;

import com.bunker.game.CardDeck;
import com.bunker.game.GameEngine;
import com.bunker.game.GameException;
import com.bunker.game.Room;
import com.bunker.game.Scenario;
import com.bunker.game.TraitType;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoomServiceTest {

    private final RoomService rooms = new RoomService(engine());

    private static GameEngine engine() {
        Map<TraitType, List<String>> traits = new EnumMap<>(TraitType.class);
        for (TraitType type : TraitType.values()) {
            traits.put(type, IntStream.range(0, 16).mapToObj(i -> type + "-" + i).toList());
        }
        Scenario flood = new Scenario("Flood", "Water everywhere", "It rained.", "1 year", List.of("Boat"));
        return new GameEngine(new CardDeck(traits, List.of(flood)), new Random(1), Clock.systemUTC());
    }

    private List<Room> allRooms() {
        List<Room> seen = new ArrayList<>();
        rooms.forEachRoom(seen::add);
        return seen;
    }

    @Test
    void failedBotGameLeavesNothingBehind() {
        assertThatThrownBy(() -> rooms.createBotGame("Me", 2)).isInstanceOf(GameException.class);
        assertThat(allRooms()).isEmpty();
    }

    @Test
    void forEachRoomDoesNotCountAsActivity() throws InterruptedException {
        rooms.createBotGame("Me", 3);
        Instant before = allRooms().get(0).lastActivity();
        Thread.sleep(20);
        assertThat(allRooms().get(0).lastActivity()).isEqualTo(before);
    }
}
