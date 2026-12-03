package com.bunker.api;

import com.bunker.room.JoinResult;
import com.bunker.room.RoomBroadcaster;
import com.bunker.room.RoomService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    public record NicknameRequest(String nickname) {
    }

    public record BotGameRequest(String nickname, int bots) {
    }

    private final RoomService rooms;
    private final RoomBroadcaster broadcaster;

    public RoomController(RoomService rooms, RoomBroadcaster broadcaster) {
        this.rooms = rooms;
        this.broadcaster = broadcaster;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JoinResult create(@RequestBody NicknameRequest request) {
        return rooms.create(request.nickname());
    }

    @PostMapping("/bots")
    @ResponseStatus(HttpStatus.CREATED)
    public JoinResult createBotGame(@RequestBody BotGameRequest request) {
        return rooms.createBotGame(request.nickname(), request.bots());
    }

    @PostMapping("/{code}/join")
    public JoinResult join(@PathVariable String code, @RequestBody NicknameRequest request) {
        JoinResult result = rooms.join(code, request.nickname());
        rooms.update(code, room -> {
            broadcaster.broadcast(room); // others in the lobby see the new player
            return null;
        });
        return result;
    }
}
