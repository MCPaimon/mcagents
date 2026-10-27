package io.github.mcpaimon.mcagents.common.central;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIActiveSession;
import io.github.mcpaimon.mcagents.api.model.AILog;
import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.api.model.AIPrompt;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * REST API backed {@link IAIDatabase} implementation.
 * <p>
 * Instead of talking to a JDBC datasource directly, this implementation delegates all
 * persistence operations to a remote central API server (the {@code server-expressjs}
 * project) over HTTP. This allows multiple Minecraft servers to share a single AI
 * platform/account/log store without each one needing direct database credentials.
 */
public class MCAgentsAPI implements IAIDatabase {

    /**
     * The base URL of the remote API server, without a trailing slash (e.g. {@code http://localhost:3000}).
     */
    private final String baseUrl;

    /**
     * The Bearer token used to authenticate against the remote API server.
     */
    private final String apiToken;

    /**
     * How long one request may take before it fails.
     */
    private final Duration timeout;

    /**
     * The HTTP client used to issue requests.
     */
    private final HttpClient httpClient;

    /**
     * JSON serializer/deserializer.
     */
    private final Gson gson;

    /**
     * Constructs a new API backed database client.
     *
     * @param baseUrl        The base URL of the remote API server (a trailing slash is stripped automatically).
     * @param apiToken       The Bearer token used to authenticate requests.
     * @param timeoutSeconds How long one request may take; zero or less falls back to 120 seconds.
     */
    public MCAgentsAPI(String baseUrl, String apiToken, int timeoutSeconds) {
        if (baseUrl != null && baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        this.baseUrl = baseUrl;
        this.apiToken = apiToken == null ? "" : apiToken;
        this.timeout = Duration.ofSeconds(timeoutSeconds > 0 ? timeoutSeconds : 120);
        this.httpClient = HttpClient.newBuilder().connectTimeout(this.timeout).build();
        this.gson = new Gson();
    }

    /**
     * Builds the absolute endpoint URL for an agents resource path.
     *
     * @param path The path relative to {@code /api/mcagents}, starting with a slash.
     * @return The fully qualified URL.
     */
    private String endpoint(String path) {
        return baseUrl + "/api/mcagents" + path;
    }

    /**
     * URL-encodes a query parameter value.
     *
     * @param value The raw value.
     * @return The encoded value.
     */
    private String enc(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    /**
     * Issues an HTTP request and returns the parsed JSON response body.
     *
     * @param method The HTTP method.
     * @param url    The absolute URL.
     * @param body   The JSON request body, or {@code null} for methods without a body.
     * @return The HTTP response with its raw string body.
     */
    private HttpResponse<String> send(String method, String url, JsonObject body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiToken);

            if (body == null) {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                builder.method(method, HttpRequest.BodyPublishers.ofString(gson.toJson(body), StandardCharsets.UTF_8));
            }

            return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new RuntimeException("Failed to reach AI API server: " + e.getMessage(), e);
        }
    }

    /**
     * Parses a response body into a JSON object, throwing if the status code indicates an error.
     *
     * @param response The HTTP response.
     * @return The parsed JSON object.
     */
    private JsonObject expectObject(HttpResponse<String> response) {
        if (response.statusCode() >= 400) {
            throw new RuntimeException("AI API server returned HTTP " + response.statusCode() + " | Body: " + response.body());
        }
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    /**
     * Safely parses an ISO-8601 timestamp string, falling back to the current instant.
     *
     * @param value The timestamp string, possibly {@code null}.
     * @return The parsed instant.
     */
    private Instant parseInstant(String value) {
        if (value == null || value.isBlank()) return Instant.now();
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            return Instant.now();
        }
    }

