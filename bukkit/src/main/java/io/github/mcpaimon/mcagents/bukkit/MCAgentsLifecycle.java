package io.github.mcpaimon.mcagents.bukkit;

import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.bukkit.agent.AgentCommands;
import io.github.mcengine.mclibs.bukkit.agent.AgentServices;
import io.github.mcengine.mclibs.bukkit.settings.PluginSettings;
import io.github.mcengine.mclibs.bukkit.version.PluginVersions;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.bukkit.command.AgentsCommand;
import io.github.mcpaimon.mcagents.bukkit.command.ConfirmationMessage;
import io.github.mcpaimon.mcagents.bukkit.command.KeyQuestion;
import io.github.mcpaimon.mcagents.bukkit.config.DatabaseOptions;
import io.github.mcpaimon.mcagents.bukkit.config.ModalityFiles;
import io.github.mcpaimon.mcagents.bukkit.config.ProviderConfig;
import io.github.mcpaimon.mcagents.bukkit.config.TokenSecret;
import io.github.mcpaimon.mcagents.bukkit.storage.CategoryFile;
import io.github.mcpaimon.mcagents.bukkit.storage.PromptFile;
import io.github.mcpaimon.mcagents.bukkit.tools.BuiltInTools;
import io.github.mcpaimon.mcagents.bukkit.tools.BukkitToolAccess;
import io.github.mcpaimon.mcagents.bukkit.tools.script.ScriptFolder;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProviderFactory;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.nio.file.Path;
import java.util.Collection;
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
        PluginSettings saved = PluginSettings.load(plugin);

        Path folder = plugin.getDataFolder().toPath();
        CategoryFile categoryFile = new CategoryFile(folder, plugin.getLogger());
        CategoryRegistry categories = new CategoryRegistry(plugin.getLogger(), categoryFile::save);
        categoryFile.load().forEach(categories::load);
        BukkitToolAccess access = new BukkitToolAccess();
        ToolRegistry tools = new ToolRegistry(plugin.getLogger(), access, access::declare,
                new ToolConfirmations(new ConfirmationMessage()));

        PromptFile promptFile = new PromptFile(folder, plugin.getLogger());
        PromptRegistry serverPrompts = new PromptRegistry(plugin.getLogger(), promptFile::load, promptFile::save);
        ProviderSettings settings = ProviderConfig.read(plugin.getConfig());

        try {
            this.provider = connect(saved, settings, tools, categories, serverPrompts);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().severe("The database settings are not valid: " + e.getMessage());
            plugin.getServer().getPluginManager().disablePlugin(plugin);
            return;
        }
        registerModels(settings);
        KeyQuestion question = new KeyQuestion(this.provider, saved::set);
        plugin.getCommand("agents").setExecutor(new AgentsCommand(this.provider, question));
        PluginVersions.enable(plugin, "agents", Permissions.COMMAND_VERSION);

        serverPrompts.reload();
        plugin.getServer().getServicesManager().register(AgentService.class, this.provider, plugin, ServicePriority.Normal);
        plugin.getServer().getServicesManager().register(MCAgentsProvider.class, this.provider, plugin, ServicePriority.Normal);
        // After the service: these go through it, so the AI of /agents ask and chat gets them.
        List<AgentTool> own = BuiltInTools.create(this.provider, question);
        new ScriptFolder(new File(plugin.getDataFolder(), "tools"), plugin.getLogger()).registerInto(own::add);
        AgentServices.register(plugin, own);
        AgentCommands.enable(plugin, "agents", Permissions.COMMAND);
        plugin.getLogger().info("MCAgents Plugin has been successfully enabled!");
    }

    private MCAgentsProvider connect(PluginSettings saved, ProviderSettings settings, ToolRegistry tools,
                                     CategoryRegistry categories, PromptRegistry serverPrompts) {
        if (settings.serverKey().isBlank()) {
            plugin.getLogger().warning("No usable 'agents.token' is set. "
                    + "Anything running as the server (console, admin actions) cannot reach the AI until one is.");
        }
        String type = plugin.getConfig().getString("database.type", "sqlite");
        plugin.getLogger().info("Using " + type + " storage...");
        return MCAgentsProviderFactory.create(type, DatabaseOptions.read(plugin.getConfig(), type, plugin.getDataFolder()),
                TokenSecret.resolve(plugin.getConfig().getString("token.secret"), saved),
                settings, tools, categories, serverPrompts, plugin.getLogger());
    }

    /** Stores the models the owner named, so accounts can choose them from the first moment. */
    private void registerModels(ProviderSettings settings) {
        try {
            List<String> existing = this.provider.models().join();
            Stream.concat(settings.models().values().stream(),
                            ModalityFiles.load(plugin.getDataFolder().toPath(), plugin.getLogger()).values().stream().flatMap(Collection::stream))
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
