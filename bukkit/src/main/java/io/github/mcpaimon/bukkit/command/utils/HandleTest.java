package io.github.mcpaimon.bukkit.command.utils;

import io.github.mcpaimon.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.common.MCAgentsProvider.PromptEntry;
import io.github.mcpaimon.tools.AITool;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * Utility class to handle testing a specific tool through a pre-defined prompt.
 * Each test only sends the tools it names to the AI, so it exercises exactly one capability.
 */
public class HandleTest {

    /**
     * Invokes the execution of a saved test prompt.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param type    The account type.
     * @param uuid    The unique identifier of the account.
     * @param args    The command arguments containing the prompt key.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /ai test <prompt_key>");
            return;
        }

        if (!sender.isOp()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: You do not have permission to use this command.");
            return;
        }

        String testKey = args[1];
        PromptEntry entry = command.getPromptManager().getPrompt(testKey);

        if (entry == null) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Test prompt key '" + testKey + "' not found in prompts.json.");
            return;
        }

        if (entry.tools().isEmpty()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Prompt '" + testKey + "' names no tools, so it is not a tool test. Run it with /ai prompt " + testKey + " instead.");
            return;
        }

        List<AITool> tools = HandleAsk.resolveTools(command.getProvider(), entry.tools());
        if (tools.isEmpty()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Test '" + testKey + "' names no registered tools "
                    + entry.tools() + "; nothing to test.");
            return;
        }

        sender.sendMessage(ChatColor.YELLOW + "[MCAgents] Running test prompt: " + ChatColor.GRAY + testKey
                + ChatColor.YELLOW + " (tools: " + ChatColor.GRAY + String.join(", ", entry.tools()) + ChatColor.YELLOW + ")");
        HandleAsk.invokeWithTools(command, sender, type, uuid, entry.prompt(), tools);
    }
}
