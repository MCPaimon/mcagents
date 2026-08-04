package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.bukkit.Permissions;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Utility class to display the command help menu.
 */
public class HandleHelp {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleHelp() {
    }

    /**
     * Invokes the display of available commands tailored to the sender's permissions.
     *
     * @param sender The sender receiving the help menu.
     */
    public static void invoke(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "--- MCAgents Help ---");
        sender.sendMessage(ChatColor.WHITE + "/ai ask - Toggle stateless AI ask mode: each message answered on its own (type 'quit' or 'exit' to end)");
        sender.sendMessage(ChatColor.WHITE + "/ai chat - Toggle continued AI chat mode: remembers the conversation (type 'quit' or 'exit' to end)");
        if (sender instanceof Player) {
            sender.sendMessage(ChatColor.WHITE + "/ai prompt [id] - Run one of your saved prompts");
        } else {
            sender.sendMessage(ChatColor.WHITE + "/ai prompt [id] - Run a server prompt from prompts.json (console only)");
        }
        sender.sendMessage(ChatColor.WHITE + "/ai active set <model> - Set your active OpenRouter model");
        sender.sendMessage(ChatColor.WHITE + "/ai token set <token> - Set your own OpenRouter API token");
        if (sender.hasPermission(Permissions.COMMAND_RELOAD)) {
            sender.sendMessage(ChatColor.WHITE + "/ai reload prompts - Reload prompts from prompts.json");
        }
        if (sender.hasPermission(Permissions.COMMAND_TESTER)) {
            sender.sendMessage(ChatColor.WHITE + "/ai tester <plugin> [id] - Run automated tests from tester.json and save Markdown reports");
        }
    }
}
