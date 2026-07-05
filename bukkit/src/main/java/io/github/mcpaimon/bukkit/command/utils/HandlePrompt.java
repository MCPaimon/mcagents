package io.github.mcpaimon.bukkit.command.utils;

import io.github.mcpaimon.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.common.MCAgentsProvider.PromptEntry;
import io.github.mcpaimon.tools.AITool;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * Utility class to handle running reusable prompts stored in {@code plugins/MCAgents/prompts.json}.
 */
public class HandlePrompt {

    /** The prompt id used when none is supplied on the command line. */
    private static final String DEFAULT_PROMPT_ID = "example";

    /**
     * Runs a reusable prompt from {@code prompts.json}. When the entry names tools, only those tools
     * are sent to the AI; otherwise the full category and tool selection workflow is used.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param type    The account type.
     * @param uuid    The unique identifier of the account.
     * @param args    Command arguments; {@code args[1]}, when present, is the prompt id.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: You do not have permission to use this command.");
            return;
        }

        String id = (args.length > 1) ? args[1] : DEFAULT_PROMPT_ID;
        PromptEntry entry = command.getProvider().getPrompt(id);

        if (entry == null) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Prompt '" + id + "' not found in prompts.json. Available: "
                    + ChatColor.GRAY + String.join(", ", command.getProvider().getPromptIds()));
            return;
        }

        if (entry.prompt() == null || entry.prompt().isBlank()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Prompt '" + id + "' has no text in prompts.json.");
            return;
        }

        List<AITool> tools = HandleAsk.resolveTools(command.getProvider(), entry.tools());
        if (tools.isEmpty()) {
            // No specific tools requested: run the full category and tool selection workflow.
            HandleAsk.invoke(command, sender, type, uuid, entry.prompt());
        } else {
            HandleAsk.invokeWithTools(command, sender, type, uuid, entry.prompt(), tools);
        }
    }
}
