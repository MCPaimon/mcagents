package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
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
    private final ServerSubcommand server;
    private final ModeSubcommand mode;
    private final LimitSubcommand slave;
    private final LimitSubcommand iterations;
    private final ProviderSubcommand provider;
    private final ConfirmSubcommand confirm;
    private final DenySubcommand deny;

    /**
     * Creates the command.
     *
     * @param provider Keeps the providers, the models, the modes, the limits and the waiting tool calls.
     * @param question Asks a player for a key.
     */
    public AgentsCommand(MCAgentsProvider provider, KeyQuestion question) {
        this.token = new TokenSubcommand(question);
        this.model = new ModelSubcommand(provider);
        this.server = new ServerSubcommand(this.token, this.model);
        this.mode = new ModeSubcommand(provider);
        this.slave = new LimitSubcommand(provider, AgentLimit.SLAVES);
        this.iterations = new LimitSubcommand(provider, AgentLimit.ITERATIONS);
        this.provider = new ProviderSubcommand(provider);
        this.confirm = new ConfirmSubcommand(provider);
        this.deny = new DenySubcommand(provider);
    }

    /**
     * Makes this run and complete a command.
     *
     * @param command The command of {@code plugin.yml}.
     */
    public void register(PluginCommand command) {
        command.setExecutor(this);
        // Set as well as the executor: MCLibs wraps both, and takes a missing completer as "completes nothing".
        command.setTabCompleter(this);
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
                    this.token.run(sender, caller, caller, args);
                }
            }
            case "model" -> {
                if (Permissions.check(sender, Permissions.COMMAND_MODEL)) {
                    this.model.run(sender, caller, args);
                }
            }
            case "server" -> {
                if (Permissions.check(sender, Permissions.COMMAND_SERVER)) {
                    this.server.run(sender, caller, args);
                }
            }
            case "mode" -> {
                if (Permissions.check(sender, Permissions.COMMAND_MODE)) {
                    this.mode.run(sender, caller, args);
                }
            }
            case "slave" -> {
                if (Permissions.check(sender, Permissions.COMMAND_SLAVE)) {
                    this.slave.run(sender, caller, args);
                }
            }
            case "set" -> {
                // The short way to take the limit of the slaves away.
                if (Permissions.check(sender, Permissions.COMMAND_SLAVE)) {
                    this.slave.run(sender, caller, new String[] {"slave", "set", LimitSubcommand.UNLIMIT.equalsIgnoreCase(
                            args.length == 2 ? args[1] : "") ? LimitSubcommand.UNLIMIT : ""});
                }
            }
            case "iterations" -> {
                if (Permissions.check(sender, Permissions.COMMAND_ITERATIONS)) {
                    this.iterations.run(sender, caller, args);
                }
            }
            case "provider" -> {
                if (Permissions.check(sender, Permissions.COMMAND_PROVIDER)) {
                    this.provider.run(sender, args);
                }
            }
            case "deny" -> {
                if (Permissions.check(sender, Permissions.COMMAND_CONFIRM)) {
                    this.deny.run(sender, caller, args);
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
            sender.sendMessage(ChatColor.WHITE + "/agents token set [provider] - Store your own API key");
        }
        if (sender.hasPermission(Permissions.COMMAND_MODEL)) {
            sender.sendMessage(ChatColor.WHITE + "/agents model set <model> - Choose the model that answers you");
        }
        if (sender.hasPermission(Permissions.COMMAND_SERVER)) {
            sender.sendMessage(ChatColor.WHITE + "/agents server token set [provider] - Store the API key of the server, which every operator uses");
            sender.sendMessage(ChatColor.WHITE + "/agents server model set <model> - Choose the model of the server and its operators");
        }
        if (sender.hasPermission(Permissions.ADMIN_MODEL)) {
            sender.sendMessage(ChatColor.WHITE + "/agents model add <model> - Register an OpenRouter model, or <provider>:<model>");
            sender.sendMessage(ChatColor.WHITE + "/agents model remove <model> - Remove a model from the list");
        }
        if (sender.hasPermission(Permissions.COMMAND_PROVIDER)) {
            sender.sendMessage(ChatColor.WHITE + "/agents provider list - Show the AI providers");
        }
        if (sender.hasPermission(Permissions.ADMIN_PROVIDER)) {
            sender.sendMessage(ChatColor.WHITE + "/agents provider add <name> <url> - Add an AI provider");
        }
        if (sender.hasPermission(Permissions.COMMAND_MODE)) {
            sender.sendMessage(ChatColor.WHITE + "/agents mode <agentic|filter|manual> - Choose how often the AI asks you: never, before dangerous tools, or always");
        }
        if (sender.hasPermission(Permissions.COMMAND_SLAVE)) {
            sender.sendMessage(ChatColor.WHITE + "/agents slave set <0-10|unlimit> - Choose how many slaves your master may use at once");
            sender.sendMessage(ChatColor.WHITE + "/agents set unlimit - Let your master use any number of slaves");
        }
        if (sender.hasPermission(Permissions.COMMAND_ITERATIONS)) {
            sender.sendMessage(ChatColor.WHITE + "/agents iterations set <1-100|unlimit> - Choose how many rounds an agent may take for a message");
        }
        if (sender.hasPermission(Permissions.COMMAND_CONFIRM)) {
            sender.sendMessage(ChatColor.WHITE + "/agents confirm <code> - Run a tool the AI wants to use for you");
            sender.sendMessage(ChatColor.WHITE + "/agents deny <code> - Refuse it");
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
        if (sender.hasPermission(Permissions.COMMAND_SERVER)) {
            subcommands.add("server");
        }
        if (sender.hasPermission(Permissions.COMMAND_MODE)) {
            subcommands.add("mode");
        }
        if (sender.hasPermission(Permissions.COMMAND_SLAVE)) {
            subcommands.add("slave");
            subcommands.add("set");
        }
        if (sender.hasPermission(Permissions.COMMAND_ITERATIONS)) {
            subcommands.add("iterations");
        }
        if (sender.hasPermission(Permissions.COMMAND_PROVIDER)) {
            subcommands.add("provider");
        }
        List<String> suggestions = List.of();
        if (args.length == 1) {
            suggestions = sender.hasPermission(Permissions.COMMAND_CONFIRM)
                    ? Stream.concat(subcommands.stream(), Stream.of("confirm", "deny")).toList() : subcommands;
        } else if (subcommands.contains(args[0].toLowerCase(Locale.ROOT))) {
            if (args[0].equalsIgnoreCase("server")) {
                suggestions = args.length == 2 ? ServerSubcommand.choices() : args.length == 3 ? List.of("set")
                        : args.length > 4 || !args[2].equalsIgnoreCase("set") ? List.of()
                        : args[1].equalsIgnoreCase("token") ? this.provider.names()
                        : args[1].equalsIgnoreCase("model") ? this.model.models() : List.of();
            } else if (args[0].equalsIgnoreCase("mode")) {
                suggestions = args.length == 2 ? ModeSubcommand.modes() : List.of();
            } else if (args[0].equalsIgnoreCase("set")) {
                suggestions = args.length == 2 ? List.of(LimitSubcommand.UNLIMIT) : List.of();
            } else if (args.length == 3 && args[1].equalsIgnoreCase("set") && args[0].equalsIgnoreCase("slave")) {
                suggestions = this.slave.amounts();
            } else if (args.length == 3 && args[1].equalsIgnoreCase("set") && args[0].equalsIgnoreCase("iterations")) {
                suggestions = this.iterations.amounts();
            } else if (args[0].equalsIgnoreCase("provider")) {
                suggestions = args.length != 2 ? List.of()
                        : sender.hasPermission(Permissions.ADMIN_PROVIDER) ? List.of("list", "add") : List.of("list");
            } else if (args.length == 2) {
                suggestions = args[0].equalsIgnoreCase("model") && sender.hasPermission(Permissions.ADMIN_MODEL)
                        ? List.of("set", "add", "remove") : List.of("set");
            } else if (args.length == 3 && args[0].equalsIgnoreCase("model") && (args[1].equalsIgnoreCase("set")
                    || args[1].equalsIgnoreCase("remove") && sender.hasPermission(Permissions.ADMIN_MODEL))) {
                suggestions = this.model.models();
            } else if (args.length == 3 && args[0].equalsIgnoreCase("token") && args[1].equalsIgnoreCase("set")) {
                suggestions = this.provider.names();
            }
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return suggestions.stream().filter(suggestion -> suggestion.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
