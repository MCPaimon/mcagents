package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.bukkit.account.PromptCredentials;
import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.mcagents.bukkit.event.PreGenerateSummaryEvent;
import io.github.mcpaimon.mcagents.bukkit.manager.PendingRequestManager;
import io.github.mcpaimon.mcagents.bukkit.util.AIErrors;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.tools.AITool;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Utility class to handle the direct AI ask command.
 */
public class HandleAsk {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleAsk() {
    }

    /**
     * Toggles stateless AI ask mode for the sender. Unlike {@code /ai chat}, ask mode keeps no
     * conversation memory: while it is active every chat message (or console line) is answered on
     * its own, with tools but without the prior turns as context, until the sender types quit or
     * exit. It takes no inline prompt; the messages themselves are the prompts.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender executing the command.
     * @param type    The account type.
     * @param uuid    The unique identifier of the account.
     * @param args    The command arguments (unused; ask mode takes no inline prompt).
     */
    public static void invokeCommand(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        UUID sessionId = UUID.fromString(uuid);

        if (command.getAiChatSessions().contains(sessionId)) {
            // Already in a session: normal players cannot leave while the AI is still responding.
            if (sender instanceof Player player && !player.isOp() && command.getPendingRequests().isPending(sessionId)) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] You cannot quit while the AI is still responding. Please wait up to "
                        + command.getPendingRequests().remainingSeconds(sessionId) + "s.");
                return;
            }
            boolean wasStateless = command.getStatelessSessions().remove(sessionId);
            command.getAiChatSessions().remove(sessionId);
            sender.sendMessage(ChatColor.RED + "[MCAgents] " + (wasStateless ? "AI Ask Mode" : "AI Chat Mode") + ": OFF. Session ended.");
            command.getChatMemory().endSession(type, sessionId);
            return;
        }

        command.getAiChatSessions().add(sessionId);
        command.getStatelessSessions().add(sessionId);
        sender.sendMessage(ChatColor.GREEN + "[MCAgents] AI Ask Mode: ON. Each message is answered on its own (tools, but no memory). Type 'quit' or 'exit' to stop.");
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.YELLOW + "[MCAgents] Every console line is now sent to the AI; other console commands are paused until you type 'quit' or 'exit'.");
        }
    }

    /**
     * Handles sending a direct prompt to the AI using the full category and tool selection workflow.
     *
     * @param command    The main MCAgentsCommand instance.
     * @param sender     The sender of the prompt.
     * @param type       The account type.
     * @param uuid       The account UUID.
     * @param promptText The text prompt to send.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String promptText) {
        dispatch(command, sender, type, uuid, promptText, null);
    }

    /**
     * Handles sending a prompt restricted to an explicit set of tools, bypassing category selection.
     *
     * @param command    The main MCAgentsCommand instance.
     * @param sender     The sender of the prompt.
     * @param type       The account type.
     * @param uuid       The account UUID.
     * @param promptText The text prompt to send.
     * @param tools      The exact tools the AI is allowed to use.
     */
    public static void invokeWithTools(MCAgentsCommand command, CommandSender sender, String type, String uuid, String promptText, List<AITool> tools) {
        dispatch(command, sender, type, uuid, promptText, tools);
    }

    /**
     * Resolves the given tool names into registered {@link AITool} instances, skipping any that
     * are not registered.
     *
     * @param provider The provider holding the registered tools.
     * @param names    The tool names to resolve.
     * @return The resolved tools, in the order given.
     */
    public static List<AITool> resolveTools(MCAgentsProvider provider, List<String> names) {
        List<AITool> tools = new ArrayList<>();
        for (String name : names) {
            AITool tool = provider.getRegisteredTool(name);
            if (tool != null) {
                tools.add(tool);
            }
        }
        return tools;
    }

    /**
     * Shared implementation for both the full workflow and the tool-restricted workflow.
     * When {@code tools} is {@code null} the AI selects categories and tools automatically;
     * otherwise it may only choose from the supplied tools.
     */
    private static void dispatch(MCAgentsCommand command, CommandSender sender, String type, String uuid, String promptText, List<AITool> tools) {
        // Normal players may only have one AI request in flight; console and OPs are exempt.
        final PendingRequestManager guard = command.getPendingRequests();
        final UUID guardedUuid = (sender instanceof Player player && !player.isOp()) ? player.getUniqueId() : null;
        if (guardedUuid != null && !guard.tryBegin(guardedUuid)) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] The AI is still working on your previous request. Please wait up to "
                    + guard.remainingSeconds(guardedUuid) + "s before sending another prompt.");
            return;
        }

        sender.sendMessage(ChatColor.GRAY + "[MCAgents] Thinking...");

        // Resolve who is asking: the console reads its model and token from
        // config.yml, a player uses the token they stored themselves.
        PromptCredentials.resolve(command.getPlugin(), command.getProvider(), type, uuid).thenCompose(credentialOpt -> {
            if (credentialOpt.isEmpty()) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: " + PromptCredentials.missingMessage(type));
                return CompletableFuture.completedFuture(null);
            }

            MCAgentsProvider.AICredential credential = credentialOpt.get();
            java.util.function.BiFunction<io.github.mcpaimon.mcagents.api.model.AIAccount, String, String> interceptor = (acc, results) -> {
                PreGenerateSummaryEvent preEvent = new PreGenerateSummaryEvent(acc, promptText, results);
                Bukkit.getPluginManager().callEvent(preEvent);
                return preEvent.getToolResults();
            };

            CompletableFuture<MCAgentsProvider.AIResponse> responseFuture = (tools == null)
                    ? command.getProvider().sendPrompt(credential, promptText, interceptor)
                    : command.getProvider().sendPromptWithTools(credential, promptText, tools, interceptor);

            return responseFuture.thenAccept(response -> {
                sender.sendMessage(ChatColor.AQUA + "[MCAgents] " + response.content());

                String chatHistory = "User: " + promptText + "\nAI: " + response.content() + "\n\n";
                command.getProvider().insertLog(
                    type,
                    uuid,
                    credential.modelId(),
                    chatHistory,
                    response.totalTokens()
                ).exceptionally(throwable -> {
                    command.getPlugin().getLogger().warning("Failed to save AI chat log for /ai ask (" + uuid + "): " + throwable.getMessage());
                    return null;
                });
            });
        }).exceptionally(e -> {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: " + AIErrors.rootMessage(e));
            return null;
        }).whenComplete((v, t) -> {
            // Release the pending request on every outcome: answer, error, or missing credential.
            if (guardedUuid != null) {
                guard.finish(guardedUuid);
            }
        });
    }
}
