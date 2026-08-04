package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

/**
 * Utility class to handle reloading configurations and prompts.
 */
public class HandleReload {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleReload() {
    }

    /**
     * Invokes the reload action for the prompt registry.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param args    The command arguments to verify sub-actions.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String[] args) {
        if (args.length == 2 && args[1].equalsIgnoreCase("prompts")) {
            if (!Permissions.check(sender, Permissions.COMMAND_RELOAD)) {
                return;
            }

            command.getPromptManager().reloadPrompts();
            sender.sendMessage(ChatColor.GREEN + "[MCAgents] Prompts have been successfully reloaded into memory.");
        } else {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /ai reload prompts");
        }
    }
}
