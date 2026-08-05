package io.github.mcpaimon.mcagents.bukkit;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

/**
 * Every permission node MCAgents declares, as reusable constants.
 *
 * <p>The nodes are declared once in {@code plugin.yml} and named once here, so
 * command code never spells a node out as a string literal and a renamed node
 * is a compile error rather than a silently open command. Each node is
 * {@value #PREFIX} followed by what it grants.</p>
 *
 * <p>Both subcommands default to {@code true}: setting a key and choosing a
 * model only ever affect the caller's own account, and a request costs the
 * caller's own key, so there is nothing to protect the server from.</p>
 */
public final class Permissions {

    /**
     * The prefix every MCAgents permission node carries.
     */
    public static final String PREFIX = "mcpaimon.mcagents.";

    /**
     * Grants use of the {@code /agents} command at all. Both subcommands require
     * this node as well as their own.
     */
    public static final String COMMAND = PREFIX + "command";

    /**
     * Grants {@code /agents token set}, storing the caller's own OpenRouter API key.
     */
    public static final String COMMAND_TOKEN = COMMAND + ".token";

    /**
     * Grants {@code /agents model set}, choosing the model the caller talks to.
     */
    public static final String COMMAND_MODEL = COMMAND + ".model";

    /**
     * Prevents instantiation: this class is a holder of permission node constants.
     */
    private Permissions() {
    }

    /**
     * Checks a sender against a node, telling them when they are refused.
     *
     * <p>Keeping the message here means every command refuses the same way,
     * and the caller reads as a plain guard clause.</p>
     *
     * @param sender     The sender running the command.
     * @param permission The node the command requires.
     * @return True when the sender holds the node, false when they were refused.
     */
    public static boolean check(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) {
            return true;
        }
        sender.sendMessage(ChatColor.RED + "[MCAgents] Error: You do not have permission to use this command ("
                + permission + ").");
        return false;
    }
}
