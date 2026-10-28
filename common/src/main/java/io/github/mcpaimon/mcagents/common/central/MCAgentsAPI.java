package io.github.mcpaimon.mcagents.common.central;

import com.google.gson.JsonObject;
import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIActiveSession;
import io.github.mcpaimon.mcagents.api.model.AILog;
import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.api.model.AIPrompt;

import java.net.http.HttpResponse;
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
 * <p>
 * Each operation here names its route and the row it expects; {@link CentralHttp} sends
 * and checks the request and {@link CentralRows} maps the JSON rows onto the models.
 */
public class MCAgentsAPI implements IAIDatabase {

    /**
     * Sends every request to the central server and checks its answer.
     */
    private final CentralHttp http;

    /**
     * Constructs a new API backed database client.
     *
     * @param baseUrl        The base URL of the remote API server (a trailing slash is stripped automatically).
     * @param apiToken       The Bearer token used to authenticate requests.
     * @param timeoutSeconds How long one request may take; zero or less falls back to 120 seconds.
     */
    public MCAgentsAPI(String baseUrl, String apiToken, int timeoutSeconds) {
        this.http = new CentralHttp(baseUrl, apiToken, timeoutSeconds);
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
            return CentralRows.toPlatform(http.expectObject(http.send("POST", http.endpoint("/platforms"), body)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPlatform>> getPlatform(int id) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = http.send("GET", http.endpoint("/platforms/" + id), null);
            return http.expectOptional(response, CentralRows::toPlatform);
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIPlatform>> getAllPlatforms() {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = http.send("GET", http.endpoint("/platforms"), null);
            return http.expectList(response, CentralRows::toPlatform);
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIModel> createModel(int platformId, String modelId) {
        return CompletableFuture.supplyAsync(() -> {
            JsonObject body = new JsonObject();
            body.addProperty("platform_id", platformId);
            body.addProperty("model_id", modelId);
            return CentralRows.toModel(http.expectObject(http.send("POST", http.endpoint("/models"), body)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIModel>> getModelsByPlatform(int platformId) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = http.send("GET", http.endpoint("/models?platform_id=" + platformId), null);
            return http.expectList(response, CentralRows::toModel);
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIModel>> getModel(int platformId, String modelId) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = http.send("GET", http.endpoint("/models/find?platform_id=" + platformId + "&model_id=" + http.enc(modelId)), null);
            return http.expectOptional(response, CentralRows::toModel);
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
            return CentralRows.toAccount(http.expectObject(http.send("POST", http.endpoint("/accounts"), body)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIAccount>> getAccount(String accountType, String accountUuid, int platformId) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = http.send("GET", http.endpoint("/accounts?account_type=" + http.enc(accountType)
                    + "&account_uuid=" + http.enc(accountUuid) + "&platform_id=" + platformId), null);
            return http.expectOptional(response, CentralRows::toAccount);
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> deleteAccount(String accountType, String accountUuid) {
        return CompletableFuture.runAsync(() -> {
            HttpResponse<String> response = http.send("DELETE", http.endpoint("/accounts?account_type=" + http.enc(accountType)
                    + "&account_uuid=" + http.enc(accountUuid)), null);
            http.expectOk(response);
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
            HttpResponse<String> response = http.send("POST", http.endpoint("/sessions"), body);
            http.expectOk(response);
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIActiveSession>> getActiveSession(String accountType, String accountUuid) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = http.send("GET", http.endpoint("/sessions?account_type=" + http.enc(accountType)
                    + "&account_uuid=" + http.enc(accountUuid)), null);
            return http.expectOptional(response, CentralRows::toSession);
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
            return CentralRows.toLog(http.expectObject(http.send("POST", http.endpoint("/logs"), body)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AILog>> getLogsByAccount(String accountType, String accountUuid, int limit) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = http.send("GET", http.endpoint("/logs?account_type=" + http.enc(accountType)
                    + "&account_uuid=" + http.enc(accountUuid) + "&limit=" + limit), null);
            return http.expectList(response, CentralRows::toLog);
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
            return CentralRows.toPrompt(http.expectObject(http.send("POST", http.endpoint("/prompts"), body)));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPrompt>> getPrompt(String accountType, String accountUuid, String promptId) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = http.send("GET", http.endpoint("/prompts/find?account_type=" + http.enc(accountType)
                    + "&account_uuid=" + http.enc(accountUuid) + "&prompt_id=" + http.enc(promptId)), null);
            return http.expectOptional(response, CentralRows::toPrompt);
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIPrompt>> getPromptsByAccount(String accountType, String accountUuid) {
        return CompletableFuture.supplyAsync(() -> {
            HttpResponse<String> response = http.send("GET", http.endpoint("/prompts?account_type=" + http.enc(accountType)
                    + "&account_uuid=" + http.enc(accountUuid)), null);
            return http.expectList(response, CentralRows::toPrompt);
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
            HttpResponse<String> response = http.send("PUT", http.endpoint("/prompts/tools"), body);
            return http.expectOptional(response, CentralRows::toPrompt);
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> deletePrompt(String accountType, String accountUuid, String promptId) {
        return CompletableFuture.runAsync(() -> {
            HttpResponse<String> response = http.send("DELETE", http.endpoint("/prompts?account_type=" + http.enc(accountType)
                    + "&account_uuid=" + http.enc(accountUuid) + "&prompt_id=" + http.enc(promptId)), null);
            http.expectOk(response);
        });
    }
}
