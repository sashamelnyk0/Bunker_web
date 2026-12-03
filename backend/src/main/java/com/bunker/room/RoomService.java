package com.bunker.room;

import com.bunker.game.GameEngine;
import com.bunker.game.Player;
import com.bunker.game.Room;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Keeps all rooms in memory. Every change to a room goes through {@link #update}, which locks that room,
 * so two players acting at the same moment can't corrupt its state.
 */
@Service
public class RoomService {

    private static final String CODE_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ"; // no I or O: easy to read aloud
    private static final Duration IDLE_TIMEOUT = Duration.ofHours(2);

    private final GameEngine engine;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    /** playerToken -> who it belongs to. */
    private final Map<String, PlayerPrincipal> tokens = new ConcurrentHashMap<>();
    /** playerId -> number of open WebSocket sessions (a player may have several tabs). */
    private final Map<String, Integer> sessions = new ConcurrentHashMap<>();

    public RoomService(GameEngine engine) {
        this.engine = engine;
    }

    public JoinResult create(String nickname) {
        Room room = newRoom();
        try {
            return join(room.code(), nickname);
        } catch (RuntimeException e) {
            rooms.remove(room.code()); // invalid nickname: don't leave an empty room behind
            throw e;
        }
    }

    /** A room for one person and some bots, with the game already started. */
    public JoinResult createBotGame(String nickname, int bots) {
        Room room = newRoom();
        try {
            return update(room.code(), r -> {
                Player me = engine.join(r, nickname);
                engine.addBots(r, bots);
                engine.start(r, me.id());
                tokens.put(me.token(), new PlayerPrincipal(me.id(), r.code()));
                return new JoinResult(r.code(), me.id(), me.token());
            });
        } catch (RuntimeException e) {
            rooms.remove(room.code());
            throw e;
        }
    }

    private Room newRoom() {
        Room room;
        do {
            room = new Room(randomCode());
        } while (rooms.putIfAbsent(room.code(), room) != null);
        return room;
    }

    /** Visits every room under its lock, without counting as activity: untouched rooms still expire. */
    public void forEachRoom(Consumer<Room> action) {
        rooms.values().forEach(room -> {
            synchronized (room) {
                action.accept(room);
            }
        });
    }

    public JoinResult join(String code, String nickname) {
        return update(code, room -> {
            Player player = engine.join(room, nickname);
            tokens.put(player.token(), new PlayerPrincipal(player.id(), room.code()));
            return new JoinResult(room.code(), player.id(), player.token());
        });
    }

    /** Runs {@code action} with exclusive access to the room and returns its result. */
    public <T> T update(String code, Function<Room, T> action) {
        Room room = rooms.get(normalize(code));
        if (room == null) {
            throw new RoomNotFoundException(code);
        }
        synchronized (room) {
            room.touch();
            return action.apply(room);
        }
    }

    public Optional<PlayerPrincipal> authenticate(String token) {
        return Optional.ofNullable(token).map(tokens::get).filter(this::stillInRoom);
    }

    /** False once the room is gone or the host kicked the player from the lobby. */
    private boolean stillInRoom(PlayerPrincipal principal) {
        Room room = rooms.get(principal.roomCode());
        if (room == null) {
            return false;
        }
        synchronized (room) {
            return room.player(principal.playerId()).isPresent();
        }
    }

    /** Records a WebSocket session opening or closing; returns whether the player is now connected. */
    public boolean changeSessions(PlayerPrincipal principal, int delta) {
        int count = sessions.merge(principal.playerId(), delta, Integer::sum);
        if (count <= 0) {
            sessions.remove(principal.playerId());
        }
        return count > 0;
    }

    @Scheduled(fixedRate = 10 * 60 * 1000)
    public void removeIdleRooms() {
        Instant cutoff = Instant.now().minus(IDLE_TIMEOUT);
        rooms.values().removeIf(room -> {
            if (room.lastActivity().isAfter(cutoff)) {
                return false;
            }
            room.players().forEach(p -> {
                tokens.remove(p.token());
                sessions.remove(p.id());
            });
            return true;
        });
    }

    private String randomCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            code.append(CODE_LETTERS.charAt(random.nextInt(CODE_LETTERS.length())));
        }
        return code.toString();
    }

    private static String normalize(String code) {
        return code == null ? "" : code.strip().toUpperCase(Locale.ROOT);
    }
}
