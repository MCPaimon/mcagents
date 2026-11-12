package io.github.mcpaimon.mcagents.bukkit;

import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.mcagents.bukkit.storage.FileStorageBackend;
import io.github.mcpaimon.mcagents.bukkit.tabcompleter.MCAgentsTabCompleter;
import io.github.mcpaimon.mcagents.bukkit.tools.AddPromptToolsTool;
import io.github.mcpaimon.mcagents.bukkit.tools.AskGlobalTool;
import io.github.mcpaimon.mcagents.bukkit.tools.BukkitToolAccess;
import io.github.mcpaimon.mcagents.bukkit.tools.ChangeTokenTool;
import io.github.mcpaimon.mcagents.bukkit.tools.CreateModel;
import io.github.mcpaimon.mcagents.bukkit.tools.CreatePromptTool;
import io.github.mcpaimon.mcagents.bukkit.tools.CustomToolLoader;
import io.github.mcpaimon.mcagents.bukkit.tools.DeleteTokenTool;
import io.github.mcpaimon.mcagents.bukkit.tools.GetTokenTool;
import io.github.mcpaimon.mcagents.bukkit.tools.SetTokenTool;
import io.github.mcpaimon.mcagents.bukkit.tools.ToolPermissionRegistrar;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

/**
 * Shared bootstrap for the built-in core features of the MCAgents plugin.
 *
 * <p>Installs the per-tool permission gate, registers the {@code /agents} command, the dynamic tool categories, the
 * built-in account and system management tools, the custom script tools, and the
 * reusable prompt registry. Every platform entry point (PaperMC, SpigotMC,
 * FoliaMC) calls {@link #register(JavaPlugin, MCAgentsProvider)} once after the
 * provider has been initialized.</p>
 *
 * <p>What is deliberately absent is any way to talk to the AI. MCAgents provides
 * the connectivity, the tools, and the prompt cache; a conversation belongs to
 * the plugin that owns it, which reaches everything registered here through
 * {@link MCAgentsProvider}.</p>
 */
public final class MCAgentsCore {

    /**
     * Prevents instantiation: this class is a holder of static wiring.
     */
    private MCAgentsCore() {
    }

    /**
     * Wires the core command, categories, tools, and prompts into the running
     * plugin.
     *
     * @param plugin   The MCAgents plugin instance for the current platform.
     * @param provider The central provider for AI workflows and queries.
     * @return The file backend the registries were loaded from, so the plugin
     *         can reread them later.
     */
    public static FileStorageBackend register(JavaPlugin plugin, MCAgentsProvider provider) {
        // Persist categories and prompts under plugins/MCAgents
        File mcagentsDir = plugin.getDataFolder();
        FileStorageBackend storageBackend = new FileStorageBackend(mcagentsDir, plugin.getLogger());
        provider.setStorageBackend(storageBackend);

        // 0. Gate every tool by its node: a player is only offered, and may only
        // run, the tools they are OP for or hold the node of. Undeclared nodes are
        // registered as default true so older add-ons keep their tools.
        provider.setToolAccess(new BukkitToolAccess());
        provider.setToolRegistrationListener(new ToolPermissionRegistrar(plugin.getServer().getPluginManager(), plugin.getLogger()));

        // 1. Wire the /agents command declared in plugin.yml
        MCAgentsCommand agentsCommandExecutor = new MCAgentsCommand(plugin, provider);
        MCAgentsTabCompleter agentsTabCompleter = new MCAgentsTabCompleter(agentsCommandExecutor);

        PluginCommand agentsCommand = plugin.getCommand("agents");
        if (agentsCommand != null) {
            agentsCommand.setExecutor(agentsCommandExecutor);
            agentsCommand.setTabCompleter(agentsTabCompleter);
        } else {
            plugin.getLogger().warning("Command 'agents' is not defined in plugin.yml. Skipped command registration.");
        }

        // 2. Load and register categories dynamically from JSON
        File categoriesFile = new File(mcagentsDir, "categories.json");
        CustomToolLoader.loadCategories(categoriesFile, provider, plugin.getLogger());

        // 3. Register built-in tools
        provider.registerTool(new ChangeTokenTool(provider));
        provider.registerTool(new SetTokenTool(provider));
        provider.registerTool(new CreateModel(provider, () ->
                provider.getModels().thenApply(models ->
                        models.stream().map(m -> m.modelId()).toList()
                )
        ));
        provider.registerTool(new DeleteTokenTool(provider));
        provider.registerTool(new GetTokenTool(provider));
        provider.registerTool(new CreatePromptTool(provider));
        provider.registerTool(new AddPromptToolsTool(provider));

        // The second brain: only with database.type central, where the central
        // server's own agent is there to ask.
        if (provider.isGlobalAgentAvailable()) {
            provider.registerCategory(AskGlobalTool.CATEGORY, AskGlobalTool.CATEGORY_DESCRIPTION);
            provider.registerTool(new AskGlobalTool(provider));
        }

        // 4. Load custom script tools from the external directory
        File customToolsDir = new File(mcagentsDir, "tools");
        CustomToolLoader.loadCustomTools(customToolsDir, provider, plugin.getLogger());

        // 5. Load the prompt registry from prompts.json (creating defaults if missing)
        storageBackend.loadPromptsInto(provider);

        plugin.getLogger().info("Core features loaded. Tools, command, categories, and prompts registered.");
        return storageBackend;
    }
}
