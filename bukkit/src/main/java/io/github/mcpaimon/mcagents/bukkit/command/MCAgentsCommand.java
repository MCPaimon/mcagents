package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.bukkit.command.utils.*;
import io.github.mcpaimon.mcagents.bukkit.manager.ChatMemoryManager;
import io.github.mcpaimon.mcagents.bukkit.manager.PendingRequestManager;
import io.github.mcpaimon.mcagents.bukkit.manager.PromptManager;
import io.github.mcpaimon.mcagents.bukkit.manager.TesterManager;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles all /ai commands. Dynamic implementation allows support for Console, Players, 
 * and future custom account types without duplicating code.
 */
public class MCAgentsCommand implements CommandExecutor {

    /**
     * The fixed session UUID representing the console account.
     */
    public static final UUID CONSOLE_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    /**
     * The fixed account UUID used by the automated {@code /ai tester} command. Tests always run on
     * this dedicated account (configured under the {@code tester} section of {@code config.yml}) so
     * they never touch a player's or the console's account, token, or active session.
     */
    public static final UUID TESTER_UUID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    /**
     * The main plugin instance for accessing server and data folder context.
     */
    private final Plugin plugin;
    
    /**
     * Provider responsible for sending prompts, database operations, and resolving AI platforms/models.
     */
    private final MCAgentsProvider provider;
    
    /**
     * A memory set containing the UUIDs of sessions currently in AI mode (chat or ask).
     */
    private final Set<UUID> aiChatSessions;

    /**
     * The subset of {@link #aiChatSessions} that are in stateless ask mode: each message is
     * answered on its own with tools but without conversation memory. Sessions in
     * {@code aiChatSessions} but not here are continued chat sessions that keep memory.
     */
    private final Set<UUID> statelessSessions;

    /**
     * Manager responsible for loading and supplying reusable prompts.
     */
    private final PromptManager promptManager;

    /**
     * Tracker blocking normal players from overlapping AI requests until the
     * previous one answered or its countdown expired.
     */
    private final PendingRequestManager pendingRequests;

    /**
     * The conversation memory letting every chat session continue across messages.
     */
    private final ChatMemoryManager chatMemory;

    /**
     * Registry of automated test prompts (backing {@code tester.json}), grouped by plugin.
     */
    private final TesterManager testerManager;

    /**
     * A local memory cache storing the list of available AI platforms.
     * Uses volatile and immutable list for thread safety during async refreshes.
     */
    private volatile List<AIPlatform> platformCache = List.of();
    
    /**
     * A local memory cache storing the available models mapped by their platform ID.
     */
    private final ConcurrentHashMap<Integer, List<AIModel>> modelCache = new ConcurrentHashMap<>();

    /**
     * Constructs the executor and warms the platform and model caches.
     *
     * @param plugin            The plugin instance, used for server and data folder context.
     * @param provider          The provider every prompt and query goes through.
     * @param aiChatSessions    The accounts currently in an AI session.
     * @param statelessSessions The subset of those sessions in ask mode.
     * @param promptManager     The reusable prompt registry.
     * @param pendingRequests   The one-request-at-a-time guard for normal players.
     * @param chatMemory        The conversation memory of continued chat sessions.
     * @param testerManager     The automated test registry.
     */
    public MCAgentsCommand(Plugin plugin, MCAgentsProvider provider, Set<UUID> aiChatSessions, Set<UUID> statelessSessions, PromptManager promptManager, PendingRequestManager pendingRequests, ChatMemoryManager chatMemory, TesterManager testerManager) {
        this.plugin = plugin;
        this.provider = provider;
        this.aiChatSessions = aiChatSessions;
        this.statelessSessions = statelessSessions;
        this.promptManager = promptManager;
        this.pendingRequests = pendingRequests;
        this.chatMemory = chatMemory;
        this.testerManager = testerManager;
        refreshCache();
    }

    /**
     * Refreshes the local cache of platforms and models from the database asynchronously.
     */
    public void refreshCache() {
        this.provider.getPlatforms().thenAccept(platforms -> {
            this.platformCache = List.copyOf(platforms); // Thread-safe assignment
            for (AIPlatform p : platforms) {
                this.provider.getModels(p.id()).thenAccept(models -> modelCache.put(p.id(), models));
            }
        });
    }

    // Getters for utility classes to access dependencies

    /**
     * Gets the plugin instance.
     *
     * @return The plugin.
     */
    public Plugin getPlugin() { return plugin; }

    /**
     * Gets the provider every prompt and query goes through.
     *
     * @return The provider.
     */
    public MCAgentsProvider getProvider() { return provider; }

    /**
     * Gets the accounts currently in an AI session.
     *
     * @return The live session set.
     */
    public Set<UUID> getAiChatSessions() { return aiChatSessions; }

    /**
     * Gets the sessions in stateless ask mode.
     *
     * @return The live subset of ask-mode sessions.
     */
    public Set<UUID> getStatelessSessions() { return statelessSessions; }

    /**
     * Gets the reusable prompt registry.
     *
     * @return The prompt manager.
     */
    public PromptManager getPromptManager() { return promptManager; }

    /**
     * Gets the guard holding normal players to one request at a time.
     *
     * @return The pending request manager.
     */
    public PendingRequestManager getPendingRequests() { return pendingRequests; }

    /**
     * Gets the conversation memory of continued chat sessions.
     *
     * @return The chat memory manager.
     */
    public ChatMemoryManager getChatMemory() { return chatMemory; }

    /**
     * Gets the automated test registry.
     *
     * @return The tester manager.
     */
    public TesterManager getTesterManager() { return testerManager; }

    /**
     * Gets the cached platforms, refreshed asynchronously by
     * {@link #refreshCache()}.
     *
     * @return An immutable snapshot of the registered platforms.
     */
    public List<AIPlatform> getPlatformCache() { return platformCache; }

    /**
     * Gets the cached models, keyed by platform id.
     *
     * @return The live model cache.
     */
    public ConcurrentHashMap<Integer, List<AIModel>> getModelCache() { return modelCache; }

    /**
     * Resolves the account details based on the CommandSender type.
     */
    private String[] resolveAccount(CommandSender sender) {
        return (sender instanceof Player p)
            ? new String[]{"player", p.getUniqueId().toString()}
            : new String[]{"console", CONSOLE_UUID.toString()};
    }

    /** {@inheritDoc} */
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String[] accountData = resolveAccount(sender);
        String type = accountData[0];
        String uuid = accountData[1];

        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            HandleHelp.invoke(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload":
                HandleReload.invoke(this, sender, args);
                break;
            case "ask":
                HandleAsk.invokeCommand(this, sender, type, uuid, args);
                break;
            case "prompt":
                HandlePrompt.invoke(this, sender, type, uuid, args);
                break;
            case "tester":
                HandleTester.invoke(this, sender, type, uuid, args);
                break;
            case "chat":
                HandleChat.invoke(this, sender, type, uuid);
                break;
            case "active":
                HandleActiveSet.invoke(this, sender, type, uuid, args);
                break;
            case "token":
                HandleTokenSet.invoke(this, sender, type, uuid, args);
                break;
            default:
                HandleHelp.invoke(sender);
                break;
        }

        return true;
    }
}
