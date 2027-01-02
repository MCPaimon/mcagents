package io.github.mcpaimon.mcagents.common.central;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.common.central.CentralHttpClient;
import io.github.mcengine.mclibs.common.central.CentralServerException;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.api.database.SelectedModel;
import io.github.mcpaimon.mcagents.common.Workers;
import io.github.mcpaimon.mcagents.common.prompt.ToolNames;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Function;

/** Stores everything on the central server, which owns the tables. */
public final class CentralAgentDatabase implements AgentDatabase {

    private static final String ROOT = "/api/mcagents";
    private static final int NOT_FOUND = 404;
    private static final int CONFLICT = 409;

    private final CentralHttpClient http;

    /**
     * Creates the database.
     *
     * @param http The client of the central server, closed with this database.
     */
    public CentralAgentDatabase(CentralHttpClient http) {
        this.http = http;
    }

    @Override
    public CompletableFuture<Void> close() {
        return CompletableFuture.runAsync(this.http::close, Workers.POOL);
    }

    @Override
    public CompletableFuture<Integer> platformId(String name, String url) {
        return findPlatform(name).thenCompose(known -> {
            if (known.isPresent()) {
                return CompletableFuture.completedFuture(known.get());
            }
            JsonObject body = new JsonObject();
            body.addProperty("display_name", name);
            body.addProperty("url", url);
            return this.http.write("POST", ROOT + "/platforms", body)
                    .thenCompose(added -> findPlatform(name))
                    .thenApply(Optional::orElseThrow);
        });
    }

    @Override
    public CompletableFuture<List<AiPlatform>> platforms() {
        return list("/platforms", row -> new AiPlatform(row.get("id").getAsInt(), row.get("display_name").getAsString(),
                row.get("url").getAsString()));
    }

    private CompletableFuture<Optional<Integer>> findPlatform(String name) {
        return platforms().thenApply(platforms -> platforms.stream()
                .filter(platform -> name.equalsIgnoreCase(platform.name())).map(AiPlatform::id).findFirst());
    }

    @Override
    public CompletableFuture<Void> addModel(int platformId, String model) {
        JsonObject body = new JsonObject();
        body.addProperty("platform_id", platformId);
        body.addProperty("model_id", model);
        return this.http.write("POST", ROOT + "/models", body);
    }

    @Override
    public CompletableFuture<List<String>> models(int platformId) {
        return list("/models?platform_id=" + platformId, row -> row.get("model_id").getAsString());
    }

    @Override
    public CompletableFuture<Void> saveKey(Account account, int platformId, String key) {
        if (key.isBlank()) {
            // The server refuses a blank key, so removing one is a call of its own.
            return this.http.write("DELETE", ROOT + "/accounts" + query(account) + "&platform_id=" + platformId, null);
        }
        JsonObject body = body(account);
        body.addProperty("platform_id", platformId);
        body.addProperty("token", key);
        return this.http.write("POST", ROOT + "/accounts", body);
    }

    @Override
    public CompletableFuture<Optional<String>> key(Account account, int platformId) {
        return find("/accounts" + query(account) + "&platform_id=" + platformId, row -> row.get("token").getAsString());
    }

    @Override
    public CompletableFuture<Void> selectModel(Account account, int platformId, String model) {
        JsonObject body = body(account);
        body.addProperty("platform_id", platformId);
        body.addProperty("model_id", model);
        return this.http.write("POST", ROOT + "/sessions", body);
    }

    @Override
    public CompletableFuture<Optional<SelectedModel>> selectedModel(Account account) {
        return find("/sessions" + query(account),
                row -> new SelectedModel(row.get("platform_id").getAsInt(), row.get("model_id").getAsString()));
    }

    @Override
    public CompletableFuture<Void> saveMode(Account account, AgentMode mode) {
        JsonObject body = body(account);
        body.addProperty("agent_mode", mode.key());
        return this.http.write("POST", ROOT + "/modes", body);
    }

    @Override
    public CompletableFuture<Optional<AgentMode>> mode(Account account) {
        return find("/modes" + query(account), row -> row.get("agent_mode").getAsString())
                .thenApply(stored -> stored.flatMap(AgentMode::of));
    }

    @Override
    public CompletableFuture<Void> saveLimit(Account account, AgentLimit limit, int amount) {
        JsonObject body = body(account);
        body.addProperty("limit_name", limit.key());
        body.addProperty("amount", amount);
        return this.http.write("POST", ROOT + "/limits", body);
    }

