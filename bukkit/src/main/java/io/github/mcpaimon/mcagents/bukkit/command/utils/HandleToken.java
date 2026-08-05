package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.mcagents.bukkit.util.AIErrors;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.Arrays;

/**
 * Handles {@code /agents token set <openrouter api key>}, storing the caller's
 * own OpenRouter API key.
 *
 * <p>OpenRouter is the only platform MCAgents talks to, so a key needs no
 * platform to go with it. The key is encrypted before it is stored and every
 * caller authenticates with their own.</p>
 *
 * <p>The server does not store a key here: anything running as the server
 * spends {@code server_openrouter_api_key} from {@code config.yml}, so this
 * command tells the console to edit the file instead.</p>
 */
public final class HandleToken {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleToken() {
    }

    /**
     * Stores the OpenRouter API key of the calling account.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param type    The caller type.
     * @param uuid    The unique identifier of the caller.
     * @param args    The command arguments; everything after {@code token set} is the key.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (args.length < 3 || !args[1].equalsIgnoreCase("set")) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents token set <openrouter api key>");
            return;
        }

        if (command.isServerCaller(type)) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] The server's key is not stored here. Set 'server_openrouter_api_key' in config.yml instead.");
            return;
        }

        // Everything after 'set' is the key, so a key carrying a space is
        // stored whole rather than silently truncated.
        String token = String.join(" ", Arrays.copyOfRange(args, 2, args.length)).trim();
        if (token.isEmpty()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents token set <openrouter api key>");
            return;
        }

        command.getProvider().setupAccount(type, uuid, token).thenRun(() ->
            sender.sendMessage(ChatColor.GREEN + "[MCAgents] Your OpenRouter API key has been saved.")
        ).exceptionally(throwable -> {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Failed to save the key. " + AIErrors.rootMessage(throwable));
            return null;
        });
    }
}
