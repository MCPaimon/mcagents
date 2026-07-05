package io.github.mcpaimon.bukkit.command.utils;

import io.github.mcpaimon.api.model.AIActiveSession;
import io.github.mcpaimon.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.bukkit.event.PreGenerateSummaryEvent;
import io.github.mcpaimon.bukkit.manager.PendingRequestManager;
import io.github.mcpaimon.bukkit.util.AIErrors;
import io.github.mcpaimon.common.MCAgentsProvider;
import io.github.mcpaimon.tools.AITool;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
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

        command.getProvider().getActiveSession(type, uuid).thenCompose(sessionOpt -> {
            if (sessionOpt.isEmpty()) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: No active AI session found. Use '/ai active set <platform> <model>' first.");
                return CompletableFuture.completedFuture(null);
            }

            AIActiveSession session = sessionOpt.get();
            java.util.function.BiFunction<io.github.mcpaimon.api.model.AIAccount, String, String> interceptor = (acc, results) -> {
                PreGenerateSummaryEvent preEvent = new PreGenerateSummaryEvent(acc, promptText, results);
                Bukkit.getPluginManager().callEvent(preEvent);
                return preEvent.getToolResults();
            };

            CompletableFuture<MCAgentsProvider.AIResponse> responseFuture = (tools == null)
                    ? command.getProvider().sendPrompt(type, uuid, session.platformId(), session.modelId(), promptText, command.getAiClient(), interceptor)
                    : command.getProvider().sendPromptWithTools(type, uuid, session.platformId(), session.modelId(), promptText, tools, command.getAiClient(), interceptor);

            return responseFuture.thenAccept(response -> {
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
        }).whenComplete((v, t) -> {
            // Release the pending request on every outcome: answer, error, or missing session.
            if (guardedUuid != null) {
                guard.finish(guardedUuid);
            }
        });
    }
}
