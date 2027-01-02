package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/** {@code model set <model>} chooses the text model that answers the sender or the server. */
final class ModelSubcommand {

    private final MCAgentsProvider provider;
    private volatile List<String> models = List.of();

    ModelSubcommand(MCAgentsProvider provider) {
        this.provider = provider;
        refresh();
    }

    /** {@return the models to suggest as last read, so completing never waits for the database} */
    List<String> models() {
        return this.models;
    }

    void run(CommandSender sender, ToolCaller caller, String[] args) {
        if (args.length < 3 || !args[1].equalsIgnoreCase("set")) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents " + (caller.isServer() ? "server " : "")
                    + "model set <model>, such as openrouter/free or <provider>:<model>");
            listModels(sender);
            return;
        }
        sender.sendMessage(ChatColor.GRAY + "[MCAgents] Checking the model...");
        this.provider.selectModel(caller, args[2]).whenComplete((model, error) -> {
            if (error == null) {
                sender.sendMessage(ChatColor.GREEN + "[MCAgents] Active model successfully set to: " + model + "."
                        + (caller.isServer() ? " The server and its operators use it now." : sender.isOp() ? TokenSubcommand.OPERATOR_NOTE : ""));
                warnWithoutKey(sender, caller);
                refresh();
            } else {
                sender.sendMessage(ChatColor.RED + "[MCAgents] The model stays as it was. " + ErrorText.of(error));
            }
        });
    }

    private void warnWithoutKey(CommandSender sender, ToolCaller caller) {
        this.provider.resolveCredential(caller).thenAccept(credential -> {
            if (credential.isPresent() && !credential.get().hasKey()) {
                sender.sendMessage(ChatColor.YELLOW + "[MCAgents] There is no API key for this model yet. Type "
                        + (caller.isServer() ? "/agents server token set" : "/agents token set") + ", with the name of the provider"
                        + " when it is not OpenRouter.");
            }
        });
    }

    private void listModels(CommandSender sender) {
        if (!this.models.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "[MCAgents] Some models: " + String.join(", ", this.models));
        }
    }

    private void refresh() {
        this.provider.models().thenAccept(read -> this.models = read);
    }
}
