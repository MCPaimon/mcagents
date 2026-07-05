package io.github.mcpaimon.bukkit.command.utils;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Utility class to display the command help menu.
 */
public class HandleHelp {

    /**
     * Invokes the display of available commands tailored to the sender's permissions.
     *
     * @param sender The sender receiving the help menu.
     */
    public static void invoke(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "--- MCAgents Help ---");
        sender.sendMessage(ChatColor.WHITE + "/ai ask <prompt> - Ask AI a question directly");
        sender.sendMessage(ChatColor.WHITE + "/ai chat - Toggle continued AI chat mode (type 'quit' or 'exit' to end)");
        if (sender instanceof Player) {
            sender.sendMessage(ChatColor.WHITE + "/ai prompt [id] - Run one of your saved prompts");
        } else {
            sender.sendMessage(ChatColor.WHITE + "/ai prompt [id] - Run a server prompt from prompts.json (console only)");
        }
        sender.sendMessage(ChatColor.WHITE + "/ai active set <platform> <model> - Set active AI model");
        sender.sendMessage(ChatColor.WHITE + "/ai token set <platform> <token> - Set API token for platform");
        if (sender.isOp()) sender.sendMessage(ChatColor.WHITE + "/ai reload prompts - Reload prompts from prompts.json");
    }
}
