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
 * <p>The player subcommands default to {@code true}: setting a key and choosing
 * a model only ever affect the caller's own account, and a confirmed tool call
 * still needs the permission of the tool.</p>
 *
 * <p>The {@code admin} nodes default to {@code op}. They guard what the
 * built-in AI tools can do beyond the caller's own account: registering a model
 * for the whole server, and reading or changing another account's key. An
 * operator passes without them, so granting a node is how a server opens one
 * of those actions to a player who is not an operator.</p>
 */
public final class Permissions {

    /**
     * The prefix every MCAgents permission node carries.
     */
    public static final String PREFIX = "mcpaimon.mcagents.";

    /**
     * Grants use of the {@code /agents} command at all. Every subcommand requires
     * this node as well as their own.
     */
    public static final String COMMAND = PREFIX + "command";

    /**
     * Grants {@code /agents token set}, storing the caller's own API key.
     */
    public static final String COMMAND_TOKEN = COMMAND + ".token";

    /**
     * Grants {@code /agents model set}, choosing the model the caller talks to.
     */
    public static final String COMMAND_MODEL = COMMAND + ".model";

    /**
     * Sets the key and the model of the server, which its operators use.
     */
    public static final String COMMAND_SERVER = COMMAND + ".server";

    /**
     * Grants {@code /agents mode}, choosing how often the caller is asked before the AI uses a tool.
     */
    public static final String COMMAND_MODE = COMMAND + ".mode";

    /**
     * Grants {@code /agents slave} and {@code /agents set unlimit}, choosing how many slaves may work for the caller.
     */
    public static final String COMMAND_SLAVE = COMMAND + ".slave";

    /**
     * Grants {@code /agents iterations}, choosing how many rounds an agent of the caller may take.
     */
    public static final String COMMAND_ITERATIONS = COMMAND + ".iterations";

    /**
     * Frees a player from the guard prompt, as an operator is.
     */
    public static final String UNGUARDED = PREFIX + "unguarded";

    /**
     * Grants {@code /agents provider list}, showing the AI providers.
     */
    public static final String COMMAND_PROVIDER = COMMAND + ".provider";

    /**
     * Grants {@code /agents confirm} and {@code /agents deny}, answering a tool call the AI made for the caller.
     */
    public static final String COMMAND_CONFIRM = COMMAND + ".confirm";

    /**
     * Check for a newer version with {@code /agents version check}.
     */
    public static final String COMMAND_VERSION = COMMAND + ".version";

    /**
     * Parent of every administrative node. Granting it grants each child below.
     */
    public static final String ADMIN = PREFIX + "admin";

    /**
     * Grants {@code /agents model add} and {@code remove} and the tools {@code create_model} and
     * {@code delete_model}, changing the models every account on the server can select.
     */
    public static final String ADMIN_MODEL = ADMIN + ".model";

    /**
     * Grants {@code /agents provider add} and the {@code add_provider} tool, adding an AI provider keys are sent to.
     */
    public static final String ADMIN_PROVIDER = ADMIN + ".provider";

    /**
     * Grants the token tools ({@code get_token}, {@code set_token},
     * {@code change_token}, {@code delete_token}) on an account other than the
     * caller's own.
     */
    public static final String ADMIN_TOKEN = ADMIN + ".token";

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
