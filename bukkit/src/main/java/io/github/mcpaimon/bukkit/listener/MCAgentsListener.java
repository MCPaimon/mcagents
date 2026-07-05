package io.github.mcpaimon.bukkit.listener;

import io.github.mcpaimon.api.model.AIActiveSession;
import io.github.mcpaimon.bukkit.event.PreGenerateSummaryEvent;
import io.github.mcpaimon.bukkit.manager.PendingRequestManager;
import io.github.mcpaimon.bukkit.util.AIErrors;
import io.github.mcpaimon.common.MCAgentsProvider;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles Bukkit/Spigot events related to the MCAgents system, specifically processing chat AI interactions.
 */
public class MCAgentsListener implements Listener {

    private final Plugin plugin;
    private final MCAgentsProvider provider;
    private final Set<UUID> aiChatSessions;
    private final MCAgentsProvider.IAIWorkflowClient aiClient;

    /**
     * Tracker blocking normal players from overlapping AI requests until the
     * previous one answered or its countdown expired.
     */
    private final PendingRequestManager requestGuard;

    /**
     * Temporarily stores the accumulated chat history and token usage for players currently in an AI chat session.
     */
    private final Map<UUID, ChatLogSession> sessionLogMap = new ConcurrentHashMap<>();

    public MCAgentsListener(Plugin plugin, MCAgentsProvider provider, Set<UUID> aiChatSessions, MCAgentsProvider.IAIWorkflowClient aiClient, PendingRequestManager requestGuard) {
        this.plugin = plugin;
        this.provider = provider;
        this.aiChatSessions = aiChatSessions;
        this.aiClient = aiClient;
        this.requestGuard = requestGuard;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID playerUuid = player.getUniqueId();

        if (this.aiChatSessions.contains(playerUuid)) {
            event.setCancelled(true);
            String message = event.getMessage().trim();
            // Only normal players are held to the pending request countdown.
            boolean guarded = !player.isOp();

            // When the player decides to end the session
            if (message.equalsIgnoreCase("quit") || message.equalsIgnoreCase("exit")) {
                if (guarded && this.requestGuard.isPending(playerUuid)) {
                    player.sendMessage(ChatColor.RED + "[MCAgents] You cannot quit while the AI is still responding. Please wait up to "
                            + this.requestGuard.remainingSeconds(playerUuid) + "s.");
                    return;
                }
                this.aiChatSessions.remove(playerUuid);
                player.sendMessage(ChatColor.RED + "[MCAgents] AI Chat Mode: OFF. Session ended.");
                saveAndClearSessionLog(playerUuid);
                return;
            }

            if (guarded && !this.requestGuard.tryBegin(playerUuid)) {
                player.sendMessage(ChatColor.RED + "[MCAgents] The AI is still working on your previous request. Please wait up to "
                        + this.requestGuard.remainingSeconds(playerUuid) + "s before sending another prompt.");
                return;
            }

            player.sendMessage(ChatColor.YELLOW + "[You -> AI]: " + ChatColor.WHITE + message);

            if (this.aiClient == null) {
                if (guarded) {
                    this.requestGuard.finish(playerUuid);
                }
                player.sendMessage(ChatColor.RED + "[System Error]: AI Client is not configured. Cannot process request.");
                return;
            }

            player.sendMessage(ChatColor.GRAY + "[System]: Processing your request...");

            // Fetch dynamic Active Session from Database
            this.provider.getActiveSession("player", playerUuid.toString()).thenAccept(sessionOpt -> {
                if (sessionOpt.isEmpty()) {
                    if (guarded) {
                        this.requestGuard.finish(playerUuid);
                    }
                    player.sendMessage(ChatColor.RED + "[System Error]: No active AI session found. Please use /ai set active.");
                    return;
                }

                AIActiveSession session = sessionOpt.get();

                this.provider.sendPrompt("player", playerUuid.toString(), session.platformId(), session.modelId(), message, this.aiClient, (acc, results) -> {
                    // Fire Bukkit event to allow modifications to tool results
                    PreGenerateSummaryEvent preEvent = new PreGenerateSummaryEvent(acc, message, results);
                    Bukkit.getPluginManager().callEvent(preEvent);
                    return preEvent.getToolResults();
                }).thenAccept(response -> {
                    player.sendMessage(ChatColor.LIGHT_PURPLE + "[AI]: " + ChatColor.WHITE + response.content());

                    if (response.totalTokens() > 0) {
                        String usageText = String.format("[Usage]: %d Tokens (Prompt: %d, Completion: %d)",
                                response.totalTokens(), response.promptTokens(), response.completionTokens());
                        player.sendMessage(ChatColor.GRAY + usageText);
                    }

                    // Append the interaction to the player's active session log map
                    ChatLogSession logData = sessionLogMap.computeIfAbsent(playerUuid, k -> new ChatLogSession(session.platformId(), session.modelId()));
                    logData.appendHistory(message, response.content());
                    logData.addTokens(response.totalTokens());

                }).exceptionally(throwable -> {
                    player.sendMessage(ChatColor.RED + "[System Error]: Failed to get response from AI. " + AIErrors.rootMessage(throwable));
                    return null;
                }).whenComplete((v, t) -> {
                    // Release the countdown on every outcome: answer or error.
                    if (guarded) {
                        this.requestGuard.finish(playerUuid);
                    }
                });
            }).exceptionally(e -> {
                if (guarded) {
                    this.requestGuard.finish(playerUuid);
                }
                player.sendMessage(ChatColor.RED + "[System Error]: " + AIErrors.rootMessage(e));
                return null;
            });
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID playerUuid = event.getPlayer().getUniqueId();
        // Clear chat mode and any pending request, and save logs if any exist
        this.aiChatSessions.remove(playerUuid);
        this.requestGuard.finish(playerUuid);
        saveAndClearSessionLog(playerUuid);
    }

    /**
     * Saves the accumulated session chat log to the database and removes it from memory.
     * * @param playerUuid The UUID of the player.
     */
    private void saveAndClearSessionLog(UUID playerUuid) {
        ChatLogSession logData = sessionLogMap.remove(playerUuid);
        if (logData != null && logData.hasHistory()) {
            this.provider.insertLog(
                "player",
                playerUuid.toString(),
                logData.getPlatformId(),
                logData.getModelId(),
                logData.getFormattedHistory(),
                logData.getTotalTokens()
            ).thenAccept(savedLog -> {
                // Successfully saved log to database
            }).exceptionally(throwable -> {
                this.plugin.getLogger().warning("Failed to save AI chat log for player " + playerUuid + ": " + throwable.getMessage());
                return null;
            });
        }
    }

    /**
     * Internal object to hold cumulative chat history and token usage for an ongoing session.
     */
    private static class ChatLogSession {
        private final int platformId;
        private final String modelId;
        private final StringBuilder history;
        private int totalTokens;

        public ChatLogSession(int platformId, String modelId) {
            this.platformId = platformId;
            this.modelId = modelId;
            this.history = new StringBuilder();
            this.totalTokens = 0;
        }

        public void appendHistory(String prompt, String response) {
            this.history.append("User: ").append(prompt).append("\n");
            this.history.append("AI: ").append(response).append("\n\n");
        }

        public void addTokens(int tokens) {
            this.totalTokens += tokens;
        }

        public boolean hasHistory() {
            return this.history.length() > 0;
        }

        public String getFormattedHistory() {
            return this.history.toString().trim();
        }

        public int getPlatformId() {
            return platformId;
        }

        public String getModelId() {
            return modelId;
        }

        public int getTotalTokens() {
            return totalTokens;
        }
    }
}
