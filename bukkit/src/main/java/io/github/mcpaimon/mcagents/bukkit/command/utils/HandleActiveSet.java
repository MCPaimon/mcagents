package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;
import java.util.Optional;

/**
 * Utility class to handle setting the active AI platform and model.
 */
public class HandleActiveSet {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleActiveSet() {
    }

    /**
     * Invokes the logic to set a user's active AI session.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param type    The account type.
     * @param uuid    The unique identifier of the account.
     * @param args    The command arguments.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (args.length >= 4 && args[1].equalsIgnoreCase("set")) {
            String pName = args[2];
            String mName = args[3];

            Optional<AIPlatform> platformOpt = command.getPlatformCache().stream()
                    .filter(p -> p.displayName().equalsIgnoreCase(pName))
                    .findFirst();
            
            if (platformOpt.isEmpty()) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Platform '" + pName + "' not found.");
                return;
            }
            
            AIPlatform p = platformOpt.get();
            List<AIModel> models = command.getModelCache().get(p.id());
            
            if (models == null || models.stream().noneMatch(m -> m.modelId().equalsIgnoreCase(mName))) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Model '" + mName + "' not found for platform '" + pName + "'.");
                return;
            }

            command.getProvider().setActiveSession(type, uuid, p.id(), mName).thenRun(() -> {
                sender.sendMessage(ChatColor.GREEN + "[MCAgents] Active AI successfully set to platform: " + pName + ", model: " + mName);
                command.refreshCache();
            }).exceptionally(throwable -> {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Failed to set active AI. " + throwable.getMessage());
                return null;
            });
        } else {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /ai active set <platform> <model>");
        }
    }
}
