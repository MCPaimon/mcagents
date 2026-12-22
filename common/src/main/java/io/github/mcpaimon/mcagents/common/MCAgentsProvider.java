package io.github.mcpaimon.mcagents.common;

import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcpaimon.mcagents.common.account.AccountStore;
import io.github.mcpaimon.mcagents.common.account.ApiKeyResolver;
import io.github.mcpaimon.mcagents.common.account.TokenCipher;
import io.github.mcpaimon.mcagents.common.central.GlobalAgent;
import io.github.mcpaimon.mcagents.common.client.OpenRouterClient;
import io.github.mcpaimon.mcagents.common.prompt.AccountPrompts;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import io.github.mcpaimon.mcagents.common.workflow.AgentRunner;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

/**
 * Builds the pure Java parts of MCAgents and hands them out. It is the only
 * class that connects them, so a platform module never sees which database or
 * AI client is behind them.
 */
public final class MCAgentsProvider {

    private final Storage storage;
    private final ProviderSettings settings;
    private final OpenRouterPlatform platform;
    private final AccountStore accounts;
    private final ApiKeyResolver keys;
    private final AccountPrompts accountPrompts;
    private final ToolRegistry tools;
    private final CategoryRegistry categories;
    private final AgentRunner runner;

    private MCAgentsProvider(Storage storage, String secret, ProviderSettings settings, ToolRegistry tools,
                             CategoryRegistry categories, Logger logger) {
        this.storage = storage;
        this.settings = settings;
        this.tools = tools;
        this.categories = categories;
        this.platform = new OpenRouterPlatform(storage.database());
        this.accounts = new AccountStore(storage.database(), new TokenCipher(secret, logger), this.platform,
                settings.model(Modality.TEXT));
        this.keys = new ApiKeyResolver(settings.serverKey(), this.accounts::storedKey);
        this.accountPrompts = new AccountPrompts(storage.database());
        this.runner = new AgentRunner(settings, new OpenRouterClient(), this.accounts, this.keys, tools, categories);
    }

    /**
     * Connects the storage and builds the parts.
     *
     * @param databaseType    The {@code database.type}; blank for SQLite.
     * @param databaseOptions The connection options of that type.
     * @param secret          What stored API keys are encrypted with.
     * @param settings        How AI calls are made.
     * @param tools           The registered tools.
     * @param categories      The registered categories.
     * @param logger          Where problems are reported.
     * @return The provider.
     * @throws IllegalArgumentException When the database settings are not valid.
     */
    public static MCAgentsProvider create(String databaseType, Map<String, Object> databaseOptions, String secret,
                                          ProviderSettings settings, ToolRegistry tools, CategoryRegistry categories,
                                          Logger logger) {
        return new MCAgentsProvider(Storage.open(databaseType, databaseOptions), secret, settings, tools, categories, logger);
    }

    /** {@return the API address, the server's key and the models} */
    public ProviderSettings settings() {
        return this.settings;
    }

    /** {@return the platform and its models} */
    public OpenRouterPlatform platform() {
        return this.platform;
    }

    /** {@return the stored key, model and log of each account} */
    public AccountStore accounts() {
        return this.accounts;
    }

    /** {@return the key each caller spends} */
    public ApiKeyResolver keys() {
        return this.keys;
    }

    /** {@return the prompts each account saved} */
    public AccountPrompts accountPrompts() {
        return this.accountPrompts;
    }

    /** {@return the registered tools} */
    public ToolRegistry tools() {
        return this.tools;
    }

    /** {@return the registered categories} */
    public CategoryRegistry categories() {
        return this.categories;
    }

    /** {@return the runner that answers requests} */
    public AgentRunner runner() {
        return this.runner;
    }

    /** {@return the central server's agent, empty unless the storage is the central server} */
    public Optional<GlobalAgent> globalAgent() {
        return Optional.ofNullable(this.storage.globalAgent());
    }

    /**
     * Disconnects the storage.
     *
     * @return A future that completes when the storage is closed.
     */
    public CompletableFuture<Void> close() {
        return this.storage.database().close();
    }
}
