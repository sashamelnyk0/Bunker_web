package com.bunker.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;

/** Plays a whole game over real HTTP + STOMP connections against the running server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GameFlowIntegrationTest {

    private static final ObjectMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    int port;

    private final List<Client> clients = new ArrayList<>();
    private final WebSocketStompClient stomp = newStompClient();

    private static WebSocketStompClient newStompClient() {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new JacksonJsonMessageConverter());
        return client;
    }

    @AfterEach
    void disconnect() {
        clients.forEach(c -> c.session.disconnect());
    }

    // ------------------------------------------------------------------ helpers

    private JsonNode post(String path, String nickname) throws Exception {
        return post(path, Map.of("nickname", nickname));
    }

    private JsonNode post(String path, Map<String, Object> body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isBetween(200, 299);
        return JSON.readTree(response.body());
    }

    private StompSession connect(String token) throws Exception {
        return stomp.connectAsync("ws://localhost:" + port + "/ws?token=" + token, new StompSessionHandlerAdapter() {
        }).get(5, TimeUnit.SECONDS);
    }

    class Client {
        final String id;
        final String code;
        final StompSession session;
        final BlockingQueue<JsonNode> topic = new LinkedBlockingQueue<>();
        final BlockingQueue<JsonNode> hand = new LinkedBlockingQueue<>();
        final BlockingQueue<JsonNode> errors = new LinkedBlockingQueue<>();
        final BlockingQueue<JsonNode> snapshot = new LinkedBlockingQueue<>();
        JsonNode lastHand;
        final JsonNode firstRoom;

        Client(JsonNode joinResult) throws Exception {
            id = joinResult.get("playerId").asString();
            code = joinResult.get("code").asString();
            session = connect(joinResult.get("playerToken").asString());
            subscribe("/topic/rooms/" + code, topic);
            subscribe("/user/queue/private", hand);
            subscribe("/user/queue/errors", errors);
            subscribe("/app/rooms/" + code + "/snapshot", snapshot);
            JsonNode snap = snapshot.poll(5, TimeUnit.SECONDS);
            assertThat(snap).as("snapshot").isNotNull();
            lastHand = snap.get("hand");
            firstRoom = snap.get("room");
            clients.add(this);
        }

        private void subscribe(String destination, BlockingQueue<JsonNode> queue) {
            session.subscribe(destination, new StompFrameHandler() {
                @Override
                public Type getPayloadType(StompHeaders headers) {
                    return JsonNode.class;
                }

                @Override
                public void handleFrame(StompHeaders headers, Object payload) {
                    queue.add((JsonNode) payload);
                }
            });
        }

        void send(String action, Object body) {
            session.send("/app/rooms/" + code + "/" + action, body);
        }

        /** Reads room updates until one matches; fails after 5 seconds. */
        JsonNode awaitRoom(Predicate<JsonNode> condition) throws InterruptedException {
            return awaitRoom(condition, 5000);
        }

        JsonNode awaitRoom(Predicate<JsonNode> condition, long millis) throws InterruptedException {
            long deadline = System.currentTimeMillis() + millis;
            while (System.currentTimeMillis() < deadline) {
                JsonNode room = topic.poll(100, TimeUnit.MILLISECONDS);
                drainHands();
                if (room != null && condition.test(room)) {
                    return room;
                }
            }
            return fail("No matching room update for " + id);
        }

        void drainHands() {
            JsonNode next;
            while ((next = hand.poll()) != null) {
                assertThat(next.get("playerId").asString()).as("private hand goes only to its owner").isEqualTo(id);
                lastHand = next;
            }
        }

        String card(String type) {
            for (JsonNode card : lastHand.get("cards")) {
                if (card.get("type").asString().equals(type)) {
                    return card.get("text").asString();
                }
            }
            return fail("no " + type + " card");
        }
    }

    /**
     * Each player, in turn order, reveals a card and ends the turn. The watcher sees every update, so
     * waiting for its view of the next turn keeps messages from different connections in order.
     */
    private void takeTurns(Client watcher, String trait, List<Client> inOrder) throws InterruptedException {
        for (int i = 0; i < inOrder.size(); i++) {
            Client player = inOrder.get(i);
            player.send("reveal", Map.of("trait", trait));
            player.send("end-turn", Map.of("playerId", player.id));
            if (i + 1 < inOrder.size()) {
                String next = inOrder.get(i + 1).id;
                watcher.awaitRoom(room -> next.equals(room.get("turnPlayerId").asString()));
            }
        }
    }

    private static Predicate<JsonNode> phase(String phase, int round) {
        return room -> room.get("phase").asString().equals(phase) && room.get("round").asInt() == round;
    }

    private static JsonNode playerIn(JsonNode room, String id) {
        for (JsonNode p : room.get("players")) {
            if (p.get("id").asString().equals(id)) {
                return p;
            }
        }
        return fail("player " + id + " not in room");
    }

    // ------------------------------------------------------------------ tests

    @Test
    void connectingWithAnUnknownTokenIsRejected() {
        // The handshake answers 403, so the connection fails at once instead of hanging.
        assertThatThrownBy(() -> connect("not-a-real-token")).isInstanceOf(ExecutionException.class);
    }

    @Test
    void aBotGameStartsAtOnceAndOneSkipOpensRoundOne() throws Exception {
        Client me = new Client(post("/api/rooms/bots", Map.of("nickname", "Solo", "bots", 3)));

        assertThat(me.firstRoom.get("phase").asString()).isEqualTo("BRIEFING");
        assertThat(me.firstRoom.get("players")).hasSize(4);
        assertThat(me.firstRoom.get("players")).filteredOn(p -> p.get("bot").asBoolean()).hasSize(3);
        assertThat(me.firstRoom.get("secondsLeft").asInt()).isBetween(1, 30);
        assertThat(me.firstRoom.get("briefingSkipsNeeded").asInt()).isEqualTo(1);
        assertThat(me.firstRoom.get("scenario").get("story").asString()).isNotBlank();

        me.send("skip-briefing", Map.of());
        JsonNode round1 = me.awaitRoom(phase("REVEAL", 1));
        assertThat(round1.get("turnPlayerId").asString()).isEqualTo(me.id);
        for (JsonNode p : round1.get("players")) {
            assertThat(p.get("revealedTraits").properties()).as("nothing is public yet").isEmpty();
        }
    }

    @Test
    void theServerClockMovesBotsOn() throws Exception {
        Client me = new Client(post("/api/rooms/bots", Map.of("nickname", "Solo", "bots", 3)));
        me.send("skip-briefing", Map.of());
        me.awaitRoom(phase("REVEAL", 1));
        me.send("reveal", Map.of("trait", "PROFESSION"));
        me.send("end-turn", Map.of("playerId", me.id));

        // Nobody sends anything now: the bot reveals because the server's clock says so.
        me.awaitRoom(room -> {
            for (JsonNode p : room.get("players")) {
                if (p.get("bot").asBoolean() && p.get("revealedTraits").has("PROFESSION")) {
                    return true;
                }
            }
            return false;
        }, 10_000);
    }

    @Test
    void fourPlayersPlayAFullGameWithoutLeakingHiddenCards() throws Exception {
        JsonNode created = post("/api/rooms", "Host");
        String code = created.get("code").asString();
        Client host = new Client(created);
        Client b = new Client(post("/api/rooms/" + code + "/join", "Bea"));
        Client c = new Client(post("/api/rooms/" + code + "/join", "Cal"));
        Client d = new Client(post("/api/rooms/" + code + "/join", "Dee"));

        // Only the host may start.
        b.send("start", Map.of());
        JsonNode error = b.errors.poll(5, TimeUnit.SECONDS);
        assertThat(error).isNotNull();
        assertThat(error.get("message").asString()).contains("host");

        host.send("start", Map.of());
        for (Client client : clients) {
            JsonNode room = client.awaitRoom(phase("BRIEFING", 0));
            assertThat(room.get("capacity").asInt()).isEqualTo(2);
            assertThat(room.get("scenario").get("title").asString()).isNotBlank();
        }
        // Half of the four players is enough to skip the story.
        host.send("skip-briefing", Map.of());
        b.send("skip-briefing", Map.of());
        host.awaitRoom(phase("REVEAL", 1));
        clients.forEach(Client::drainHands);
        assertThat(host.lastHand.get("cards")).hasSize(7);

        // Round 1: everyone reveals their profession.
        takeTurns(host, "PROFESSION", clients);
        JsonNode voting = host.awaitRoom(phase("VOTING", 1));

        String publicJson = voting.toString();
        for (Client cl : clients) {
            cl.drainHands();
            assertThat(publicJson).contains(cl.card("PROFESSION"));
            for (String hidden : List.of("BIOLOGY", "HEALTH", "HOBBY", "PHOBIA", "BAGGAGE", "FACT")) {
                assertThat(publicJson).as("hidden %s of %s", hidden, cl.id).doesNotContain(cl.card(hidden));
            }
        }

        // Everyone votes Dee out; Dee votes for the host.
        clients.forEach(cl -> cl.send("vote", Map.of("playerId", cl == d ? host.id : d.id)));
        JsonNode round2 = host.awaitRoom(phase("REVEAL", 2));
        assertThat(playerIn(round2, d.id).get("alive").asBoolean()).isFalse();

        // Dead players can't act any more.
        d.send("reveal", Map.of("trait", "HOBBY"));
        assertThat(d.errors.poll(5, TimeUnit.SECONDS)).isNotNull();

        // Round 2: the three survivors reveal a hobby, then vote Cal out.
        takeTurns(host, "HOBBY", List.of(host, b, c));
        host.awaitRoom(phase("VOTING", 2));
        List.of(host, b, c).forEach(cl -> cl.send("vote", Map.of("playerId", cl == c ? host.id : c.id)));

        JsonNode finished = host.awaitRoom(room -> room.get("phase").asString().equals("FINISHED"));
        assertThat(playerIn(finished, host.id).get("alive").asBoolean()).isTrue();
        assertThat(playerIn(finished, b.id).get("alive").asBoolean()).isTrue();
        for (JsonNode p : finished.get("players")) {
            assertThat(p.get("revealedTraits").properties()).as("all cards shown at the end").hasSize(7);
        }
    }
}
