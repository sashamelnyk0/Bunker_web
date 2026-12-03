package com.bunker.room;

import com.bunker.game.GameEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Moves every running game along: expired briefings, turns and votes, and the bots' moves. */
@Component
public class GameClock {

    private static final Logger log = LoggerFactory.getLogger(GameClock.class);

    private final RoomService rooms;
    private final GameEngine engine;
    private final RoomBroadcaster broadcaster;

    public GameClock(RoomService rooms, GameEngine engine, RoomBroadcaster broadcaster) {
        this.rooms = rooms;
        this.engine = engine;
        this.broadcaster = broadcaster;
    }

    @Scheduled(fixedDelay = 500)
    public void tick() {
        rooms.forEachRoom(room -> {
            try {
                if (engine.tick(room)) {
                    broadcaster.broadcast(room);
                }
            } catch (RuntimeException e) {
                log.error("Could not move room {} on", room.code(), e); // the other rooms still get their turn
            }
        });
    }
}
