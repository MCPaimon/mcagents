package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.List;

/** What the tools around saved prompts share. */
abstract class PromptTool implements AgentTool {

    final MCAgentsProvider provider;

    PromptTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    @Override
    public final List<String> getCategories() {
        return List.of("system_management", "admin");
    }

    @Override
    public final String getPermission() {
        return ToolAccess.defaultPermission(getName());
    }

    @Override
    public final boolean needsConfirmation() {
        return true;
    }

    /**
     * Warns about names that are not registered, so a typo is caught early.
     * They are still allowed: another plugin may register the tool later.
     */
    final String unknownToolsWarning(List<String> tools) {
        List<String> unknown = tools.stream().filter(name -> this.provider.tool(name).isEmpty()).toList();
        return unknown.isEmpty() ? ""
                : " Warning: these tools are not currently registered: " + String.join(", ", unknown) + ".";
    }
}
