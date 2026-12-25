package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.bukkit.entity.Player;

/** {@code /agents confirm <code>}: runs a tool call the sender was shown. */
final class ConfirmSubcommand {

    private final MCAgentsProvider provider;

    ConfirmSubcommand(MCAgentsProvider provider) {
        this.provider = provider;
    }

    void run(CommandSender sender, ToolCaller caller, String[] args) {
        if (!(sender instanceof Player || sender instanceof ConsoleCommandSender || sender instanceof RemoteConsoleCommandSender)) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Only a person can confirm.");
            return;
        }
        if (args.length != 2) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents confirm <code>");
            return;
        }
        this.provider.confirmTool(caller, args[1]).thenAccept(result -> sender.sendMessage(
                (result.startsWith("Error") ? ChatColor.RED : ChatColor.GREEN) + "[MCAgents] " + result));
    }
}
