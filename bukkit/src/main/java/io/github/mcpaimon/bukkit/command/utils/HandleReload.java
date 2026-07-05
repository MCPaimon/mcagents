package io.github.mcpaimon.bukkit.command.utils;

import io.github.mcpaimon.bukkit.command.MCAgentsCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

/**
 * Utility class to handle reloading configurations and prompts.
 */
public class HandleReload {

    /**
     * Invokes the reload action for the test prompts cache.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param args    The command arguments to verify sub-actions.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String[] args) {
        if (args.length == 3 && args[1].equalsIgnoreCase("test") && args[2].equalsIgnoreCase("prompts")) {
            if (!sender.isOp()) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: You do not have permission to use this command.");
                return;
            }
            
            command.getPromptManager().reloadPrompts();
            sender.sendMessage(ChatColor.GREEN + "[MCAgents] Test prompts have been successfully reloaded into memory.");
        } else {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /ai reload test prompts");
        }
    }
}
