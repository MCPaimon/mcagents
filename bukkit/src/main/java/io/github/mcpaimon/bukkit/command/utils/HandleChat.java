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
            // Normal players cannot leave chat mode while the AI is still responding.
            if (!player.isOp() && command.getPendingRequests().isPending(player.getUniqueId())) {
                player.sendMessage(ChatColor.RED + "[MCAgents] You cannot quit AI chat mode while the AI is still responding. Please wait up to "
                        + command.getPendingRequests().remainingSeconds(player.getUniqueId()) + "s.");
                return;
            }
            command.getAiChatSessions().remove(player.getUniqueId());
            player.sendMessage(ChatColor.RED + "[MCAgents] AI Chat Mode: OFF");
        } else {
            command.getAiChatSessions().add(player.getUniqueId());
            player.sendMessage(ChatColor.GREEN + "[MCAgents] AI Chat Mode: ON. Type 'quit' or 'exit' to stop.");
        }
    }
}
