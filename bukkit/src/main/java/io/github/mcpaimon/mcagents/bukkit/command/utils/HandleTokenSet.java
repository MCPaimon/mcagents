package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.Arrays;
import java.util.Optional;

/**
 * Utility class to handle setting API tokens for AI platforms.
 */
public class HandleTokenSet {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleTokenSet() {
    }

    /**
     * Invokes the logic to set an API token for an account and platform.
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
            String token = String.join(" ", Arrays.copyOfRange(args, 3, args.length));

            Optional<AIPlatform> platformOpt = command.getPlatformCache().stream()
                    .filter(p -> p.displayName().equalsIgnoreCase(pName))
                    .findFirst();
            
            if (platformOpt.isEmpty()) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Platform '" + pName + "' not found.");
                return;
            }
            
            AIPlatform p = platformOpt.get();
            
            command.getProvider().setupAccount(type, uuid, p.id(), token).thenRun(() -> {
                sender.sendMessage(ChatColor.GREEN + "[MCAgents] Token successfully set for platform: " + pName);
            }).exceptionally(throwable -> {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Failed to set token. " + throwable.getMessage());
                return null;
            });
        } else {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /ai token set <platform> <token>");
        }
    }
}
