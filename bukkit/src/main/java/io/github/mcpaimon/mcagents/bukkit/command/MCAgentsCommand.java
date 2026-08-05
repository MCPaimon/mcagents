package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.bukkit.account.CallerIdentity;
import io.github.mcpaimon.mcagents.bukkit.command.utils.HandleModel;
import io.github.mcpaimon.mcagents.bukkit.command.utils.HandleToken;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Handles {@code /agents}, the whole command surface of MCAgents.
 *
 * <p>There are exactly two subcommands, and that is the point. MCAgents is the
 * provider the ecosystem is built on — AI connectivity, tool registration, and
 * prompt caching — so the only things a caller sets here are the two that decide
 * how their requests reach OpenRouter:</p>
 *
 * <ul>
 *   <li>{@code /agents token set <openrouter api key>} — the key they spend.</li>
 *   <li>{@code /agents model set <openrouter model>} — the model that answers.</li>
 * </ul>
 *
 * <p>Talking to the AI is not here and is not coming back: that belongs to the
 * plugin that owns the conversation, which is MCAgentsChat for chatting.</p>
 */
public class MCAgentsCommand implements CommandExecutor {

    /**
     * The main plugin instance for accessing server and data folder context.
     */
    private final Plugin plugin;

    /**
     * Provider responsible for accounts, models, and every AI query.
     */
    private final MCAgentsProvider provider;

    /**
     * A local memory cache of the models registered under OpenRouter.
     * Uses volatile and an immutable list for thread safety during async refreshes.
     */
    private volatile List<String> modelCache = List.of();

    /**
     * Constructs the executor and warms the model cache.
     *
     * @param plugin   The plugin instance, used for server and data folder context.
     * @param provider The provider every query goes through.
     */
    public MCAgentsCommand(Plugin plugin, MCAgentsProvider provider) {
        this.plugin = plugin;
        this.provider = provider;
        refreshCache();
    }

    /**
     * Refreshes the local cache of registered models from the database asynchronously.
     */
    public void refreshCache() {
        this.provider.getModels().thenAccept(models ->
                this.modelCache = models.stream().map(AIModel::modelId).toList()); // Thread-safe assignment
    }

    // Getters for utility classes to access dependencies

    /**
     * Gets the plugin instance.
     *
     * @return The plugin.
     */
    public Plugin getPlugin() { return plugin; }

    /**
     * Gets the provider every query goes through.
     *
     * @return The provider.
     */
    public MCAgentsProvider getProvider() { return provider; }

    /**
     * Gets the cached model ids, refreshed asynchronously by
     * {@link #refreshCache()}.
     *
     * @return An immutable snapshot of the registered OpenRouter models.
     */
    public List<String> getModelCache() { return modelCache; }

    /**
     * Reports whether a caller type runs as the server, and therefore spends
     * the configured server key rather than one it stored.
     *
     * @param callerType The caller type to test.
     * @return True when the type runs as the server.
     */
    public boolean isServerCaller(String callerType) {
        return MCAgentsProvider.CALLER_TYPE_SERVER.equalsIgnoreCase(callerType);
    }

    /** {@inheritDoc} */
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        // Both subcommands need the base node as well as their own, so one check
        // here covers the command and each branch only guards what it adds.
        if (!Permissions.check(sender, Permissions.COMMAND)) {
            return true;
        }

        CallerIdentity caller = CallerIdentity.of(sender);
        String type = caller.type();
        String uuid = caller.uuid();

        if (args.length == 0) {
            usage(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "token":
                if (Permissions.check(sender, Permissions.COMMAND_TOKEN)) {
                    HandleToken.invoke(this, sender, type, uuid, args);
                }
                break;
            case "model":
                if (Permissions.check(sender, Permissions.COMMAND_MODEL)) {
                    HandleModel.invoke(this, sender, type, uuid, args);
                }
                break;
            default:
                usage(sender);
                break;
        }

        return true;
    }

    /**
     * Shows the two subcommands, listing only the ones the sender may run so a
     * withheld command never appears as a dead end.
     *
     * @param sender The sender receiving the usage lines.
     */
    private static void usage(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "--- MCAgents ---");
        if (sender.hasPermission(Permissions.COMMAND_TOKEN)) {
            sender.sendMessage(ChatColor.WHITE + "/agents token set <openrouter api key> - Store your own OpenRouter API key");
        }
        if (sender.hasPermission(Permissions.COMMAND_MODEL)) {
            sender.sendMessage(ChatColor.WHITE + "/agents model set <openrouter model> - Choose the OpenRouter model that answers you");
        }
    }
}
