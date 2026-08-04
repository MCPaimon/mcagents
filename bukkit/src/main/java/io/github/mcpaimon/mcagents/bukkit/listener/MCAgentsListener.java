package io.github.mcpaimon.mcagents.bukkit.listener;

import io.github.mcpaimon.mcagents.bukkit.account.ConfiguredAccount;
import io.github.mcpaimon.mcagents.bukkit.account.PromptCredentials;
import io.github.mcpaimon.mcagents.bukkit.manager.ChatMemoryManager;
import io.github.mcpaimon.mcagents.bukkit.manager.PendingRequestManager;
import io.github.mcpaimon.mcagents.bukkit.util.AIErrors;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.plugin.Plugin;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Handles Bukkit/Spigot events related to the MCAgents system, feeding player chat messages and
 * console input lines into their continued AI chat sessions.
 */
public class MCAgentsListener implements Listener {

    /**
     * The plugin whose configuration holds the console's model and token.
     */
    private final Plugin plugin;

    /**
     * The provider every message is answered through.
     */
    private final MCAgentsProvider provider;
    /**
     * The accounts currently in an AI session, shared with the command that
     * toggles them.
     */
    private final Set<UUID> aiChatSessions;
    /** Subset of {@link #aiChatSessions} in stateless ask mode: tools, but no conversation memory. */
    private final Set<UUID> statelessSessions;

    /**
     * Tracker blocking normal players from overlapping AI requests until the
     * previous one answered or its countdown expired.
     */
    private final PendingRequestManager requestGuard;

    /**
     * The conversation memory letting every chat session continue across messages.
     */
    private final ChatMemoryManager chatMemory;

    /**
     * Constructs the listener.
     *
     * @param plugin            The plugin supplying the console credential and the logger.
     * @param provider          The provider messages are answered through.
     * @param aiChatSessions    The accounts currently in an AI session.
     * @param statelessSessions The subset of those sessions in ask mode.
     * @param requestGuard      The one-request-at-a-time guard for normal players.
     * @param chatMemory        The conversation memory of continued chat sessions.
     */
    public MCAgentsListener(Plugin plugin, MCAgentsProvider provider, Set<UUID> aiChatSessions, Set<UUID> statelessSessions, PendingRequestManager requestGuard, ChatMemoryManager chatMemory) {
        this.plugin = plugin;
        this.provider = provider;
        this.aiChatSessions = aiChatSessions;
        this.statelessSessions = statelessSessions;
        this.requestGuard = requestGuard;
        this.chatMemory = chatMemory;
    }

