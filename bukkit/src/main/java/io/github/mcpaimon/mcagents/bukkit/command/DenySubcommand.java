package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

/** {@code /agents deny <code>}: refuses a tool call the sender was shown. */
final class DenySubcommand {

    private final MCAgentsProvider provider;

    DenySubcommand(MCAgentsProvider provider) {
        this.provider = provider;
    }

    void run(CommandSender sender, ToolCaller caller, String[] args) {
        if (args.length != 2) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents deny <code>");
        } else if (this.provider.refuseTool(caller, args[1])) {
            sender.sendMessage(ChatColor.GREEN + "[MCAgents] Refused. The tool does not run.");
        } else {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: No call of yours waits under this code.");
        }
    }
}
