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
import java.util.stream.Stream;

/** Routes {@code /agents} to its subcommands and completes it. */
public final class AgentsCommand implements TabExecutor {

    private final TokenSubcommand token;
    private final ModelSubcommand model;
    private final ConfirmSubcommand confirm;

    /**
     * Creates the command.
     *
     * @param provider Keeps the models and the waiting tool calls.
     * @param question Asks a player for a key.
     */
    public AgentsCommand(MCAgentsProvider provider, KeyQuestion question) {
        this.token = new TokenSubcommand(question);
        this.model = new ModelSubcommand(provider);
        this.confirm = new ConfirmSubcommand(provider);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        // Each subcommand needs the base node as well as its own.
        if (!Permissions.check(sender, Permissions.COMMAND)) {
            return true;
        }
        ToolCaller caller = sender instanceof Player player ? ToolCaller.player(player.getUniqueId()) : ToolCaller.SERVER;
        switch (args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT)) {
            case "token" -> {
                if (Permissions.check(sender, Permissions.COMMAND_TOKEN)) {
                    this.token.run(sender, args);
                }
            }
            case "model" -> {
                if (Permissions.check(sender, Permissions.COMMAND_MODEL)) {
                    this.model.run(sender, caller, args);
                }
            }
            case "confirm" -> {
                if (Permissions.check(sender, Permissions.COMMAND_CONFIRM)) {
                    this.confirm.run(sender, caller, args);
                }
            }
            default -> usage(sender);
        }
        return true;
    }

    private static void usage(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "--- MCAgents ---");
        if (sender.hasPermission(Permissions.COMMAND_TOKEN)) {
            sender.sendMessage(ChatColor.WHITE + "/agents token set - Store your own OpenRouter API key");
        }
        if (sender.hasPermission(Permissions.COMMAND_MODEL)) {
            sender.sendMessage(ChatColor.WHITE + "/agents model set <openrouter model> - Choose the OpenRouter model that answers you");
        }
        if (sender.hasPermission(Permissions.COMMAND_CONFIRM)) {
            sender.sendMessage(ChatColor.WHITE + "/agents confirm <code> - Run a tool the AI wants to use for you");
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
            suggestions = sender.hasPermission(Permissions.COMMAND_CONFIRM)
                    ? Stream.concat(subcommands.stream(), Stream.of("confirm")).toList() : subcommands;
        } else if (subcommands.contains(args[0].toLowerCase(Locale.ROOT))) {
            if (args.length == 2) {
                suggestions = List.of("set");
            } else if (args.length == 3 && args[0].equalsIgnoreCase("model") && args[1].equalsIgnoreCase("set")) {
                suggestions = this.model.models();
            }
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return suggestions.stream().filter(suggestion -> suggestion.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
