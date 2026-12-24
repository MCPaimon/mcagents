package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.List;

/** Registers the tools MCAgents brings itself. */
public final class BuiltInTools {

    private BuiltInTools() {
    }

    /**
     * Registers every built-in tool. {@code ask_global} only exists with
     * central storage, where there is an agent to ask.
     *
     * @param provider What the tools work on, and where they are registered.
     */
    public static void register(MCAgentsProvider provider) {
        List<AgentTool> tools = List.of(
                SaveTokenTool.change(provider),
                SaveTokenTool.set(provider),
                new DeleteTokenTool(provider),
                new GetTokenTool(provider),
                new CreateModelTool(provider),
                new CreatePromptTool(provider),
                new AddPromptToolsTool(provider));
        tools.forEach(provider::registerTool);
        if (provider.hasGlobalAgent()) {
            provider.registerCategory(AskGlobalTool.CATEGORY, AskGlobalTool.CATEGORY_DESCRIPTION);
            provider.registerTool(new AskGlobalTool(provider));
        }
    }
}
