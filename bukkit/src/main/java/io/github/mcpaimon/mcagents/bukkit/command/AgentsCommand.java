package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Routes {@code /agents} to its two subcommands and completes it. */
public final class AgentsCommand implements TabExecutor {

    private final TokenSubcommand token;
    private final ModelSubcommand model;

    /**
     * Creates the command.
     *
     * @param provider Keeps the keys and models.
     */
    public AgentsCommand(MCAgentsProvider provider) {
        this.token = new TokenSubcommand(provider);
        this.model = new ModelSubcommand(provider);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        // Both subcommands need the base node as well as their own.
        if (!Permissions.check(sender, Permissions.COMMAND)) {
            return true;
        }
        ToolCaller caller = sender instanceof Player player ? ToolCaller.player(player.getUniqueId()) : ToolCaller.SERVER;
        switch (args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT)) {
            case "token" -> {
                if (Permissions.check(sender, Permissions.COMMAND_TOKEN)) {
                    this.token.run(sender, caller, args);
                }
            }
            case "model" -> {
                if (Permissions.check(sender, Permissions.COMMAND_MODEL)) {
                    this.model.run(sender, caller, args);
                }
            }
            default -> usage(sender);
        }
        return true;
    }

    private static void usage(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "--- MCAgents ---");
        if (sender.hasPermission(Permissions.COMMAND_TOKEN)) {
            sender.sendMessage(ChatColor.WHITE + "/agents token set <openrouter api key> - Store your own OpenRouter API key");
        }
        if (sender.hasPermission(Permissions.COMMAND_MODEL)) {
            sender.sendMessage(ChatColor.WHITE + "/agents model set <openrouter model> - Choose the OpenRouter model that answers you");
        }
        if (sender.hasPermission(Permissions.COMMAND_VERSION)) {
            sender.sendMessage(ChatColor.WHITE + "/agents version check - Check for a newer version");
        }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission(Permissions.COMMAND)) {
            return List.of();
        }
        List<String> subcommands = new ArrayList<>();
        if (sender.hasPermission(Permissions.COMMAND_TOKEN)) {
            subcommands.add("token");
        }
        if (sender.hasPermission(Permissions.COMMAND_MODEL)) {
            subcommands.add("model");
        }
        List<String> suggestions = List.of();
        if (args.length == 1) {
            suggestions = subcommands;
        } else if (subcommands.contains(args[0].toLowerCase(Locale.ROOT))) {
            if (args.length == 2) {
                suggestions = List.of("set");
            } else if (args.length == 3 && args[0].equalsIgnoreCase("model") && args[1].equalsIgnoreCase("set")) {
                // A key gets no completion: it is the caller's own secret.
                suggestions = this.model.models();
            }
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return suggestions.stream().filter(suggestion -> suggestion.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
