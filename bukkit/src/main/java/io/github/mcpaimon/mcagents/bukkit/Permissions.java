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
 * <p>Everyday player commands default to {@code true} — talking to the AI costs
 * the player's own token, so there is nothing to protect the server from — while
 * the commands that spend a shared token or write to disk default to
 * {@code op}.</p>
 */
public final class Permissions {

    /**
     * The prefix every MCAgents permission node carries.
     */
    public static final String PREFIX = "mcpaimon.mcagents.";

    /**
     * Grants use of the {@code /ai} command at all. Every subcommand requires
     * this node as well as its own.
     */
    public static final String COMMAND = PREFIX + "command";

    /**
     * Grants {@code /ai help}.
     */
    public static final String COMMAND_HELP = COMMAND + ".help";

    /**
     * Grants {@code /ai ask}, the stateless ask mode.
     */
    public static final String COMMAND_ASK = COMMAND + ".ask";

    /**
     * Grants {@code /ai chat}, the continued chat mode.
     */
    public static final String COMMAND_CHAT = COMMAND + ".chat";

    /**
     * Grants {@code /ai prompt}, running a saved prompt.
     */
    public static final String COMMAND_PROMPT = COMMAND + ".prompt";

    /**
     * Grants {@code /ai active set}, choosing the model to talk to.
     */
    public static final String COMMAND_ACTIVE = COMMAND + ".active";

    /**
     * Grants {@code /ai token set}, storing the caller's own OpenRouter token.
     */
    public static final String COMMAND_TOKEN = COMMAND + ".token";

    /**
     * Grants {@code /ai reload}, rereading the prompt registry from disk.
     */
    public static final String COMMAND_RELOAD = COMMAND + ".reload";

    /**
     * Grants {@code /ai tester}, which spends the tester token and writes
     * report files.
     */
    public static final String COMMAND_TESTER = COMMAND + ".tester";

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
