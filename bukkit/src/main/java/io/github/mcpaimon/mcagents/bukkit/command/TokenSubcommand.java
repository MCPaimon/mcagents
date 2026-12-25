package io.github.mcpaimon.mcagents.bukkit.command;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /agents token set}: asks the sender for an API key of their own. */
final class TokenSubcommand {

    private final KeyQuestion question;

    TokenSubcommand(KeyQuestion question) {
        this.question = question;
    }

    void run(CommandSender sender, String[] args) {
        if (args.length < 2 || !args[1].equalsIgnoreCase("set")) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents token set");
        } else if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] The server's key is not stored here. Set 'agents.token' in config.yml instead.");
        } else if (args.length > 2) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] The key was not saved. The server writes every command to its log,"
                    + " so delete that key at https://openrouter.ai/keys, make a new one and type only /agents token set.");
        } else {
            this.question.ask(player);
        }
    }
}
