package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/** {@code model set <model>} chooses the model that answers the sender or the server, and {@code add} and {@code remove} change the list. */
final class ModelSubcommand {

    private final MCAgentsProvider provider;
    private volatile List<String> models = List.of();

    ModelSubcommand(MCAgentsProvider provider) {
        this.provider = provider;
        refresh();
    }

    /** {@return the registered models as last read, so completing never waits for the database} */
    List<String> models() {
        return this.models;
    }

    void run(CommandSender sender, ToolCaller caller, String[] args) {
        if (args.length == 3 && args[1].equalsIgnoreCase("add")) {
            if (Permissions.check(sender, Permissions.ADMIN_MODEL)) {
                add(sender, args[2]);
            }
            return;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("remove")) {
            if (Permissions.check(sender, Permissions.ADMIN_MODEL)) {
                remove(sender, args[2]);
            }
            return;
        }
        if (args.length < 3 || !args[1].equalsIgnoreCase("set")) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents " + (caller.isServer() ? "server " : "")
                    + "model " + (sender.hasPermission(Permissions.ADMIN_MODEL) ? "<set|add|remove>" : "set") + " <model>");
            listModels(sender);
            return;
        }
        String model = registered(args[2]);
        if (model == null) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Model '" + args[2] + "' is not registered.");
            listModels(sender);
            return;
        }
        this.provider.selectModel(caller, model).whenComplete((selected, error) -> {
            if (error == null) {
                sender.sendMessage(ChatColor.GREEN + "[MCAgents] Active model successfully set to: " + model + "."
                        + (caller.isServer() ? " The server and its operators use it now." : sender.isOp() ? TokenSubcommand.OPERATOR_NOTE : ""));
                warnWithoutKey(sender, caller);
                refresh();
            } else {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Failed to set the model. " + ErrorText.of(error));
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

    private void add(CommandSender sender, String model) {
        this.provider.addModel(model).whenComplete((added, error) -> {
            if (error == null) {
                sender.sendMessage(ChatColor.GREEN + "[MCAgents] Model registered: " + model);
                refresh();
            } else {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Could not register the model. " + ErrorText.of(error));
            }
        });
    }

    private void remove(CommandSender sender, String typed) {
        String model = registered(typed);
        if (model == null) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Model '" + typed + "' is not registered.");
            listModels(sender);
            return;
        }
        this.provider.removeModel(model).whenComplete((removed, error) -> {
            if (error != null) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: Could not remove the model. " + ErrorText.of(error));
            } else if (!removed) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] " + model + " stays, because saved conversations were held with it.");
            } else {
                sender.sendMessage(ChatColor.GREEN + "[MCAgents] Model removed: " + model);
                refresh();
            }
        });
    }

    /** The database only knows the model as it was registered, whatever case was typed. */
    private String registered(String typed) {
        return this.models.stream().filter(typed::equalsIgnoreCase).findFirst().orElse(null);
    }

    private void listModels(CommandSender sender) {
        if (!this.models.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "[MCAgents] Available models: " + String.join(", ", this.models));
        }
    }

    private void refresh() {
        this.provider.models().thenAccept(read -> this.models = read);
    }
}
