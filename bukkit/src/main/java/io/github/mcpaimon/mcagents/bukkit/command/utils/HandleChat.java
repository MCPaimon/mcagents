package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Utility class to handle toggling the continued AI Chat Mode for players and the console.
 */
public class HandleChat {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleChat() {
    }

    /**
     * Toggles the continued AI chat mode for the sender. While enabled, every chat message
     * (or console input line) continues the same conversation until the sender types
     * quit or exit.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command (player or console).
     * @param type    The account type resolved for the sender.
     * @param uuid    The session UUID resolved for the sender.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid) {
        UUID sessionId = UUID.fromString(uuid);

        if (command.getAiChatSessions().contains(sessionId)) {
            // Normal players cannot leave chat mode while the AI is still responding.
            if (sender instanceof Player player && !player.isOp() && command.getPendingRequests().isPending(sessionId)) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] You cannot quit AI chat mode while the AI is still responding. Please wait up to "
                        + command.getPendingRequests().remainingSeconds(sessionId) + "s.");
                return;
            }
            command.getAiChatSessions().remove(sessionId);
            sender.sendMessage(ChatColor.RED + "[MCAgents] AI Chat Mode: OFF. Session ended.");
            command.getChatMemory().endSession(type, sessionId);
        } else {
            command.getAiChatSessions().add(sessionId);
            sender.sendMessage(ChatColor.GREEN + "[MCAgents] AI Chat Mode: ON. The AI remembers this session's conversation. Type 'quit' or 'exit' to stop.");
            if (!(sender instanceof Player)) {
                sender.sendMessage(ChatColor.YELLOW + "[MCAgents] Every console line is now sent to the AI; other console commands are paused until you type 'quit' or 'exit'.");
            }
        }
    }
}
