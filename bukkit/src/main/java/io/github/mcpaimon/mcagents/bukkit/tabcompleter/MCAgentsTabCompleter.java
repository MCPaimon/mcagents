package io.github.mcpaimon.mcagents.bukkit.tabcompleter;

import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles tab completion for {@code /agents}.
 */
public class MCAgentsTabCompleter implements TabCompleter {

    /**
     * The command whose model cache the suggestions are read from, so
     * completion never queries the database.
     */
    private final MCAgentsCommand command;

    /**
     * Constructs the completer.
     *
     * @param command The command supplying the cached models.
     */
    public MCAgentsTabCompleter(MCAgentsCommand command) {
        this.command = command;
    }

    /** {@inheritDoc} */
    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, @NotNull String[] args) {
        List<String> rawCompletions = new ArrayList<>();

        if (!sender.hasPermission(Permissions.COMMAND)) {
            return List.of();
        }

        if (args.length == 1) {
            // Suggest only the subcommands this sender is actually allowed to run.
            addIfPermitted(rawCompletions, sender, "token", Permissions.COMMAND_TOKEN);
            addIfPermitted(rawCompletions, sender, "model", Permissions.COMMAND_MODEL);
        } else if (args.length == 2) {
            // Both subcommands take the same action word.
            if (args[0].equalsIgnoreCase("token") && sender.hasPermission(Permissions.COMMAND_TOKEN)) {
                rawCompletions.add("set");
            } else if (args[0].equalsIgnoreCase("model") && sender.hasPermission(Permissions.COMMAND_MODEL)) {
                rawCompletions.add("set");
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("model") && args[1].equalsIgnoreCase("set")
                && sender.hasPermission(Permissions.COMMAND_MODEL)) {
            // Suggest the registered OpenRouter models. A key needs no
            // completion: it is the caller's own secret.
            rawCompletions.addAll(command.getModelCache());
        }

        // Filter the completions list to match the current argument prefix
        String currentArg = args[args.length - 1].toLowerCase();
        List<String> completions = new ArrayList<>();
        for (String s : rawCompletions) {
            if (s.toLowerCase().startsWith(currentArg)) {
                completions.add(s);
            }
        }

        return completions;
    }

    /**
     * Adds one subcommand suggestion when the sender holds its node.
     *
     * @param completions The suggestion list being built.
     * @param sender      The sender completing the command.
     * @param subcommand  The subcommand to suggest.
     * @param permission  The node that subcommand requires.
     */
    private static void addIfPermitted(List<String> completions, CommandSender sender, String subcommand, String permission) {
        if (sender.hasPermission(permission)) {
            completions.add(subcommand);
        }
    }
}
