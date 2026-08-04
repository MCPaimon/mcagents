package io.github.mcpaimon.mcagents.bukkit.tabcompleter;

import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles tab completion for all /ai commands.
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
            addIfPermitted(rawCompletions, sender, "ask", Permissions.COMMAND_ASK);
            addIfPermitted(rawCompletions, sender, "chat", Permissions.COMMAND_CHAT);
            addIfPermitted(rawCompletions, sender, "active", Permissions.COMMAND_ACTIVE);
            addIfPermitted(rawCompletions, sender, "token", Permissions.COMMAND_TOKEN);
            addIfPermitted(rawCompletions, sender, "prompt", Permissions.COMMAND_PROMPT);
            addIfPermitted(rawCompletions, sender, "help", Permissions.COMMAND_HELP);
            addIfPermitted(rawCompletions, sender, "reload", Permissions.COMMAND_RELOAD);
            addIfPermitted(rawCompletions, sender, "tester", Permissions.COMMAND_TESTER);
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("active") || args[0].equalsIgnoreCase("token")) {
                rawCompletions.add("set");
            } else if (args[0].equalsIgnoreCase("prompt") && !(sender instanceof Player)) {
                // The file backed registry serves the console only; player prompts
                // live in the database and are not cached for tab completion.
                rawCompletions.addAll(command.getProvider().getPromptIds());
            } else if (args[0].equalsIgnoreCase("reload") && sender.hasPermission(Permissions.COMMAND_RELOAD)) {
                rawCompletions.add("prompts");
            } else if (args[0].equalsIgnoreCase("tester") && sender.hasPermission(Permissions.COMMAND_TESTER)) {
                // Suggest the plugin names registered in tester.json.
                rawCompletions.addAll(command.getTesterManager().getPluginNames());
            }
        } else if (args.length == 3) {
            if (args[0].equalsIgnoreCase("active") && args[1].equalsIgnoreCase("set")) {
                // Suggest the registered OpenRouter models. A token needs no
                // completion: it is the caller's own secret.
                rawCompletions.addAll(command.getModelCache());
            } else if (args[0].equalsIgnoreCase("tester") && sender.hasPermission(Permissions.COMMAND_TESTER)) {
                // Suggest the test ids registered for the chosen plugin.
                rawCompletions.addAll(command.getTesterManager().getTestIds(args[1]));
            }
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
