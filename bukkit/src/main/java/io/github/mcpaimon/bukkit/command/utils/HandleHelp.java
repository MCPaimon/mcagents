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
        if (sender.isOp()) sender.sendMessage(ChatColor.WHITE + "/ai prompt [id] - Run a reusable prompt from prompts.json");
        if (sender instanceof Player) sender.sendMessage(ChatColor.WHITE + "/ai chat - Toggle AI chat mode");
        sender.sendMessage(ChatColor.WHITE + "/ai active set <platform> <model> - Set active AI model");
        sender.sendMessage(ChatColor.WHITE + "/ai token set <platform> <token> - Set API token for platform");
        if (sender.isOp()) sender.sendMessage(ChatColor.WHITE + "/ai test <prompt_key> - Run a test prompt");
        if (sender.isOp()) sender.sendMessage(ChatColor.WHITE + "/ai reload test prompts - Reload test prompts cache");
    }
}
