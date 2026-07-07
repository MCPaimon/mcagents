package io.github.mcpaimon.bukkit.command;

import io.github.mcpaimon.api.model.AIModel;
import io.github.mcpaimon.api.model.AIPlatform;
import io.github.mcpaimon.bukkit.command.utils.*;
import io.github.mcpaimon.bukkit.manager.ChatMemoryManager;
import io.github.mcpaimon.bukkit.manager.PendingRequestManager;
import io.github.mcpaimon.bukkit.manager.PromptManager;
import io.github.mcpaimon.bukkit.manager.TesterManager;
import io.github.mcpaimon.common.MCAgentsProvider;
import io.github.mcpaimon.common.client.MCAgentsAPIClient;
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
     * The HTTP client wrapper used to execute requests to the AI API.
     */
    private final MCAgentsAPIClient aiClient;
    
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

    public MCAgentsCommand(Plugin plugin, MCAgentsProvider provider, Set<UUID> aiChatSessions, Set<UUID> statelessSessions, MCAgentsAPIClient aiClient, PromptManager promptManager, PendingRequestManager pendingRequests, ChatMemoryManager chatMemory, TesterManager testerManager) {
        this.plugin = plugin;
        this.provider = provider;
        this.aiChatSessions = aiChatSessions;
        this.statelessSessions = statelessSessions;
        this.aiClient = aiClient;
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

    public Plugin getPlugin() { return plugin; }
    public MCAgentsProvider getProvider() { return provider; }
    public Set<UUID> getAiChatSessions() { return aiChatSessions; }
    public Set<UUID> getStatelessSessions() { return statelessSessions; }
    public MCAgentsAPIClient getAiClient() { return aiClient; }
    public PromptManager getPromptManager() { return promptManager; }
    public PendingRequestManager getPendingRequests() { return pendingRequests; }
    public ChatMemoryManager getChatMemory() { return chatMemory; }
    public TesterManager getTesterManager() { return testerManager; }
    public List<AIPlatform> getPlatformCache() { return platformCache; }
    public ConcurrentHashMap<Integer, List<AIModel>> getModelCache() { return modelCache; }

    /**
     * Resolves the account details based on the CommandSender type.
     */
    private String[] resolveAccount(CommandSender sender) {
        return (sender instanceof Player p)
            ? new String[]{"player", p.getUniqueId().toString()}
            : new String[]{"console", CONSOLE_UUID.toString()};
    }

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
