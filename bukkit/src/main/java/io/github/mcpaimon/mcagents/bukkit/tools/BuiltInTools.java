package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;

import java.util.List;

/** Registers the tools MCAgents brings itself. */
public final class BuiltInTools {

    private BuiltInTools() {
    }

    /**
     * Registers every built-in tool. {@code ask_global} only exists with
     * central storage, where there is an agent to ask.
     *
     * @param provider      The parts the tools work on.
     * @param serverPrompts The server's prompts.
     */
    public static void register(MCAgentsProvider provider, PromptRegistry serverPrompts) {
        ToolRegistry registry = provider.tools();
        List<AgentTool> tools = List.of(
                SaveTokenTool.change(provider.accounts()),
                SaveTokenTool.set(provider.accounts()),
                new DeleteTokenTool(provider.accounts()),
                new GetTokenTool(provider.accounts(), provider.keys()),
                new CreateModelTool(provider.platform()),
                new CreatePromptTool(registry, serverPrompts, provider.accountPrompts(), provider.runner()),
                new AddPromptToolsTool(registry, serverPrompts, provider.accountPrompts()));
        tools.forEach(registry::register);
        provider.globalAgent().ifPresent(agent -> {
            provider.categories().register(AskGlobalTool.CATEGORY, AskGlobalTool.CATEGORY_DESCRIPTION);
            registry.register(new AskGlobalTool(provider, agent));
        });
    }
}
