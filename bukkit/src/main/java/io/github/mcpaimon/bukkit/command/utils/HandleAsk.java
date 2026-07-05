package io.github.mcpaimon.bukkit.command.utils;

import io.github.mcpaimon.api.model.AIActiveSession;
import io.github.mcpaimon.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.bukkit.event.PreGenerateSummaryEvent;
import io.github.mcpaimon.bukkit.util.AIErrors;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;

/**
 * Utility class to handle the direct AI ask command.
 */
public class HandleAsk {

    /**
     * Parses the command arguments and invokes the AI request.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender executing the command.
     * @param type    The account type.
     * @param uuid    The unique identifier of the account.
     * @param args    The command arguments.
     */
    public static void invokeCommand(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /ai ask <your prompt>");
            return;
        }
        String promptText = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        invoke(command, sender, type, uuid, promptText);
    }

    /**
     * Handles sending a direct prompt to the AI. Includes user feedback and event calling.
     *
     * @param command    The main MCAgentsCommand instance.
     * @param sender     The sender of the prompt.
     * @param type       The account type.
     * @param uuid       The account UUID.
     * @param promptText The text prompt to send.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String promptText) {
        sender.sendMessage(ChatColor.GRAY + "[MCAgents] Thinking...");

        command.getProvider().getActiveSession(type, uuid).thenCompose(sessionOpt -> {
            if (sessionOpt.isEmpty()) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: No active AI session found. Use '/ai active set <platform> <model>' first.");
                return CompletableFuture.completedFuture(null);
            }

            AIActiveSession session = sessionOpt.get();
            return command.getProvider().sendPrompt(type, uuid, session.platformId(), session.modelId(), promptText, command.getAiClient(), (acc, results) -> {
                PreGenerateSummaryEvent preEvent = new PreGenerateSummaryEvent(acc, promptText, results);
                Bukkit.getPluginManager().callEvent(preEvent);
                return preEvent.getToolResults();
            }).thenAccept(response -> {
                sender.sendMessage(ChatColor.AQUA + "[MCAgents] " + response.content());
                
                String chatHistory = "User: " + promptText + "\nAI: " + response.content() + "\n\n";
                command.getProvider().insertLog(
                    type,
                    uuid,
                    session.platformId(),
                    session.modelId(),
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
        });
    }
}
