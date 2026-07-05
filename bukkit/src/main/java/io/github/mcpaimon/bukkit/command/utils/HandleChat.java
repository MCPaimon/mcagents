package io.github.mcpaimon.bukkit.command.utils;

import io.github.mcpaimon.bukkit.command.MCAgentsCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Utility class to handle toggling the AI Chat Mode.
 */
public class HandleChat {

    /**
     * Invokes the toggling of interactive AI chat mode for a player.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command (must be a player).
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] The /ai chat command is only for players. Use '/ai ask <prompt>' instead.");
            return;
        }
        
        if (command.getAiChatSessions().contains(player.getUniqueId())) {
            command.getAiChatSessions().remove(player.getUniqueId());
            player.sendMessage(ChatColor.RED + "[MCAgents] AI Chat Mode: OFF");
        } else {
            command.getAiChatSessions().add(player.getUniqueId());
            player.sendMessage(ChatColor.GREEN + "[MCAgents] AI Chat Mode: ON. Type 'quit' or 'exit' to stop.");
        }
    }
}