    /**
     * Reads a string property from a JSON object, returning {@code null} if absent or JSON null.
     */
    private String str(JsonObject obj, String key) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : null;
    }

    /**
     * Maps a platform object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AIPlatform}.
     */
    private AIPlatform toPlatform(JsonObject o) {
        return new AIPlatform(o.get("id").getAsInt(), str(o, "display_name"), str(o, "url"),
                parseInstant(str(o, "created_at")), parseInstant(str(o, "updated_at")));
    }

    /**
     * Maps a model object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AIModel}.
     */
    private AIModel toModel(JsonObject o) {
        return new AIModel(o.get("platform_id").getAsInt(), str(o, "model_id"),
                parseInstant(str(o, "created_at")), parseInstant(str(o, "updated_at")));
    }

    /**
     * Maps a account object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AIAccount}.
     */
    private AIAccount toAccount(JsonObject o) {
        return new AIAccount(str(o, "account_type"), str(o, "account_uuid"), o.get("platform_id").getAsInt(),
                str(o, "token"), parseInstant(str(o, "created_at")), parseInstant(str(o, "updated_at")));
    }

    /**
     * Maps a active session object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AIActiveSession}.
     */
    private AIActiveSession toSession(JsonObject o) {
        return new AIActiveSession(str(o, "account_type"), str(o, "account_uuid"), o.get("platform_id").getAsInt(),
                str(o, "model_id"), parseInstant(str(o, "created_at")), parseInstant(str(o, "updated_at")));
    }

    /**
     * Maps a log entry object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AILog}.
     */
    private AILog toLog(JsonObject o) {
        return new AILog(o.get("id").getAsLong(), str(o, "account_type"), str(o, "account_uuid"),
                o.get("platform_id").getAsInt(), str(o, "model_id"), str(o, "chat_history"),
                o.get("token_total_usage").getAsInt(), parseInstant(str(o, "created_at")));
    }

    /**
     * Maps a prompt object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AIPrompt}.
     */
    private AIPrompt toPrompt(JsonObject o) {
        String tools = str(o, "tools");
        return new AIPrompt(str(o, "account_type"), str(o, "account_uuid"), str(o, "prompt_id"),
                str(o, "prompt"), tools == null ? "" : tools,
                parseInstant(str(o, "created_at")), parseInstant(str(o, "updated_at")));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> initialize() {
        // The remote server owns its own schema lifecycle; nothing to do here.
        return CompletableFuture.completedFuture(null);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> close() {
        // The shared HTTP client requires no explicit teardown.
        return CompletableFuture.completedFuture(null);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIPlatform> createPlatform(String displayName, String url) {
        return CompletableFuture.supplyAsync(() -> {
            JsonObject body = new JsonObject();
            body.addProperty("display_name", displayName);
            body.addProperty("url", url);
            return toPlatform(expectObject(send("POST", endpoint("/platforms"), body)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPlatform>> getPlatform(int id) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = send("GET", endpoint("/platforms/" + id), null);
            if (response.statusCode() == 404) return Optional.empty();
            return Optional.of(toPlatform(expectObject(response)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIPlatform>> getAllPlatforms() {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = send("GET", endpoint("/platforms"), null);
            if (response.statusCode() >= 400) {
                throw new RuntimeException("AI API server returned HTTP " + response.statusCode() + " | Body: " + response.body());
            }
            List<AIPlatform> platforms = new ArrayList<>();
            JsonArray array = JsonParser.parseString(response.body()).getAsJsonArray();
            for (JsonElement e : array) platforms.add(toPlatform(e.getAsJsonObject()));
            return platforms;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIModel> createModel(int platformId, String modelId) {
        return CompletableFuture.supplyAsync(() -> {
            JsonObject body = new JsonObject();
            body.addProperty("platform_id", platformId);
            body.addProperty("model_id", modelId);
            return toModel(expectObject(send("POST", endpoint("/models"), body)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIModel>> getModelsByPlatform(int platformId) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = send("GET", endpoint("/models?platform_id=" + platformId), null);
            if (response.statusCode() >= 400) {
                throw new RuntimeException("AI API server returned HTTP " + response.statusCode() + " | Body: " + response.body());
            }
            List<AIModel> models = new ArrayList<>();
            JsonArray array = JsonParser.parseString(response.body()).getAsJsonArray();
            for (JsonElement e : array) models.add(toModel(e.getAsJsonObject()));
            return models;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIModel>> getModel(int platformId, String modelId) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = send("GET", endpoint("/models/find?platform_id=" + platformId + "&model_id=" + enc(modelId)), null);
            if (response.statusCode() == 404) return Optional.empty();
            return Optional.of(toModel(expectObject(response)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIAccount> createOrUpdateAccount(String accountType, String accountUuid, int platformId, String token) {
        return CompletableFuture.supplyAsync(() -> {
            JsonObject body = new JsonObject();
            body.addProperty("account_type", accountType);
            body.addProperty("account_uuid", accountUuid);
            body.addProperty("platform_id", platformId);
            body.addProperty("token", token);
            return toAccount(expectObject(send("POST", endpoint("/accounts"), body)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIAccount>> getAccount(String accountType, String accountUuid, int platformId) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = send("GET", endpoint("/accounts?account_type=" + enc(accountType)
                    + "&account_uuid=" + enc(accountUuid) + "&platform_id=" + platformId), null);
            if (response.statusCode() == 404) return Optional.empty();
            return Optional.of(toAccount(expectObject(response)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> deleteAccount(String accountType, String accountUuid) {
        return CompletableFuture.runAsync(() -> {
            HttpResponse<String> response = send("DELETE", endpoint("/accounts?account_type=" + enc(accountType)
                    + "&account_uuid=" + enc(accountUuid)), null);
            if (response.statusCode() >= 400) {
                throw new RuntimeException("AI API server returned HTTP " + response.statusCode() + " | Body: " + response.body());
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setActiveSession(String accountType, String accountUuid, int platformId, String modelId) {
        return CompletableFuture.runAsync(() -> {
            JsonObject body = new JsonObject();
            body.addProperty("account_type", accountType);
            body.addProperty("account_uuid", accountUuid);
            body.addProperty("platform_id", platformId);
            body.addProperty("model_id", modelId);
            HttpResponse<String> response = send("POST", endpoint("/sessions"), body);
            if (response.statusCode() >= 400) {
                throw new RuntimeException("AI API server returned HTTP " + response.statusCode() + " | Body: " + response.body());
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIActiveSession>> getActiveSession(String accountType, String accountUuid) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = send("GET", endpoint("/sessions?account_type=" + enc(accountType)
                    + "&account_uuid=" + enc(accountUuid)), null);
            if (response.statusCode() == 404) return Optional.empty();
            return Optional.of(toSession(expectObject(response)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AILog> insertLog(String accountType, String accountUuid, int platformId, String modelId, String chatHistory, int tokenTotalUsage) {
        return CompletableFuture.supplyAsync(() -> {
            JsonObject body = new JsonObject();
            body.addProperty("account_type", accountType);
            body.addProperty("account_uuid", accountUuid);
            body.addProperty("platform_id", platformId);
            body.addProperty("model_id", modelId);
            body.addProperty("chat_history", chatHistory);
            body.addProperty("token_total_usage", tokenTotalUsage);
            return toLog(expectObject(send("POST", endpoint("/logs"), body)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AILog>> getLogsByAccount(String accountType, String accountUuid, int limit) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = send("GET", endpoint("/logs?account_type=" + enc(accountType)
                    + "&account_uuid=" + enc(accountUuid) + "&limit=" + limit), null);
            if (response.statusCode() >= 400) {
                throw new RuntimeException("AI API server returned HTTP " + response.statusCode() + " | Body: " + response.body());
            }
            List<AILog> logs = new ArrayList<>();
            JsonArray array = JsonParser.parseString(response.body()).getAsJsonArray();
            for (JsonElement e : array) logs.add(toLog(e.getAsJsonObject()));
            return logs;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIPrompt> createPrompt(String accountType, String accountUuid, String promptId, String prompt, String tools) {
        return CompletableFuture.supplyAsync(() -> {
            JsonObject body = new JsonObject();
            body.addProperty("account_type", accountType);
            body.addProperty("account_uuid", accountUuid);
            body.addProperty("prompt_id", promptId);
            body.addProperty("prompt", prompt);
            body.addProperty("tools", tools == null ? "" : tools);
            return toPrompt(expectObject(send("POST", endpoint("/prompts"), body)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPrompt>> getPrompt(String accountType, String accountUuid, String promptId) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = send("GET", endpoint("/prompts/find?account_type=" + enc(accountType)
                    + "&account_uuid=" + enc(accountUuid) + "&prompt_id=" + enc(promptId)), null);
            if (response.statusCode() == 404) return Optional.empty();
            return Optional.of(toPrompt(expectObject(response)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIPrompt>> getPromptsByAccount(String accountType, String accountUuid) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = send("GET", endpoint("/prompts?account_type=" + enc(accountType)
                    + "&account_uuid=" + enc(accountUuid)), null);
            if (response.statusCode() >= 400) {
                throw new RuntimeException("AI API server returned HTTP " + response.statusCode() + " | Body: " + response.body());
            }
            List<AIPrompt> prompts = new ArrayList<>();
            JsonArray array = JsonParser.parseString(response.body()).getAsJsonArray();
            for (JsonElement e : array) prompts.add(toPrompt(e.getAsJsonObject()));
            return prompts;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPrompt>> updatePromptTools(String accountType, String accountUuid, String promptId, String tools) {
        return CompletableFuture.supplyAsync(() -> {
            JsonObject body = new JsonObject();
            body.addProperty("account_type", accountType);
            body.addProperty("account_uuid", accountUuid);
            body.addProperty("prompt_id", promptId);
            body.addProperty("tools", tools == null ? "" : tools);
            HttpResponse<String> response = send("PUT", endpoint("/prompts/tools"), body);
            if (response.statusCode() == 404) return Optional.empty();
            return Optional.of(toPrompt(expectObject(response)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> deletePrompt(String accountType, String accountUuid, String promptId) {
        return CompletableFuture.runAsync(() -> {
            HttpResponse<String> response = send("DELETE", endpoint("/prompts?account_type=" + enc(accountType)
                    + "&account_uuid=" + enc(accountUuid) + "&prompt_id=" + enc(promptId)), null);
            if (response.statusCode() >= 400) {
                throw new RuntimeException("AI API server returned HTTP " + response.statusCode() + " | Body: " + response.body());
            }
        });
    }
}
