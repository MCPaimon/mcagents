package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcpaimon.mcagents.bukkit.command.KeyQuestion;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** The tools MCAgents brings itself. */
public final class BuiltInTools {

    private BuiltInTools() {
    }

    /**
     * Creates every built-in tool. {@code ask_global} only exists with
     * central storage, where there is an agent to ask; its category is registered here.
     *
     * @param provider What the tools work on.
     * @param question Asks a person for a key.
     * @param gameThread Runs what reads the server.
     * @return The tools.
     */
    public static List<AgentTool> create(MCAgentsProvider provider, KeyQuestion question, Executor gameThread) {
        List<AgentTool> tools = new ArrayList<>(List.of(
                SaveTokenTool.change(question),
                SaveTokenTool.set(question),
                new DeleteTokenTool(provider),
                new GetTokenTool(provider),
                new CreateModelTool(provider),
                new DeleteModelTool(provider),
                new CreatePromptTool(provider),
                new AddPromptToolsTool(provider)));
        tools.addAll(PromptEntryTools.create(provider));
        tools.addAll(AgentSettingTools.create(provider));
        provider.registerCategory(ToolRegistry.GENERAL, PlayerTools.CATEGORY_DESCRIPTION);
        tools.addAll(PlayerTools.create(gameThread));
        if (provider.hasGlobalAgent()) {
            provider.registerCategory(AskGlobalTool.CATEGORY, AskGlobalTool.CATEGORY_DESCRIPTION);
            tools.add(new AskGlobalTool(provider));
        }
        return tools;
    }
}
