package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.common.OpenRouterPlatform;

import java.util.concurrent.CompletableFuture;

/**
 * What is stored about each account: its API key, always encrypted, the model it
 * chose and its finished conversations.
 */
public final class AccountStore {

    private final AgentDatabase database;
    private final TokenCipher cipher;
    private final OpenRouterPlatform platform;
    private final String defaultModel;

    /**
     * Creates the store.
     *
     * @param database     Where the accounts are kept.
     * @param cipher       Encrypts every key on its way in.
     * @param platform     The platform the rows belong to.
     * @param defaultModel The model of an account that chose none.
     */
    public AccountStore(AgentDatabase database, TokenCipher cipher, OpenRouterPlatform platform, String defaultModel) {
        this.database = database;
        this.cipher = cipher;
        this.platform = platform;
        this.defaultModel = defaultModel;
    }

    /**
     * Saves an account's API key, replacing the earlier one.
     *
     * @param caller The account.
     * @param key    The key; blank removes it.
     * @return A future that completes once it is stored. It fails when the key
     *         holds characters no key has.
     */
    public CompletableFuture<Void> saveKey(ToolCaller caller, String key) {
        if (!key.isBlank() && !ApiKeys.isUsable(key)) {
            return CompletableFuture.failedFuture(new IllegalArgumentException(
                    "The API key holds a space or a character that no key has. Copy it again."));
        }
        return Accounts.with(caller, account -> this.platform.id()
                .thenCompose(id -> this.database.saveKey(account, id, this.cipher.encrypt(key, account, id))));
    }

    /**
     * Reads the API key an account stored.
     *
     * @param caller The account.
     * @return A future holding the key, blank when none is stored.
     */
    public CompletableFuture<String> storedKey(ToolCaller caller) {
        return Accounts.with(caller, account -> this.platform.id()
                .thenCompose(id -> this.database.key(account, id)
                        .thenApply(key -> key.map(stored -> this.cipher.decrypt(stored, account, id)).orElse(""))));
    }

    /**
     * Chooses the model that answers an account.
     *
     * @param caller The account.
     * @param model  A registered model.
     * @return A future that completes once it is stored.
     */
    public CompletableFuture<Void> selectModel(ToolCaller caller, String model) {
        return Accounts.with(caller, account -> this.platform.id()
                .thenCompose(id -> this.database.selectModel(account, id, model)));
    }

    /**
     * Gets the model that answers an account.
     *
     * @param caller The account.
     * @return A future holding the model it chose, or the server default.
     */
    public CompletableFuture<String> model(ToolCaller caller) {
        return Accounts.with(caller, this.database::selectedModel).thenApply(model -> model.orElse(this.defaultModel));
    }

    /**
     * Saves a finished conversation, without the API keys written in it.
     *
     * @param caller      The account it was held for.
     * @param model       The model that answered.
     * @param transcript  The conversation as text.
     * @param totalTokens The tokens it used.
     * @return A future that completes once it is stored.
     */
    public CompletableFuture<Void> log(ToolCaller caller, String model, String transcript, int totalTokens) {
        return Accounts.with(caller, account -> this.platform.id()
                .thenCompose(id -> this.database.addLog(account, id, model, ApiKeys.mask(transcript), totalTokens)));
    }
}
