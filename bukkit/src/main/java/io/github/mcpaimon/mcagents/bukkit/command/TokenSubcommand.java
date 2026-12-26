package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

/** {@code /agents token set [provider]}: asks the sender for an API key of their own, which is the key of the server for the console. */
final class TokenSubcommand {

    /** The longest name of a provider. What is longer is a key typed in the wrong place. */
    private static final int MAX_NAME = 32;

    private final KeyQuestion question;

    TokenSubcommand(KeyQuestion question) {
        this.question = question;
    }

    void run(CommandSender sender, ToolCaller caller, String[] args) {
        if (args.length < 2 || !args[1].equalsIgnoreCase("set")) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents token set [provider]");
        } else if (args.length > 3 || args.length == 3 && args[2].length() > MAX_NAME) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] The key was not saved. The server writes every command to its log,"
                    + " so delete that key at its provider, make a new one and type only /agents token set.");
        } else {
            String provider = args.length == 3 ? args[2] : "";
            this.question.ask(caller, caller, provider).whenComplete((saved, error) -> sender.sendMessage(error != null
                    ? ChatColor.RED + "[MCAgents] Error: " + ErrorText.of(error)
                    : saved ? ChatColor.GREEN + "[MCAgents] The API key for " + KeyQuestion.nameOf(provider) + " has been saved."
                            + (KeyQuestion.isServerSetting(caller, provider) ? " Restart the server to use it." : "")
                    : ChatColor.YELLOW + "[MCAgents] No key was changed."));
        }
    }
}
