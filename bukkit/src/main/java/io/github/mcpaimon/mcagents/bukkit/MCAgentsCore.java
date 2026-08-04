package io.github.mcpaimon.mcagents.bukkit;

import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.mcagents.bukkit.listener.MCAgentsListener;
import io.github.mcpaimon.mcagents.bukkit.manager.ChatMemoryManager;
import io.github.mcpaimon.mcagents.bukkit.manager.PendingRequestManager;
import io.github.mcpaimon.mcagents.bukkit.manager.PromptManager;
import io.github.mcpaimon.mcagents.bukkit.manager.TesterManager;
import io.github.mcpaimon.mcagents.bukkit.storage.FileStorageBackend;
import io.github.mcpaimon.mcagents.bukkit.tabcompleter.MCAgentsTabCompleter;
import io.github.mcpaimon.mcagents.bukkit.tools.AddPromptToolsTool;
import io.github.mcpaimon.mcagents.bukkit.tools.ChangeTokenTool;
import io.github.mcpaimon.mcagents.bukkit.tools.CreateModel;
import io.github.mcpaimon.mcagents.bukkit.tools.CreatePlatform;
import io.github.mcpaimon.mcagents.bukkit.tools.CreatePromptTool;
import io.github.mcpaimon.mcagents.bukkit.tools.CustomToolLoader;
import io.github.mcpaimon.mcagents.bukkit.tools.DeleteTokenTool;
import io.github.mcpaimon.mcagents.bukkit.tools.GetTokenTool;
import io.github.mcpaimon.mcagents.bukkit.tools.SetTokenTool;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared bootstrap for the built-in core features of the MCAgents plugin.
 *
 * <p>Registers the {@code /ai} command, the chat listener, the dynamic tool
 * categories, the built-in account and system management tools, and the
 * custom script tools. Every platform entry point (PaperMC, SpigotMC,
 * FoliaMC) calls {@link #register(JavaPlugin, MCAgentsProvider, Set)} once
 * after the provider has been initialized.</p>
 */
public final class MCAgentsCore {

    /**
     * Prevents instantiation: this class is a holder of static wiring.
     */
    private MCAgentsCore() {
    }

    /**
     * Wires the core commands, listeners, categories, and tools into the
     * running plugin.
     *
     * @param plugin         The MCAgents plugin instance for the current platform.
     * @param provider       The central provider for AI workflows and queries.
     * @param aiChatSessions The shared set of players currently in AI chat mode.
     */
    public static void register(JavaPlugin plugin, MCAgentsProvider provider, Set<UUID> aiChatSessions) {
        // Persist categories and prompts under plugins/MCAgents
        File mcagentsDir = plugin.getDataFolder();
        FileStorageBackend storageBackend = new FileStorageBackend(mcagentsDir, plugin.getLogger());
        provider.setStorageBackend(storageBackend);

        // Manager exposing the prompt registry
        PromptManager promptManager = new PromptManager(provider, storageBackend);

        // One pending AI request per normal player, released on response or countdown expiry
        long responseTimeout = plugin.getConfig().getLong("ai_response_timeout", 60);
        PendingRequestManager pendingRequests = new PendingRequestManager(responseTimeout);

        // Conversation memory shared by the command and the chat listener so every
        // chat session (player or console) continues across messages
        ChatMemoryManager chatMemory = new ChatMemoryManager(provider, plugin.getLogger());

        // Sessions in stateless ask mode (a subset of aiChatSessions): tools, but no memory.
        // Shared by the command (which toggles it) and the listener (which reads it).
        Set<UUID> statelessSessions = ConcurrentHashMap.newKeySet();

        // Automated test registry backed by tester.json (created with a default example on first run)
        TesterManager testerManager = new TesterManager(mcagentsDir, plugin.getLogger());

        // 1. Wire the /ai command declared in plugin.yml
        MCAgentsCommand aiCommandExecutor = new MCAgentsCommand(plugin, provider, aiChatSessions, statelessSessions, promptManager, pendingRequests, chatMemory, testerManager);
        MCAgentsTabCompleter aiTabCompleter = new MCAgentsTabCompleter(aiCommandExecutor);

        PluginCommand aiCommand = plugin.getCommand("ai");
        if (aiCommand != null) {
            aiCommand.setExecutor(aiCommandExecutor);
            aiCommand.setTabCompleter(aiTabCompleter);
        } else {
            plugin.getLogger().warning("Command 'ai' is not defined in plugin.yml. Skipped command registration.");
        }

        // 2. Register the chat listener
        plugin.getServer().getPluginManager().registerEvents(
                new MCAgentsListener(provider, aiChatSessions, statelessSessions, pendingRequests, chatMemory, plugin.getLogger()), plugin);

        // 3. Load and register categories dynamically from JSON
        File categoriesFile = new File(mcagentsDir, "categories.json");
        CustomToolLoader.loadCategories(categoriesFile, provider, plugin.getLogger());

        // 4. Register built-in tools
        provider.registerTool(new ChangeTokenTool(provider));
        provider.registerTool(new SetTokenTool(provider));
        provider.registerTool(new CreatePlatform(provider));
        provider.registerTool(new CreateModel(provider, pid ->
                provider.getModels(pid).thenApply(models ->
                        models.stream().map(m -> m.modelId()).toList()
                )
        ));
        provider.registerTool(new DeleteTokenTool(provider));
        provider.registerTool(new GetTokenTool(provider));
        provider.registerTool(new CreatePromptTool(provider));
        provider.registerTool(new AddPromptToolsTool(provider));

        // 5. Load custom script tools from the external directory
        File customToolsDir = new File(mcagentsDir, "tools");
        CustomToolLoader.loadCustomTools(customToolsDir, provider, plugin.getLogger());

        // 6. Load the prompt registry from prompts.json (creating defaults if missing)
        storageBackend.loadPromptsInto(provider);

        plugin.getLogger().info("Core features loaded. Tools, commands, categories, prompts, and listeners registered.");
    }
}
