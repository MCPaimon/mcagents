package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * Utility class to handle setting the active AI model.
 *
 * <p>OpenRouter is the only platform MCAgents talks to, so a session is
 * described by its model alone.</p>
 */
public class HandleActiveSet {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleActiveSet() {
    }

    /**
     * Invokes the logic to set a user's active AI model.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param type    The account type.
     * @param uuid    The unique identifier of the account.
     * @param args    The command arguments.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (args.length < 3 || !args[1].equalsIgnoreCase("set")) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /ai active set <model>");
            return;
        }

        String modelId = args[2];
        List<String> models = command.getModelCache();

        if (models.stream().noneMatch(m -> m.equalsIgnoreCase(modelId))) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Model '" + modelId + "' is not registered.");
            if (!models.isEmpty()) {
                sender.sendMessage(ChatColor.GRAY + "[MCAgents] Available models: " + String.join(", ", models));
            }
            return;
        }

        command.getProvider().setActiveSession(type, uuid, modelId).thenRun(() -> {
            sender.sendMessage(ChatColor.GREEN + "[MCAgents] Active AI model successfully set to: " + modelId);
            command.refreshCache();
        }).exceptionally(throwable -> {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Failed to set the active model. " + throwable.getMessage());
            return null;
        });
    }
}
