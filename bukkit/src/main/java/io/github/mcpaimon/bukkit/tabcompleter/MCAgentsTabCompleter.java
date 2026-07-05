package io.github.mcpaimon.bukkit.tabcompleter;

import io.github.mcpaimon.api.model.AIModel;
import io.github.mcpaimon.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.bukkit.manager.PromptTestManager;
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

    private final MCAgentsCommand command;
    private final PromptTestManager promptManager;

    public MCAgentsTabCompleter(MCAgentsCommand command, PromptTestManager promptManager) {
        this.command = command;
        this.promptManager = promptManager;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, @NotNull String[] args) {
        List<String> rawCompletions = new ArrayList<>();
        
        if (args.length == 1) {
            rawCompletions.addAll(List.of("ask", "active", "token", "help"));
            if (sender instanceof Player) rawCompletions.add("chat");
            // OP-only sub-commands, resolved with a single permission lookup
            if (sender.isOp()) rawCompletions.addAll(List.of("prompt", "test", "reload"));
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("active") || args[0].equalsIgnoreCase("token")) {
                rawCompletions.add("set");
            } else if (args[0].equalsIgnoreCase("test") && sender.isOp()) {
                rawCompletions.addAll(promptManager.getPromptKeys());
            } else if (args[0].equalsIgnoreCase("prompt") && sender.isOp()) {
                rawCompletions.addAll(command.getProvider().getPromptIds());
            } else if (args[0].equalsIgnoreCase("reload") && sender.isOp()) {
                rawCompletions.add("test");
            }
        } else if (args.length == 3) {
            if ((args[0].equalsIgnoreCase("active") || args[0].equalsIgnoreCase("token")) && args[1].equalsIgnoreCase("set")) {
                // Suggest platform names
                command.getPlatformCache().forEach(p -> rawCompletions.add(p.displayName()));
            } else if (args[0].equalsIgnoreCase("reload") && args[1].equalsIgnoreCase("test") && sender.isOp()) {
                rawCompletions.add("prompts");
            }
        } else if (args.length == 4 && args[0].equalsIgnoreCase("active") && args[1].equalsIgnoreCase("set")) {
            // Suggest model names based on the selected platform
            String pName = args[2];
            command.getPlatformCache().stream().filter(p -> p.displayName().equalsIgnoreCase(pName)).findFirst().ifPresent(p -> {
                List<AIModel> models = command.getModelCache().get(p.id());
                if (models != null) {
                    models.forEach(m -> rawCompletions.add(m.modelId()));
                }
            });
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
}
