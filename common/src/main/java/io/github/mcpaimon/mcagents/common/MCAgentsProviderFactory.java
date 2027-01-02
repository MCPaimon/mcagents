package io.github.mcpaimon.mcagents.common;

import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.log.PluginLog;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.common.account.AccountStore;
import io.github.mcpaimon.mcagents.common.account.ModelChoice;
import io.github.mcpaimon.mcagents.common.account.ServerAccess;
import io.github.mcpaimon.mcagents.common.account.Spending;
import io.github.mcpaimon.mcagents.common.account.TokenCipher;
import io.github.mcpaimon.mcagents.common.central.GlobalQuestions;
import io.github.mcpaimon.mcagents.common.client.OpenRouterClient;
import io.github.mcpaimon.mcagents.common.client.TextModels;
import io.github.mcpaimon.mcagents.common.prompt.AccountPrompts;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.prompt.SavedPrompts;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import io.github.mcpaimon.mcagents.common.workflow.AgentRunner;

import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Logger;

/** Connects the storage and the parts of MCAgents, and puts the {@link MCAgentsProvider} in front of them. */
public final class MCAgentsProviderFactory {

    private MCAgentsProviderFactory() {
    }

    /**
     * Connects the storage and builds the provider.
     *
     * @param databaseType    The {@code database.type}; blank for SQLite.
     * @param databaseOptions The connection options of that type.
     * @param secret          What stored API keys are encrypted with.
     * @param settings        How AI calls are made.
     * @param tools           The registered tools.
     * @param categories      The registered categories.
     * @param serverPrompts   The server's prompts.
     * @param guard           The rules a caller is held to in every AI call, blank for one who is trusted.
     * @param operators       Tells whether a caller is an operator, who uses the key and the model of the server.
     * @param logger          Where problems are reported.
     * @param log             Where every change is written.
     * @return The provider.
     * @throws IllegalArgumentException When the database settings are not valid.
     */
    public static MCAgentsProvider create(String databaseType, Map<String, Object> databaseOptions, String secret,
                                          ProviderSettings settings, ToolRegistry tools, CategoryRegistry categories,
                                          PromptRegistry serverPrompts, Function<ToolCaller, String> guard,
                                          Predicate<ToolCaller> operators, Logger logger, PluginLog log) {
        Storage storage = Storage.open(databaseType, databaseOptions);
        AgentDatabase database = log.observe(AgentDatabase.class, storage.database(), AgentLogEntries::describe);
        AiPlatforms platforms = new AiPlatforms(database, settings.url());
        AccountStore accounts = new AccountStore(database, new TokenCipher(secret, logger), platforms,
                settings.model(Modality.TEXT), settings.maxIterations());
        Spending spending = new Spending(accounts, platforms, operators);
        ServerAccess server = new ServerAccess(accounts, platforms, logger);
        server.refresh().join();
        OpenRouterClient client = new OpenRouterClient();
        return new MCAgentsProvider(settings, tools, categories,
                new SavedPrompts(serverPrompts, new AccountPrompts(database)), platforms, accounts,
                new ModelChoice(accounts, platforms, new TextModels(client)), server,
                new AgentRunner(settings, client, platforms, accounts, spending, server, tools, categories, guard),
                new GlobalQuestions(storage.globalAgent(), platforms, spending), database);
    }
}
