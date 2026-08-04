package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIActiveSession;
import io.github.mcpaimon.mcagents.api.model.AILog;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Accounts, their active session, and the credential a prompt runs with.
 *
 * <p>Three concerns meet here, which is why they live together. A stored token
 * has to pass the cipher on the way in and out, every row hangs off the
 * resolved platform, and answering "who is asking, on which model, with which
 * token" needs both plus the configured default model. Keeping that assembly in
 * one place is what lets the provider's account methods be one line each.</p>
 *
 * <p>The plain text token exists only in the objects returned from here; what
 * reaches the storage backend is always encrypted.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link MCAgentsProvider}: it is public only because the provider lives in the
 * parent package, and no module outside {@code common} may name it. That
 * boundary is enforced by {@code ArchitectureBoundaryTest}, the same way the
 * storage backends and the workflow client are kept out of reach.</p>
 */
public final class AccountManager {

    /**
     * The account type assumed when a caller does not name one.
     */
    private static final String DEFAULT_ACCOUNT_TYPE = "player";

    /**
     * The store accounts, sessions, and logs are persisted in.
     */
    private final IAIDatabase database;

    /**
     * The cipher every stored token passes through.
     */
    private final TokenCipher cipher;

    /**
     * The resolver supplying the platform id every row hangs off.
     */
    private final PlatformResolver platforms;

    /**
     * The model answering for an account that has not selected one of its own;
     * set by the platform layer from the configured OpenRouter models. Blank
     * until then, which simply means no fallback exists.
     */
    private volatile String defaultModelId = "";

    /**
     * Builds the manager.
     *
     * @param database  The store accounts, sessions, and logs live in.
     * @param cipher    The cipher stored tokens pass through.
     * @param platforms The resolver supplying the platform id.
     */
    public AccountManager(IAIDatabase database, TokenCipher cipher, PlatformResolver platforms) {
        this.database = database;
        this.cipher = cipher;
        this.platforms = platforms;
    }

    /**
     * Sets the model used by an account that has not selected one of its own.
     *
     * @param modelId The fallback model identifier; blank disables the fallback.
     */
    public void setDefaultModel(String modelId) {
        this.defaultModelId = (modelId == null) ? "" : modelId;
    }

    /**
     * Gets the model used by an account that has not selected one of its own.
     *
     * @return The fallback model identifier, blank when none is configured.
     */
    public String getDefaultModel() {
        return this.defaultModelId;
    }

    /**
     * Stores an account's token, encrypting it on the way in.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @param token       The plain text API token.
     * @return A future completing with the stored account, carrying the plain text token.
     */
    public CompletableFuture<AIAccount> setup(String accountType, String accountUuid, String token) {
        String encryptedToken = this.cipher.encrypt(token);
        return this.platforms.openRouter().thenCompose(platform ->
            this.database.createOrUpdateAccount(accountType, accountUuid, platform.id(), encryptedToken)
                .thenApply(this::decrypted));
    }

    /**
     * Reads an account back, decrypting its token.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @return A future completing with the account, or empty when it holds no token.
     */
    public CompletableFuture<Optional<AIAccount>> fetch(String accountType, String accountUuid) {
        return this.platforms.openRouter().thenCompose(platform ->
            this.database.getAccount(accountType, accountUuid, platform.id())
                .thenApply(opt -> opt.map(this::decrypted)));
    }

    /**
     * Records the model an account is currently talking to.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @param modelId     The identifier of the model to be used.
     * @return A future completing once the selection is stored.
     */
    public CompletableFuture<Void> setActiveSession(String accountType, String accountUuid, String modelId) {
        return this.platforms.openRouter().thenCompose(platform ->
            this.database.setActiveSession(accountType, accountUuid, platform.id(), modelId));
    }

    /**
     * Reads an account's current model selection.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @return A future completing with the active session, or empty when none was selected.
     */
    public CompletableFuture<Optional<AIActiveSession>> getActiveSession(String accountType, String accountUuid) {
        return this.database.getActiveSession(accountType, accountUuid);
    }

    /**
     * Appends a completed conversation to the log.
     *
     * @param accountType     The type of the account.
     * @param accountUuid     The unique identifier of the account owner.
     * @param modelId         The identifier of the model that answered.
     * @param chatHistory     The serialized conversation.
     * @param tokenTotalUsage The total tokens the conversation consumed.
     * @return A future completing with the stored log entry.
     */
    public CompletableFuture<AILog> insertLog(String accountType, String accountUuid, String modelId, String chatHistory, int tokenTotalUsage) {
        return this.platforms.openRouter().thenCompose(platform ->
            this.database.insertLog(accountType, accountUuid, platform.id(), modelId, chatHistory, tokenTotalUsage));
    }

    /**
     * Resolves the model an account runs on: the one its session selected, or
     * the configured default when it selected none.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @return A future completing with the model id, blank when neither exists.
     */
    public CompletableFuture<String> resolveModel(String accountType, String accountUuid) {
        return getActiveSession(normalize(accountType), accountUuid)
                .thenApply(sessionOpt -> sessionOpt.map(AIActiveSession::modelId).orElse(this.defaultModelId));
    }

    /**
     * Resolves the credential an account's own prompts run with: the token it
     * stored and the model it runs on.
     *
     * <p>Resolves to empty only when there is no model at all — none selected
     * and none configured. A missing token still resolves, carrying a blank
     * token, so the caller can tell "no model" apart from "no token".</p>
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @return A future completing with the credential, or empty when no model can be resolved.
     */
    public CompletableFuture<Optional<MCAgentsProvider.AICredential>> resolveCredential(String accountType, String accountUuid) {
        String type = normalize(accountType);
        return resolveModel(type, accountUuid).thenCompose(modelId -> {
            if (modelId == null || modelId.isBlank()) {
                return CompletableFuture.completedFuture(Optional.<MCAgentsProvider.AICredential>empty());
            }
            return fetch(type, accountUuid).thenApply(accountOpt -> Optional.of(new MCAgentsProvider.AICredential(
                    type,
                    accountUuid,
                    modelId,
                    accountOpt.map(AIAccount::token).orElse(""))));
        });
    }

    /**
     * Builds the account object a workflow hands to its tools from a resolved
     * credential.
     *
     * <p>The token is carried in memory only: a credential the caller resolved
     * itself (the console's, read from the configuration) is never written back
     * to storage by this path.</p>
     *
     * @param credential The identity, model, and token the prompt runs with.
     * @param platformId The platform the prompt runs against.
     * @return The account the tools see.
     */
    public static AIAccount toAccount(MCAgentsProvider.AICredential credential, int platformId) {
        Instant now = Instant.now();
        return new AIAccount(credential.accountType(), credential.accountUuid(), platformId, credential.token(), now, now);
    }

    /**
     * Substitutes the default account type for a missing one.
     *
     * @param accountType The account type a caller supplied; may be null or blank.
     * @return The account type to use.
     */
    public static String normalize(String accountType) {
        return (accountType == null || accountType.isBlank()) ? DEFAULT_ACCOUNT_TYPE : accountType;
    }

    /**
     * Copies a stored account with its token decrypted.
     *
     * @param account The account as the storage backend returned it.
     * @return The same account carrying a plain text token.
     */
    private AIAccount decrypted(AIAccount account) {
        return new AIAccount(
            account.accountType(),
            account.accountUuid(),
            account.platformId(),
            this.cipher.decrypt(account.token()),
            account.createdAt(),
            account.updatedAt()
        );
    }
}
