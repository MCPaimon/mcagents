package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.common.OpenRouterPlatform;
import io.github.mcpaimon.mcagents.common.account.AccountStore;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/** {@code /agents model set <model>}: chooses the model that answers the sender. */
final class ModelSubcommand {

    private final AccountStore accounts;
    private final OpenRouterPlatform platform;
    private volatile List<String> models = List.of();

    ModelSubcommand(AccountStore accounts, OpenRouterPlatform platform) {
        this.accounts = accounts;
        this.platform = platform;
        refresh();
    }

    /** {@return the registered models as last read, so completing never waits for the database} */
    List<String> models() {
        return this.models;
    }

    void run(CommandSender sender, ToolCaller caller, String[] args) {
        if (args.length < 3 || !args[1].equalsIgnoreCase("set")) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents model set <openrouter model>");
            listModels(sender);
            return;
        }
        // The database only knows the model as it was registered, whatever case was typed.
        String model = this.models.stream().filter(args[2]::equalsIgnoreCase).findFirst().orElse(null);
        if (model == null) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Model '" + args[2] + "' is not registered.");
            listModels(sender);
            return;
        }
        this.accounts.selectModel(caller, model).whenComplete((selected, error) -> {
            if (error == null) {
                sender.sendMessage(ChatColor.GREEN + "[MCAgents] Active OpenRouter model successfully set to: " + model);
                refresh();
            } else {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Failed to set the model. " + ErrorText.of(error));
            }
        });
    }

    private void listModels(CommandSender sender) {
        if (!this.models.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "[MCAgents] Available models: " + String.join(", ", this.models));
        }
    }

    private void refresh() {
        this.platform.models().thenAccept(read -> this.models = read);
    }
}
