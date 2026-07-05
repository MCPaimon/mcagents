package io.github.mcpaimon.bukkit.command.utils;

import io.github.mcpaimon.bukkit.command.MCAgentsCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

/**
 * Utility class to handle testing pre-defined prompts.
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
        String promptData = command.getPromptManager().getPrompt(testKey);

        if (promptData == null) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Prompt test key '" + testKey + "' not found.");
            return;
        }

        sender.sendMessage(ChatColor.YELLOW + "[MCAgents] Running test prompt: " + ChatColor.GRAY + testKey);
        HandleAsk.invoke(command, sender, type, uuid, promptData);
    }
}
