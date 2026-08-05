package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.mcagents.bukkit.util.AIErrors;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * Handles {@code /agents model set <openrouter model>}, selecting the model the
 * caller talks to.
 *
 * <p>OpenRouter is the only platform MCAgents talks to, so a session is
 * described by its model alone. Without a selection a caller runs on the first
 * model listed under {@code openrouter.models}, which is why this command is
 * optional rather than a prerequisite.</p>
 *
 * <p>Called with no model, it lists what the server offers.</p>
 */
public final class HandleModel {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleModel() {
    }

    /**
     * Selects the caller's active OpenRouter model.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param type    The caller type.
     * @param uuid    The unique identifier of the caller.
     * @param args    The command arguments; {@code args[2]}, when present, is the model.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        List<String> models = command.getModelCache();

        if (args.length < 3 || !args[1].equalsIgnoreCase("set")) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents model set <openrouter model>");
            if (!models.isEmpty()) {
                sender.sendMessage(ChatColor.GRAY + "[MCAgents] Available models: " + String.join(", ", models));
            }
            return;
        }

        String modelId = args[2];
        if (models.stream().noneMatch(m -> m.equalsIgnoreCase(modelId))) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Model '" + modelId + "' is not registered.");
            if (!models.isEmpty()) {
                sender.sendMessage(ChatColor.GRAY + "[MCAgents] Available models: " + String.join(", ", models));
            }
            return;
        }

        command.getProvider().setActiveSession(type, uuid, modelId).thenRun(() -> {
            sender.sendMessage(ChatColor.GREEN + "[MCAgents] Active OpenRouter model successfully set to: " + modelId);
            command.refreshCache();
        }).exceptionally(throwable -> {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Failed to set the model. " + AIErrors.rootMessage(throwable));
            return null;
        });
    }
}
