package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.common.AiPlatforms;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * What is stored about each account: its API keys, always encrypted, the model, the
 * mode and the limits it chose and its finished conversations.
 */
public final class AccountStore {

    private final AgentDatabase database;
    private final TokenCipher cipher;
    private final AiPlatforms platforms;
    private final String defaultModel;
    private final int defaultIterations;
    private volatile Supplier<CompletableFuture<Void>> serverChange = () -> CompletableFuture.completedFuture(null);

    /**
     * Creates the store.
     *
     * @param database     Where the accounts are kept.
     * @param cipher       Encrypts every key on its way in.
     * @param platforms    The AI providers.
     * @param defaultModel The model of an account that chose none.
     * @param defaultIterations The rounds an agent may take for an account that chose no number.
     */
    public AccountStore(AgentDatabase database, TokenCipher cipher, AiPlatforms platforms, String defaultModel,
                        int defaultIterations) {
        this.database = database;
        this.cipher = cipher;
        this.platforms = platforms;
        this.defaultModel = defaultModel;
        this.defaultIterations = defaultIterations;
    }

    /**
     * Has something run after every new key and model of the server.
     *
     * @param action What runs; the change completes after it.
     */
    void onServerChange(Supplier<CompletableFuture<Void>> action) {
        this.serverChange = action;
    }

    private CompletableFuture<Void> changed(ToolCaller caller) {
        return caller.isServer() ? this.serverChange.get() : CompletableFuture.completedFuture(null);
    }

    /**
     * Saves an account's API key for a provider, replacing the earlier one.
     *
     * @param caller The account.
     * @param provider The name of the provider.
     * @param key    The key; blank removes it.
     * @return A future that completes once it is stored. It fails when the key
     *         holds characters no key has.
     */
    public CompletableFuture<Void> saveKey(ToolCaller caller, String provider, String key) {
        if (!key.isBlank() && !ApiKeys.isUsable(key)) {
            return CompletableFuture.failedFuture(new IllegalArgumentException(
                    "The API key holds a space or a character that no key has. Copy it again."));
        }
        return Accounts.with(caller, account -> this.platforms.named(provider).thenCompose(platform ->
                this.database.saveKey(account, platform.id(), this.cipher.encrypt(key, account, platform.id())))).thenCompose(saved -> changed(caller));
    }

    /**
     * Reads the API key an account stored for a provider.
     *
     * @param caller The account.
     * @param platform The provider.
     * @return A future holding the key, blank when none is stored.
     */
    public CompletableFuture<String> storedKey(ToolCaller caller, AiPlatform platform) {
        return Accounts.with(caller, account -> this.database.key(account, platform.id())
                .thenApply(key -> key.map(stored -> this.cipher.decrypt(stored, account, platform.id())).orElse("")));
    }

    /**
     * Chooses the model that answers an account.
     *
     * @param caller The account.
     * @param model  A registered model.
     * @return A future that completes once it is stored.
     */
    public CompletableFuture<Void> selectModel(ToolCaller caller, String model) {
        return Accounts.with(caller, account -> this.platforms.resolve(model).thenCompose(target ->
                this.database.selectModel(account, target.platform().id(), target.model()))).thenCompose(saved -> changed(caller));
    }

    /**
     * Gets the model that answers an account.
     *
     * @param caller The account.
     * @return A future holding the model it chose, or the server default.
     */
    public CompletableFuture<String> model(ToolCaller caller) {
        return Accounts.with(caller, this.database::selectedModel).thenCompose(selected -> selected.isPresent()
                ? this.platforms.name(selected.get()) : CompletableFuture.completedFuture(this.defaultModel));
    }

    /**
     * Chooses how often a person is asked before the AI uses a tool.
     *
     * @param caller The player, or the server for its console.
     * @param mode   The mode.
     * @return A future that completes once it is stored. It fails for any other caller.
     */
    public CompletableFuture<Void> saveMode(ToolCaller caller, AgentMode mode) {
        if (!hasMode(caller)) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Only a player and the console have an agent mode."));
        }
        return Accounts.with(caller, account -> this.database.saveMode(account, mode));
    }

    /**
     * Gets how often a caller is asked before the AI uses a tool.
     *
     * @param caller The caller.
     * @return A future holding the mode a player or the console chose, and the default for anyone else.
     */
    public CompletableFuture<AgentMode> mode(ToolCaller caller) {
        if (!hasMode(caller)) {
            return CompletableFuture.completedFuture(AgentMode.DEFAULT);
        }
        return Accounts.with(caller, this.database::mode).thenApply(mode -> mode.orElse(AgentMode.DEFAULT));
    }

    /** A person has to be there to choose a mode and to answer what it asks. */
    private static boolean hasMode(ToolCaller caller) {
        return caller.isServer() || caller.playerUuid().isPresent();
    }

    /**
     * Chooses a limit of the agents that work for a player.
     *
     * @param caller The player.
     * @param limit  Which limit.
     * @param amount The amount, or {@link AgentLimit#UNLIMITED}.
     * @return A future that completes once it is stored. It fails for a caller that is no player and for an
     *         amount out of range.
     */
    public CompletableFuture<Void> saveLimit(ToolCaller caller, AgentLimit limit, int amount) {
        if (caller.playerUuid().isEmpty()) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Only a player has agent limits."));
        }
        if (!limit.allows(amount)) {
            return CompletableFuture.failedFuture(new IllegalArgumentException(
                    "The number has to be from " + limit.least() + " to " + limit.most() + ", or unlimited."));
        }
        return Accounts.with(caller, account -> this.database.saveLimit(account, limit, amount));
    }

    /**
     * Gets the limits of the agents that work for a caller.
     *
     * @param caller The caller.
     * @return A future holding every limit: what a player chose, else no slaves and the iterations of the settings.
     */
    public CompletableFuture<Map<AgentLimit, Integer>> limits(ToolCaller caller) {
        Map<AgentLimit, Integer> limits = new EnumMap<>(Map.of(AgentLimit.SLAVES, 0, AgentLimit.ITERATIONS, this.defaultIterations));
        if (caller.playerUuid().isEmpty()) {
            return CompletableFuture.completedFuture(limits);
        }
        return Accounts.with(caller, this.database::limits).thenApply(chosen -> {
            limits.putAll(chosen);
            return limits;
        });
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
        return Accounts.with(caller, account -> this.platforms.resolve(model).thenCompose(target ->
                this.database.addLog(account, target.platform().id(), target.model(), ApiKeys.mask(transcript), totalTokens)));
    }
}
