package io.github.mcpaimon.mcagents.api.database;

import io.github.mcpaimon.mcagents.api.model.*;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The persistence contract every MCAgents storage backend implements.
 *
 * <p>Covers the six stored entities — platforms, models, accounts, active
 * sessions, prompts, and logs — and nothing else: no encryption, no workflow,
 * no caching. Those belong to the provider that sits in front of this
 * interface.</p>
 *
 * <p>Every method is asynchronous and returns a {@link CompletableFuture}, so
 * an implementation may do blocking I/O on its own threads and no caller ever
 * blocks the server thread. A lookup that finds nothing completes with an empty
 * {@link Optional} rather than {@code null}; a failure completes the future
 * exceptionally.</p>
 *
 * <p>Tokens reach a backend already encrypted and are stored verbatim: an
 * implementation never inspects or transforms them.</p>
 */
public interface IAIDatabase {

    /**
     * Opens the connection and creates the schema when it does not exist yet.
     *
     * @return A future completing once the backend is ready for queries.
     */
    CompletableFuture<Void> initialize();

    /**
     * Closes the connection and releases every pooled resource.
     *
     * @return A future completing once the backend has shut down.
     */
    CompletableFuture<Void> close();

    /**
     * Stores a new AI platform.
     *
     * @param displayName The human readable platform name, for example {@code openrouter}.
     * @param url         The base URL of the platform's API.
     * @return A future completing with the stored platform, including its generated id.
     */
    CompletableFuture<AIPlatform> createPlatform(String displayName, String url);

    /**
     * Looks a platform up by its generated id.
     *
     * @param id The platform id.
     * @return A future completing with the platform, or empty when no platform carries that id.
     */
    CompletableFuture<Optional<AIPlatform>> getPlatform(int id);

    /**
     * Reads every stored platform.
     *
     * @return A future completing with all platforms, empty when none are registered.
     */
    CompletableFuture<List<AIPlatform>> getAllPlatforms();

    /**
     * Stores a new model under a platform.
     *
     * @param platformId The id of the owning platform.
     * @param modelId    The model identifier as the platform's API names it.
     * @return A future completing with the stored model.
     */
    CompletableFuture<AIModel> createModel(int platformId, String modelId);

    /**
     * Reads every model registered under a platform.
     *
     * @param platformId The id of the owning platform.
     * @return A future completing with that platform's models, empty when it has none.
     */
    CompletableFuture<List<AIModel>> getModelsByPlatform(int platformId);

    /**
     * Looks a single model up under a platform.
     *
     * @param platformId The id of the owning platform.
     * @param modelId    The model identifier.
     * @return A future completing with the model, or empty when the platform does not carry it.
     */
    CompletableFuture<Optional<AIModel>> getModel(int platformId, String modelId);

    /**
     * Stores an account's token for a platform, replacing the token when the
     * account already holds one for it.
     *
     * @param accountType The account type, for example {@code player} or {@code console}.
     * @param accountUuid The account's unique identifier within that type.
     * @param platformId  The id of the platform the token authorizes.
     * @param token       The already encrypted token, stored verbatim.
     * @return A future completing with the stored account.
     */
    CompletableFuture<AIAccount> createOrUpdateAccount(String accountType, String accountUuid, int platformId, String token);

    /**
     * Reads an account's entry for one platform.
     *
     * @param accountType The account type.
     * @param accountUuid The account's unique identifier.
     * @param platformId  The id of the platform.
     * @return A future completing with the account, or empty when it holds no token for that platform.
     */
    CompletableFuture<Optional<AIAccount>> getAccount(String accountType, String accountUuid, int platformId);

    /**
     * Removes an account and every token it holds.
     *
     * @param accountType The account type.
     * @param accountUuid The account's unique identifier.
     * @return A future completing once the account is gone.
     */
    CompletableFuture<Void> deleteAccount(String accountType, String accountUuid);

    /**
     * Records which platform and model an account is currently talking to,
     * replacing any previous selection.
     *
     * @param accountType The account type.
     * @param accountUuid The account's unique identifier.
     * @param platformId  The id of the selected platform.
     * @param modelId     The identifier of the selected model.
     * @return A future completing once the selection is stored.
     */
    CompletableFuture<Void> setActiveSession(String accountType, String accountUuid, int platformId, String modelId);

    /**
     * Reads an account's current platform and model selection.
     *
     * @param accountType The account type.
     * @param accountUuid The account's unique identifier.
     * @return A future completing with the active session, or empty when the account has not selected one.
     */
    CompletableFuture<Optional<AIActiveSession>> getActiveSession(String accountType, String accountUuid);

    /**
     * Appends a completed conversation to the log.
     *
     * @param accountType     The account type the conversation belongs to.
     * @param accountUuid     The account's unique identifier.
     * @param platformId      The id of the platform that answered.
     * @param modelId         The identifier of the model that answered.
     * @param chatHistory     The serialized conversation.
     * @param tokenTotalUsage The total tokens the conversation consumed.
     * @return A future completing with the stored log entry, including its generated id.
     */
    CompletableFuture<AILog> insertLog(String accountType, String accountUuid, int platformId, String modelId, String chatHistory, int tokenTotalUsage);

    /**
     * Reads an account's most recent log entries, newest first.
     *
     * @param accountType The account type.
     * @param accountUuid The account's unique identifier.
     * @param limit       The maximum number of entries to return.
     * @return A future completing with the log entries, empty when the account has none.
     */
    CompletableFuture<List<AILog>> getLogsByAccount(String accountType, String accountUuid, int limit);

    /**
     * Stores a reusable prompt owned by an account.
     *
     * @param accountType The owning account's type.
     * @param accountUuid The owning account's unique identifier.
     * @param promptId    The prompt id, unique within the account.
     * @param prompt      The prompt text.
     * @param tools       A comma separated list of tool names the prompt is limited to,
     *                    or an empty value to run the full workflow.
     * @return A future completing with the stored prompt.
     */
    CompletableFuture<AIPrompt> createPrompt(String accountType, String accountUuid, String promptId, String prompt, String tools);

    /**
     * Reads one of an account's prompts.
     *
     * @param accountType The owning account's type.
     * @param accountUuid The owning account's unique identifier.
     * @param promptId    The prompt id.
     * @return A future completing with the prompt, or empty when the account has no prompt under that id.
     */
    CompletableFuture<Optional<AIPrompt>> getPrompt(String accountType, String accountUuid, String promptId);

    /**
     * Reads every prompt an account owns.
     *
     * @param accountType The owning account's type.
     * @param accountUuid The owning account's unique identifier.
     * @return A future completing with the account's prompts, empty when it owns none.
     */
    CompletableFuture<List<AIPrompt>> getPromptsByAccount(String accountType, String accountUuid);

    /**
     * Replaces the tool list of one of an account's prompts.
     *
     * @param accountType The owning account's type.
     * @param accountUuid The owning account's unique identifier.
     * @param promptId    The prompt id.
     * @param tools       The new comma separated list of tool names.
     * @return A future completing with the updated prompt, or empty when the prompt does not exist.
     */
    CompletableFuture<Optional<AIPrompt>> updatePromptTools(String accountType, String accountUuid, String promptId, String tools);

    /**
     * Removes one of an account's prompts.
     *
     * @param accountType The owning account's type.
     * @param accountUuid The owning account's unique identifier.
     * @param promptId    The prompt id.
     * @return A future completing once the prompt is gone.
     */
    CompletableFuture<Void> deletePrompt(String accountType, String accountUuid, String promptId);
}
