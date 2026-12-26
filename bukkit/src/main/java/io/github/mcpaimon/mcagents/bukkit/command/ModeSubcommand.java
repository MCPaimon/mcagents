package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.Arrays;
import java.util.List;

/** {@code /agents mode [mode]}: shows or chooses how often a player is asked before the AI uses a tool. */
final class ModeSubcommand {

    private final MCAgentsProvider provider;

    ModeSubcommand(MCAgentsProvider provider) {
        this.provider = provider;
    }

    /** {@return the names of the modes} */
    static List<String> modes() {
        return Arrays.stream(AgentMode.values()).map(AgentMode::key).toList();
    }

    void run(CommandSender sender, ToolCaller caller, String[] args) {
        if (caller.playerUuid().isEmpty()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Only a player has a mode. The console always uses "
                    + AgentMode.DEFAULT.key() + ".");
            return;
        }
        if (args.length < 2) {
            this.provider.mode(caller).whenComplete((mode, error) -> {
                if (error == null) {
                    sender.sendMessage(ChatColor.GREEN + "[MCAgents] Your mode is " + mode.key() + ". " + meaning(mode));
                } else {
                    sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Could not read your mode. " + ErrorText.of(error));
                }
            });
            return;
        }
        AgentMode mode = AgentMode.of(args[1]).orElse(null);
        if (mode == null) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents mode <" + String.join("|", modes()) + ">");
            return;
        }
        this.provider.selectMode(caller, mode).whenComplete((done, error) -> {
            if (error == null) {
                sender.sendMessage(ChatColor.GREEN + "[MCAgents] Your mode is now " + mode.key() + ". " + meaning(mode));
            } else {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Could not save your mode. " + ErrorText.of(error));
            }
        });
    }

    private static String meaning(AgentMode mode) {
        return switch (mode) {
            case AGENTIC -> "The AI uses every tool you may use without asking you, also dangerous ones.";
            case FILTER -> "The AI asks you before a dangerous tool.";
            case MANUAL -> "The AI asks you before every tool.";
        };
    }
}
