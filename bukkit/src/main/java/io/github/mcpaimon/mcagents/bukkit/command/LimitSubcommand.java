package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * {@code /agents slave} and {@code /agents iterations}, each with {@code set <number|unlimit>}: shows or
 * chooses a limit of the agents that work for a player.
 */
final class LimitSubcommand {

    /** What a player types for no limit. */
    static final String UNLIMIT = "unlimit";

    private final MCAgentsProvider provider;
    private final AgentLimit limit;

    LimitSubcommand(MCAgentsProvider provider, AgentLimit limit) {
        this.provider = provider;
        this.limit = limit;
    }

    /** {@return the numbers worth suggesting, and unlimit} */
    List<String> amounts() {
        List<String> amounts = new ArrayList<>(IntStream.rangeClosed(this.limit.least(), Math.min(10, this.limit.most()))
                .mapToObj(String::valueOf).toList());
        amounts.add(UNLIMIT);
        return amounts;
    }

    void run(CommandSender sender, ToolCaller caller, String[] args) {
        if (caller.playerUuid().isEmpty()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Only a player has this limit. The console has no slaves and uses "
                    + "max_workflow_iterations of the settings.");
        } else if (args.length < 2) {
            show(sender, caller);
        } else if (args.length == 3 && args[1].equalsIgnoreCase("set")) {
            set(sender, caller, args[2]);
        } else {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: " + usage());
        }
    }

    /** Chooses the limit for a player; anything that is no number the limit allows is refused. */
    void set(CommandSender sender, ToolCaller caller, String written) {
        int amount = amount(written);
        if (!this.limit.allows(amount)) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: " + usage());
            return;
        }
        this.provider.selectLimit(caller, this.limit, amount).whenComplete((done, error) -> {
            if (error != null) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Could not save it. " + ErrorText.of(error));
                return;
            }
            sender.sendMessage(ChatColor.GREEN + "[MCAgents] " + meaning(amount));
            if (amount == AgentLimit.UNLIMITED) {
                warning().forEach(line -> sender.sendMessage(ChatColor.RED + "[MCAgents] " + line));
            }
        });
    }

    private void show(CommandSender sender, ToolCaller caller) {
        this.provider.limits(caller).whenComplete((limits, error) -> sender.sendMessage(error == null
                ? ChatColor.GREEN + "[MCAgents] " + meaning(limits.get(this.limit))
                : ChatColor.RED + "[MCAgents] Error: Could not read it. " + ErrorText.of(error)));
    }

    /** {@return the amount somebody wrote, -1 when it is none} */
    static int amount(String written) {
        if (written.equalsIgnoreCase(UNLIMIT)) {
            return AgentLimit.UNLIMITED;
        }
        try {
            return Integer.parseInt(written);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private String usage() {
        return "/agents " + command() + " set <" + this.limit.least() + "-" + this.limit.most() + "|" + UNLIMIT + ">";
    }

    private String command() {
        return this.limit == AgentLimit.SLAVES ? "slave" : this.limit.name().toLowerCase(Locale.ROOT);
    }

    private String meaning(int amount) {
        String number = amount == AgentLimit.UNLIMITED ? "any number of" : "up to " + amount;
        return switch (this.limit) {
            case SLAVES -> amount == 0 ? "You have 0 slaves: the master does the work itself."
                    : "Your master uses " + number + " slaves at the same time, only as many as the task needs.";
            case ITERATIONS -> "Each agent takes " + number + " rounds for a message. It stops earlier when it is done.";
        };
    }

    private List<String> warning() {
        return switch (this.limit) {
            case SLAVES -> List.of("Warning: this can be dangerous. A task that needs many agents can use up all your tokens.",
                    "Go back with /agents slave set 0.");
            case ITERATIONS -> List.of("Warning: this can be dangerous. A task that never ends can use up all your tokens.",
                    "Go back with /agents iterations set 5.");
        };
    }
}