    /**
     * Sends a player's chat message to the AI while they are in a session, and
     * cancels the event so the message never reaches public chat.
     *
     * <p>Handled at highest priority so the message is claimed before another
     * plugin can format or broadcast it.</p>
     *
     * @param event The chat event.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID playerUuid = player.getUniqueId();

        if (!this.aiChatSessions.contains(playerUuid)) {
            return;
        }
        event.setCancelled(true);
        // Only normal players are held to the pending request countdown.
        handleChatMessage(player, "player", playerUuid, event.getMessage().trim(), !player.isOp());
    }

    /**
     * Feeds console input into the console's AI chat session. Bukkit delivers every console
     * line as a command, so while the console session is active each line is captured as a
     * chat message instead of being dispatched, until the console types quit or exit.
     */
    /**
     * Sends a console line to the AI while a console session is active, and
     * cancels the command so it is not also executed.
     *
     * <p>This is why other console commands are paused for the duration of a
     * console session: every line typed is treated as a message to the AI until
     * the session ends.</p>
     *
     * @param event The console command event.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onServerCommand(ServerCommandEvent event) {
        if (!this.aiChatSessions.contains(ConfiguredAccount.CONSOLE.id())) {
            return;
        }
        // Only capture the real console; remote senders (RCON) keep normal command dispatch.
        if (!(event.getSender() instanceof ConsoleCommandSender console)) {
            return;
        }

        event.setCancelled(true);
        String message = event.getCommand().trim();
        if (message.startsWith("/")) {
            message = message.substring(1).trim();
        }
        if (message.isEmpty()) {
            return;
        }
        // The console is never held to the pending request countdown.
        handleChatMessage(console, ConfiguredAccount.CONSOLE.accountType(), ConfiguredAccount.CONSOLE.id(), message, false);
    }

    /**
     * Ends a player's AI session when they leave, so a reconnecting player
     * starts in normal chat rather than silently talking to the AI.
     *
     * @param event The quit event.
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID playerUuid = event.getPlayer().getUniqueId();
        // Clear chat mode and any pending request, and save the conversation log if any exists
        this.aiChatSessions.remove(playerUuid);
        this.statelessSessions.remove(playerUuid);
        this.requestGuard.finish(playerUuid);
        this.chatMemory.endSession("player", playerUuid);
    }

    /**
     * Continues the sender's AI chat session with one message: quit/exit ends the session,
     * anything else is answered by the AI with the full conversation history as context.
     *
     * @param sender      The player or console sender receiving the replies.
     * @param accountType The account type owning the session ({@code player} or {@code console}).
     * @param sessionId   The session UUID (the player's UUID or the console UUID).
     * @param message     The message continuing the conversation.
     * @param guarded     Whether the sender is held to the pending request countdown.
     */
    private void handleChatMessage(CommandSender sender, String accountType, UUID sessionId, String message, boolean guarded) {
        // When the sender decides to end the session
        if (message.equalsIgnoreCase("quit") || message.equalsIgnoreCase("exit")) {
            if (guarded && this.requestGuard.isPending(sessionId)) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] You cannot quit while the AI is still responding. Please wait up to "
                        + this.requestGuard.remainingSeconds(sessionId) + "s.");
                return;
            }
            boolean wasStateless = this.statelessSessions.remove(sessionId);
            this.aiChatSessions.remove(sessionId);
            sender.sendMessage(ChatColor.RED + "[MCAgents] " + (wasStateless ? "AI Ask Mode" : "AI Chat Mode") + ": OFF. Session ended.");
            this.chatMemory.endSession(accountType, sessionId);
            return;
        }

        if (guarded && !this.requestGuard.tryBegin(sessionId)) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] The AI is still working on your previous request. Please wait up to "
                    + this.requestGuard.remainingSeconds(sessionId) + "s before sending another prompt.");
            return;
        }

        sender.sendMessage(ChatColor.YELLOW + "[You -> AI]: " + ChatColor.WHITE + message);

        sender.sendMessage(ChatColor.GRAY + "[System]: Processing your request...");

        // Resolve who is asking: the console reads its model and token from
        // config.yml, a player uses the token they stored themselves.
        PromptCredentials.resolve(this.plugin, this.provider, accountType, sessionId.toString()).thenAccept(credentialOpt -> {
            if (credentialOpt.isEmpty()) {
                if (guarded) {
                    this.requestGuard.finish(sessionId);
                }
                sender.sendMessage(ChatColor.RED + "[System Error]: " + PromptCredentials.missingMessage(accountType));
                return;
            }

            MCAgentsProvider.AICredential credential = credentialOpt.get();
            boolean stateless = this.statelessSessions.contains(sessionId);

            // Ask mode answers each message on its own; chat mode carries the prior turns.
            CompletableFuture<MCAgentsProvider.AIResponse> replyFuture = stateless
                    ? this.provider.sendPrompt(credential, message, null)
                    : this.provider.continueChatWithTools(credential, this.chatMemory.history(sessionId), message);

            replyFuture
                    .thenAccept(response -> {
                        sender.sendMessage(ChatColor.LIGHT_PURPLE + "[AI]: " + ChatColor.WHITE + response.content());

                        if (response.totalTokens() > 0) {
                            String usageText = String.format("[Usage]: %d Tokens (Prompt: %d, Completion: %d)",
                                    response.totalTokens(), response.promptTokens(), response.completionTokens());
                            sender.sendMessage(ChatColor.GRAY + usageText);
                        }

                        // Chat mode remembers the exchange so the next message continues the
                        // conversation and the full transcript is flushed when the session ends;
                        // stateless ask mode keeps no memory, so every completed turn is logged to
                        // the database immediately as its own chat entry.
                        if (!stateless) {
                            this.chatMemory.recordExchange(sessionId, credential.modelId(), message, response.content(), response.totalTokens());
                        } else {
                            logAskTurn(accountType, sessionId, credential.modelId(), message, response);
                        }
                    }).exceptionally(throwable -> {
                        sender.sendMessage(ChatColor.RED + "[System Error]: Failed to get response from AI. " + AIErrors.rootMessage(throwable));
                        return null;
                    }).whenComplete((v, t) -> {
                        // Release the countdown on every outcome: answer or error.
                        if (guarded) {
                            this.requestGuard.finish(sessionId);
                        }
                    });
        }).exceptionally(e -> {
            if (guarded) {
                this.requestGuard.finish(sessionId);
            }
            sender.sendMessage(ChatColor.RED + "[System Error]: " + AIErrors.rootMessage(e));
            return null;
        });
    }

    /**
     * Persists a single stateless {@code /ai ask} interaction as its own completed turn in the
     * {@code ai_log} table. Unlike chat mode, ask mode keeps no conversation memory, so each turn
     * must be logged immediately rather than flushed on session end. A failed save is reported as
     * a warning but never suppresses the interaction itself.
     *
     * @param accountType The account type owning the session ({@code player} or {@code console}).
     * @param sessionId   The session UUID (the player's UUID or the console's).
     * @param modelId     The model that answered, recorded on the log entry.
     * @param message     The message the user asked.
     * @param response    The AI's reply, carrying the content and token usage to log.
     */
    private void logAskTurn(String accountType, UUID sessionId, String modelId, String message, MCAgentsProvider.AIResponse response) {
        String chatHistory = "User: " + message + "\nAI: " + response.content() + "\n\n";
        this.provider.insertLog(
                accountType,
                sessionId.toString(),
                modelId,
                chatHistory,
                response.totalTokens()
        ).exceptionally(throwable -> {
            this.plugin.getLogger().warning("Failed to save AI chat log for /ai ask (" + sessionId + "): " + throwable.getMessage());
            return null;
        });
    }
}