    @Override
    public CompletableFuture<Map<AgentLimit, Integer>> limits(Account account) {
        return list("/limits" + query(account), Function.identity()).thenApply(rows -> {
            Map<AgentLimit, Integer> limits = new EnumMap<>(AgentLimit.class);
            rows.forEach(row -> AgentLimit.of(row.get("limit_name").getAsString())
                    .ifPresent(limit -> limits.put(limit, row.get("amount").getAsInt())));
            return limits;
        });
    }

    @Override
    public CompletableFuture<Void> addLog(Account account, int platformId, String model, String transcript, int totalTokens) {
        JsonObject body = body(account);
        body.addProperty("platform_id", platformId);
        body.addProperty("model_id", model);
        body.addProperty("chat_history", transcript);
        body.addProperty("token_total_usage", totalTokens);
        return this.http.write("POST", ROOT + "/logs", body);
    }

    @Override
    public CompletableFuture<Void> addPrompt(Account account, SavedPrompt prompt) {
        JsonObject body = body(account);
        body.addProperty("prompt_id", prompt.id());
        body.addProperty("prompt", prompt.prompt());
        body.addProperty("tools", ToolNames.join(prompt.tools()));
        return this.http.write("POST", ROOT + "/prompts", body);
    }

    @Override
    public CompletableFuture<Optional<SavedPrompt>> prompt(Account account, String id) {
        return find("/prompts/find" + query(account) + "&prompt_id=" + URLEncoder.encode(id, StandardCharsets.UTF_8),
                CentralAgentDatabase::prompt);
    }

    @Override
    public CompletableFuture<List<SavedPrompt>> prompts(Account account) {
        return list("/prompts" + query(account), CentralAgentDatabase::prompt);
    }

    @Override
    public CompletableFuture<Boolean> updatePromptTools(Account account, String id, List<String> tools) {
        JsonObject body = body(account);
        body.addProperty("prompt_id", id);
        body.addProperty("tools", ToolNames.join(tools));
        return changed(this.http.write("PUT", ROOT + "/prompts/tools", body));
    }

    @Override
    public CompletableFuture<Boolean> updatePrompt(Account account, SavedPrompt prompt) {
        JsonObject body = body(account);
        body.addProperty("prompt_id", prompt.id());
        body.addProperty("prompt", prompt.prompt());
        body.addProperty("tools", ToolNames.join(prompt.tools()));
        return changed(this.http.write("PUT", ROOT + "/prompts", body));
    }

    @Override
    public CompletableFuture<Boolean> deletePrompt(Account account, String id) {
        return prompt(account, id).thenCompose(found -> found.isEmpty() ? CompletableFuture.completedFuture(false)
                : this.http.write("DELETE", ROOT + "/prompts" + query(account) + "&prompt_id=" + encoded(id), null)
                        .thenApply(deleted -> true));
    }

    @Override
    public CompletableFuture<Boolean> removeModel(int platformId, String model) {
        return changed(this.http.write("DELETE", ROOT + "/models?platform_id=" + platformId + "&model_id=" + encoded(model), null));
    }

    private static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    /** Whether a change found what it was for, and the server allowed it. */
    private static CompletableFuture<Boolean> changed(CompletableFuture<Void> write) {
        return write.handle((done, error) -> {
            if (error == null) {
                return true;
            }
            Throwable cause = error instanceof CompletionException ? error.getCause() : error;
            if (cause instanceof CentralServerException refused && (refused.status() == NOT_FOUND || refused.status() == CONFLICT)) {
                return false;
            }
            throw new CompletionException(cause);
        });
    }
    private <T> CompletableFuture<Optional<T>> find(String path, Function<JsonObject, T> row) {
        return this.http.read(ROOT + path, Optional.empty(), json -> Optional.of(row.apply(json.getAsJsonObject())));
    }

    private <T> CompletableFuture<List<T>> list(String path, Function<JsonObject, T> row) {
        return this.http.read(ROOT + path, List.of(), json -> {
            List<T> rows = new ArrayList<>();
            for (JsonElement element : json.getAsJsonArray()) {
                rows.add(row.apply(element.getAsJsonObject()));
            }
            return rows;
        });
    }

    private static JsonObject body(Account account) {
        JsonObject body = new JsonObject();
        body.addProperty("account_type", account.type());
        body.addProperty("account_uuid", account.uuid().toString());
        return body;
    }

    private static String query(Account account) {
        return "?account_type=" + account.type() + "&account_uuid=" + account.uuid();
    }

    private static SavedPrompt prompt(JsonObject row) {
        JsonElement tools = row.get("tools");
        return new SavedPrompt(row.get("prompt_id").getAsString(), row.get("prompt").getAsString(),
                ToolNames.parse(tools == null || tools.isJsonNull() ? null : tools.getAsString()));
    }
}
