package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.Arrays;

/** {@code /agents token set <key>}: stores the sender's own API key. */
final class TokenSubcommand {

    private final MCAgentsProvider provider;

    TokenSubcommand(MCAgentsProvider provider) {
        this.provider = provider;
    }

    void run(CommandSender sender, ToolCaller caller, String[] args) {
        boolean set = args.length >= 3 && args[1].equalsIgnoreCase("set");
        if (set && caller.isServer()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] The server's key is not stored here. Set 'agents.token' in config.yml instead.");
            return;
        }
        // Everything after 'set' is the key, so a key carrying a space is
        // stored whole rather than silently truncated.
        String key = set ? String.join(" ", Arrays.copyOfRange(args, 2, args.length)).trim() : "";
        if (key.isEmpty()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents token set <openrouter api key>");
            return;
        }
        this.provider.saveKey(caller, key).whenComplete((saved, error) -> sender.sendMessage(error == null
                ? ChatColor.GREEN + "[MCAgents] Your OpenRouter API key has been saved."
                : ChatColor.RED + "[MCAgents] Error: Failed to save the key. " + ErrorText.of(error)));
    }
}
