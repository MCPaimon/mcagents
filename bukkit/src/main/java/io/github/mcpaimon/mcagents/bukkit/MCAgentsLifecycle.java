package io.github.mcpaimon.mcagents.bukkit;

import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.api.disk.DiskAccess;
import io.github.mcengine.mclibs.bukkit.agent.AgentsConfig;
import io.github.mcengine.mclibs.bukkit.agent.AgentCommands;
import io.github.mcengine.mclibs.bukkit.agent.AgentServices;
import io.github.mcengine.mclibs.bukkit.log.PluginLogs;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformSchedulers;
import io.github.mcengine.mclibs.bukkit.settings.PluginSettings;
import io.github.mcengine.mclibs.bukkit.version.PluginVersions;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.bukkit.command.AgentsCommand;
import io.github.mcpaimon.mcagents.bukkit.command.ConfirmationMessage;
import io.github.mcpaimon.mcagents.bukkit.command.KeyQuestion;
import io.github.mcpaimon.mcagents.bukkit.config.DatabaseOptions;
import io.github.mcpaimon.mcagents.bukkit.config.ProviderConfig;
import io.github.mcpaimon.mcagents.bukkit.config.TokenSecret;
import io.github.mcpaimon.mcagents.bukkit.disk.PluginDiskAccess;
import io.github.mcpaimon.mcagents.bukkit.guard.PlayerGuard;
import io.github.mcpaimon.mcagents.bukkit.guard.ServerOperators;
import io.github.mcpaimon.mcagents.bukkit.storage.CategorySettings;
import io.github.mcpaimon.mcagents.bukkit.storage.PromptSettings;
import io.github.mcpaimon.mcagents.bukkit.tools.BuiltInTools;
import io.github.mcpaimon.mcagents.bukkit.tools.BukkitToolAccess;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProviderFactory;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/** Starts MCAgents, and offers the {@link MCAgentsProvider} to other plugins, also as the {@link AgentService}. */
final class MCAgentsLifecycle {

    /** How long the server waits for the storage when it stops. */
    private static final int CLOSE_SECONDS = 10;

    private final JavaPlugin plugin;

    private MCAgentsProvider provider;

    /**
     * @param plugin The plugin this starts and stops.
     */
    MCAgentsLifecycle(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Starts the plugin. */
    void start() {
        PluginSettings saved = PluginSettings.load(plugin, DefaultSettings.YAML);

        CategorySettings categorySettings = new CategorySettings(plugin.getConfig(), saved::change, plugin.getLogger());
        CategoryRegistry categories = new CategoryRegistry(plugin.getLogger(), categorySettings::save);
        categorySettings.load().forEach(categories::load);
        BukkitToolAccess access = new BukkitToolAccess();
        ToolRegistry tools = new ToolRegistry(plugin.getLogger(), access, access::declare,
                new ToolConfirmations(new ConfirmationMessage(), PluginLogs.of(plugin)));

        PromptSettings promptSettings = new PromptSettings(() -> {
            PluginSettings.load(plugin, DefaultSettings.YAML);
            return plugin.getConfig();
        }, saved::change, plugin.getLogger());
        PromptRegistry serverPrompts = new PromptRegistry(plugin.getLogger(), promptSettings::load, promptSettings::save,
                promptSettings::delete);
        ProviderSettings settings = ProviderConfig.read(plugin.getConfig(), AgentsConfig.shared());

        try {
            this.provider = connect(saved, settings, tools, categories, serverPrompts);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().severe("The database settings are not valid: " + e.getMessage());
            plugin.getServer().getPluginManager().disablePlugin(plugin);
            return;
        }
        if (this.provider.token().isBlank()) {
            plugin.getLogger().info("The server has no API key for OpenRouter. An operator sets one with /agents server token set.");
        }
        registerModels(settings);
        KeyQuestion question = new KeyQuestion(this.provider);
        new AgentsCommand(this.provider, question).register(plugin.getCommand("agents"));
        PluginVersions.enable(plugin, "agents", Permissions.COMMAND_VERSION);

        serverPrompts.reload();
        plugin.getServer().getServicesManager().register(AgentService.class, this.provider, plugin, ServicePriority.Normal);
        plugin.getServer().getServicesManager().register(MCAgentsProvider.class, this.provider, plugin, ServicePriority.Normal);
        plugin.getServer().getServicesManager().register(DiskAccess.class, new PluginDiskAccess(), plugin, ServicePriority.Normal);
        // After the service: these go through it, so the AI of /agents ask and chat gets them.
        AgentServices.register(plugin, BuiltInTools.create(this.provider, question,
                PlatformSchedulers.create(plugin)::runGlobal));
        AgentCommands.enable(plugin, "agents", Permissions.COMMAND);
        PluginLogs.enable(plugin, "agents", Permissions.COMMAND);
        plugin.getLogger().info("MCAgents Plugin has been successfully enabled!");
    }

    private MCAgentsProvider connect(PluginSettings saved, ProviderSettings settings, ToolRegistry tools,
                                     CategoryRegistry categories, PromptRegistry serverPrompts) {
        String type = plugin.getConfig().getString("database.type", "sqlite");
        plugin.getLogger().info("Using " + type + " storage...");
        return MCAgentsProviderFactory.create(type, DatabaseOptions.read(plugin.getConfig(), type, plugin.getDataFolder()),
                TokenSecret.resolve(plugin.getConfig().getString("token.secret"), saved),
                settings, tools, categories, serverPrompts, new PlayerGuard(plugin.getConfig().getString("guard.prompt", "")),
                new ServerOperators(), plugin.getLogger(), PluginLogs.of(plugin));
    }

    /** Stores the models the owner named, so accounts can choose them from the first moment. */
    private void registerModels(ProviderSettings settings) {
        try {
            List<String> existing = this.provider.models().join();
            Stream.concat(settings.models().values().stream(), ProviderConfig.alternatives(plugin.getConfig()).stream())
                    .distinct().filter(model -> existing.stream().noneMatch(model::equalsIgnoreCase))
                    .forEach(model -> {
                        this.provider.addModel(model).join();
                        plugin.getLogger().info("Registered AI model: " + model);
                    });
        } catch (RuntimeException e) {
            plugin.getLogger().severe("Could not register the configured models: " + ErrorText.of(e));
        }
    }

    /** Stops the plugin, also after a refused or failed start. */
    void stop() {
        if (this.provider != null) {
            plugin.getServer().getServicesManager().unregisterAll(plugin);
            try {
                this.provider.close().orTimeout(CLOSE_SECONDS, TimeUnit.SECONDS).join();
            } catch (RuntimeException e) {
                plugin.getLogger().warning("The storage did not close in time: " + ErrorText.of(e));
            }
        }
        plugin.getLogger().info("MCAgents Plugin has been disabled!");
    }
}
