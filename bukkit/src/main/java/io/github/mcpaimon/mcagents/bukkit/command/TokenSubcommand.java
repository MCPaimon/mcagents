package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

/** {@code token set [provider]}: asks the sender for an API key, their own or that of the server. */
final class TokenSubcommand {

    /** The longest name of a provider. What is longer is a key typed in the wrong place. */
    private static final int MAX_NAME = 32;

    /** What an operator is told who chooses a key or a model of their own. */
    static final String OPERATOR_NOTE = " As an operator you use the key and the model of the server while it has a key.";

    private final KeyQuestion question;

    TokenSubcommand(KeyQuestion question) {
        this.question = question;
    }

    void run(CommandSender sender, ToolCaller caller, ToolCaller target, String[] args) {
        String command = target.equals(caller) ? "/agents token set" : "/agents server token set";
        if (args.length < 2 || !args[1].equalsIgnoreCase("set")) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: " + command + " [provider]");
        } else if (args.length > 3 || args.length == 3 && args[2].length() > MAX_NAME) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] The key was not saved. The server writes every command to its log,"
                    + " so delete that key at its provider, make a new one and type only " + command + ".");
        } else {
            String provider = args.length == 3 ? args[2] : "";
            this.question.ask(caller, target, provider).whenComplete((saved, error) -> sender.sendMessage(error != null
                    ? ChatColor.RED + "[MCAgents] Error: " + ErrorText.of(error)
                    : saved ? ChatColor.GREEN + "[MCAgents] The API key for " + KeyQuestion.nameOf(provider) + " has been saved."
                            + (target.isServer() ? " The server and its operators use it now." : ownKeyNote(sender))
                    : ChatColor.YELLOW + "[MCAgents] No key was changed."));
        }
    }

    private static String ownKeyNote(CommandSender sender) {
        return sender.isOp() ? OPERATOR_NOTE : "";
    }
}
