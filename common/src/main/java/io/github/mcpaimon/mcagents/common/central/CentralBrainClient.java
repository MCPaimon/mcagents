package io.github.mcpaimon.mcagents.common.central;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * Asks the central server's own agent a question: the client behind {@code ask_global}.
 *
 * <p>MCAgents has two brains. Its own manager and workers run here, on the game server; the
 * central server runs a second agent that can search the network-wide knowledge store (MCLog's
 * log and the knowledge pages) and the web. This client hands that second agent one question
 * at {@code POST /api/mcagents/ask_global}, together with the caller's own OpenRouter key, which
 * the central server spends for that one request and never stores, and, when {@code openrouter.url}
 * is set to another service, that service's URL.</p>
 *
 * <p>Every failure — an unreachable server, a non-2xx status, a body that is not the expected
 * shape — becomes an {@code Error: ...} string rather than an exception, because the answer is
 * read by an AI model as a tool result, and a readable error lets it carry on.</p>
 */
public final class CentralBrainClient {

    /**
     * The base URL of the central server, without a trailing slash.
     */
    private final String baseUrl;

    /**
     * The Bearer token matching the central server's {@code SERVER_API_TOKEN}.
     */
    private final String apiToken;

    /**
     * How long one question may take before it fails.
     */
    private final Duration timeout;

    /**
     * The HTTP client used to issue requests.
     */
    private final HttpClient httpClient;

    /**
     * JSON serializer.
     */
    private final Gson gson = new Gson();

    /**
     * Constructs the client.
     *
     * @param baseUrl        The base URL of the central server (a trailing slash is stripped).
     * @param apiToken       The Bearer token matching the server's {@code SERVER_API_TOKEN}.
     * @param timeoutSeconds How long one question may take; zero or less falls back to 120 seconds.
     */
    public CentralBrainClient(String baseUrl, String apiToken, int timeoutSeconds) {
        String url = baseUrl == null ? "" : baseUrl.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        this.baseUrl = url;
        this.apiToken = apiToken == null ? "" : apiToken;
        this.timeout = Duration.ofSeconds(timeoutSeconds > 0 ? timeoutSeconds : 120);
        this.httpClient = HttpClient.newBuilder().connectTimeout(this.timeout).build();
    }

    /**
     * Asks the central agent a question.
     *
     * @param question The question, in plain language.
     * @param token    The caller's own OpenRouter API key, spent by the central agent.
     * @param model    The model the central agent should run on, or {@code null} for its default.
     * @param apiUrl   The OpenRouter-compatible API the key belongs to, or {@code null} for the
     *                 central server's own. The central server refuses a private or local address.
     * @return The answer followed by its sources, or a line starting with {@code Error:}.
     */
    public CompletableFuture<String> ask(String question, String token, String model, String apiUrl) {
        JsonObject body = new JsonObject();
        body.addProperty("question", question);
        body.addProperty("token", token);
        if (model != null && !model.isBlank()) {
            body.addProperty("model", model);
        }
        if (apiUrl != null && !apiUrl.isBlank()) {
            body.addProperty("api_url", apiUrl);
        }

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/mcagents/ask_global"))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiToken)
                    .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body), StandardCharsets.UTF_8))
                    .build();
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture("Error: central_server.url is not a valid URL: " + e.getMessage());
        }

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(CentralBrainClient::render)
                .exceptionally(e -> "Error: Could not reach the central server: " + rootMessage(e));
    }

    /**
     * Turns the central server's response into the text the calling model reads.
     *
     * @param response The HTTP response.
     * @return The answer with its sources, or an error line.
     */
    static String render(HttpResponse<String> response) {
        JsonObject json;
        try {
            JsonElement parsed = JsonParser.parseString(response.body());
            json = parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
        } catch (RuntimeException e) {
            json = new JsonObject();
        }

        if (response.statusCode() >= 400) {
            String message = errorMessage(json);
            return "Error: The central server answered HTTP " + response.statusCode()
                    + (message.isEmpty() ? "." : ": " + message);
        }

        JsonElement answer = json.get("answer");
        if (answer == null || !answer.isJsonPrimitive()) {
            return "Error: The central server sent no answer.";
        }

        StringBuilder text = new StringBuilder(answer.getAsString());
        JsonElement sources = json.get("sources");
        if (sources != null && sources.isJsonArray() && !sources.getAsJsonArray().isEmpty()) {
            text.append("\n\nSources:");
            for (JsonElement source : sources.getAsJsonArray()) {
                if (!source.isJsonObject()) {
                    continue;
                }
                JsonObject entry = source.getAsJsonObject();
                text.append("\n- [").append(string(entry, "type")).append("] ").append(string(entry, "title"));
                String ref = string(entry, "ref");
                if (!ref.isEmpty()) {
                    text.append(" (").append(ref).append(')');
                }
            }
        }
        return text.toString();
    }

    /**
     * Reads the message out of the server's error envelope, {@code {"error":{"message":...}}},
     * or a bare {@code {"error":"..."}}.
     *
     * @param json The parsed body.
     * @return The message, empty when there is none.
     */
    private static String errorMessage(JsonObject json) {
        JsonElement error = json.get("error");
        if (error == null) {
            return "";
        }
        if (error.isJsonPrimitive()) {
            return error.getAsString();
        }
        if (error.isJsonObject()) {
            return string(error.getAsJsonObject(), "message");
        }
        return "";
    }

    /**
     * Reads a string member, empty when it is absent or not a primitive.
     *
     * @param object The object.
     * @param key    The member name.
     * @return The value.
     */
    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    /**
     * Unwraps the completion wrappers around a failure to the message that explains it.
     *
     * @param error The failure.
     * @return Its innermost message, or its type when it has none.
     */
    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
    }
}
