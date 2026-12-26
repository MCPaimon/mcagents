package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

/** {@code /agents provider list} shows the AI providers, and {@code add <name> <url>} adds one. */
final class ProviderSubcommand {

    private final MCAgentsProvider provider;

    ProviderSubcommand(MCAgentsProvider provider) {
        this.provider = provider;
    }

    void run(CommandSender sender, String[] args) {
        if (args.length == 2 && args[1].equalsIgnoreCase("list")) {
            list(sender);
        } else if (args.length == 4 && args[1].equalsIgnoreCase("add")) {
            if (Permissions.check(sender, Permissions.ADMIN_PROVIDER)) {
                add(sender, args[2], args[3]);
            }
        } else {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents provider <list|add <name> <url>>");
        }
    }

    private void list(CommandSender sender) {
        this.provider.providers().whenComplete((providers, error) -> {
            if (error != null) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Could not read the providers. " + ErrorText.of(error));
                return;
            }
            providers.forEach(found -> sender.sendMessage(ChatColor.GRAY + "[MCAgents] " + found.name() + ": " + found.url()));
        });
    }

    private void add(CommandSender sender, String name, String url) {
        this.provider.addProvider(name, url).whenComplete((added, error) -> sender.sendMessage(error == null
                ? ChatColor.GREEN + "[MCAgents] Provider " + name + " added. Next: /agents token set " + name
                        + " and /agents model add " + name + ":<model>"
                : ChatColor.RED + "[MCAgents] Error: Could not add the provider. " + ErrorText.of(error)));
    }
}
