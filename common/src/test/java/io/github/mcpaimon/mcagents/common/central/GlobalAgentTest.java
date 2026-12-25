package io.github.mcpaimon.mcagents.common.central;

import io.github.mcengine.mclibs.common.central.CentralHttpClient;
import java.time.Duration;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks what {@link GlobalAgent} sends to {@code /api/mcagents/ask_global} and how it
 * renders the answer, against a local HTTP stub standing in for the central server.
 */
class GlobalAgentTest {

    /** The stub central server. */
    private HttpServer server;

    /** The status the stub answers with. */
    private int status;

    /** The body the stub answers with. */
    private String reply;

    /** The last request body the stub received. */
    private final AtomicReference<String> received = new AtomicReference<>();

    /** The last Authorization header the stub received. */
    private final AtomicReference<String> authorization = new AtomicReference<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/mcagents/ask_global", exchange -> {
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static GlobalAgent agent(String url, String token, int seconds) {
        return new GlobalAgent(new CentralHttpClient(url, token, Duration.ofSeconds(seconds)));
    }

    private GlobalAgent client() {
        return agent("http://127.0.0.1:" + server.getAddress().getPort() + "/", "secret-token", 5);
    }

    @Test
    @DisplayName("Sends the question, the caller's key and the model, and renders the answer with sources")
    void sendsQuestionAndRendersSources() {
        status = 200;
        reply = "{\"answer\":\"Diamonds sit lowest at Y -59.\",\"sources\":[{\"type\":\"web\",\"title\":\"Wiki\",\"ref\":\"https://minecraft.wiki\"}],\"model\":\"m\",\"steps\":2,\"total_tokens\":10}";

        String answer = client().ask("Where are diamonds?", "sk-or-player", "openrouter/free", null, true).join();

        JsonObject sent = JsonParser.parseString(received.get()).getAsJsonObject();
        assertEquals("Where are diamonds?", sent.get("question").getAsString());
        assertEquals("sk-or-player", sent.get("token").getAsString());
        assertEquals("openrouter/free", sent.get("model").getAsString());
        assertTrue(sent.get("include_logs").getAsBoolean());
        assertEquals("Bearer secret-token", authorization.get());
        assertEquals("Diamonds sit lowest at Y -59.\n\nSources:\n- [web] Wiki (https://minecraft.wiki)", answer);
    }

    @Test
    @DisplayName("Leaves the model out when none is given")
    void omitsBlankModel() {
        status = 200;
        reply = "{\"answer\":\"ok\",\"sources\":[]}";

        assertEquals("ok", client().ask("q", "k", " ", null, false).join());
        assertTrue(!JsonParser.parseString(received.get()).getAsJsonObject().has("model"));
        assertTrue(!JsonParser.parseString(received.get()).getAsJsonObject().has("api_url"));
        assertFalse(JsonParser.parseString(received.get()).getAsJsonObject().get("include_logs").getAsBoolean());
    }

    @Test
    @DisplayName("Sends api_url when openrouter.url points at another service")
    void sendsCustomApiUrl() {
        status = 200;
        reply = "{\"answer\":\"ok\",\"sources\":[]}";

        assertEquals("ok", client().ask("q", "k", null, "https://ai.example.com/v1", false).join());
        assertEquals("https://ai.example.com/v1",
                JsonParser.parseString(received.get()).getAsJsonObject().get("api_url").getAsString());
    }

    @Test
    @DisplayName("Turns the server's error envelope into an Error line")
    void rendersErrorEnvelope() {
        status = 502;
        reply = "{\"error\":{\"code\":\"ai_api_failed\",\"message\":\"The AI API failed.\"}}";

        assertEquals("Error: The central server answered HTTP 502: The AI API failed.", client().ask("q", "k", null, null, false).join());
    }

    @Test
    @DisplayName("Reports an unreachable server instead of throwing")
    void reportsUnreachableServer() {
        int port = server.getAddress().getPort();
        server.stop(0);

        String answer = agent("http://127.0.0.1:" + port, "t", 2).ask("q", "k", null, null, false).join();

        assertTrue(answer.startsWith("Error: Could not reach the central server"), answer);
    }
}
