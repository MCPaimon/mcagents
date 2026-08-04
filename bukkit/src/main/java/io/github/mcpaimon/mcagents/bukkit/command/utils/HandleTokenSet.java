package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.Arrays;

/**
 * Utility class to handle setting the caller's own OpenRouter API token.
 *
 * <p>OpenRouter is the only platform MCAgents talks to, so a token needs no
 * platform to go with it. Every player authenticates with their own key.</p>
 */
public class HandleTokenSet {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleTokenSet() {
    }

    /**
     * Invokes the logic to set the OpenRouter API token of an account.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param type    The account type.
     * @param uuid    The unique identifier of the account.
     * @param args    The command arguments.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (args.length < 3 || !args[1].equalsIgnoreCase("set")) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /ai token set <token>");
            return;
        }

        String token = String.join(" ", Arrays.copyOfRange(args, 2, args.length));

        command.getProvider().setupAccount(type, uuid, token).thenRun(() ->
            sender.sendMessage(ChatColor.GREEN + "[MCAgents] Your OpenRouter token has been saved.")
        ).exceptionally(throwable -> {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Failed to set the token. " + throwable.getMessage());
            return null;
        });
    }
}
