package io.github.mcpaimon.mcagents.bukkit;

import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.bukkit.command.AgentsCommand;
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
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

/** Starts MCAgents, and offers the {@link MCAgentsProvider} to other plugins, also as the {@link AgentService}. */
public final class MCAgentsPlugin extends JavaPlugin {

    private MCAgentsProvider provider;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!getConfig().getBoolean("enable", false)) {
            getLogger().warning("Plugin is set to 'enable: false' in config.yml. Shutting down MCAgents...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        Path folder = getDataFolder().toPath();
        CategoryFile categoryFile = new CategoryFile(folder, getLogger());
        CategoryRegistry categories = new CategoryRegistry(getLogger(), categoryFile::save);
        categoryFile.load().forEach(categories::load);
        BukkitToolAccess access = new BukkitToolAccess();
        ToolRegistry tools = new ToolRegistry(getLogger(), access, access::declare);

        PromptFile promptFile = new PromptFile(folder, getLogger());
        PromptRegistry serverPrompts = new PromptRegistry(getLogger(), promptFile::load, promptFile::save);
        ProviderSettings settings = ProviderConfig.read(getConfig());

        try {
            this.provider = connect(settings, tools, categories, serverPrompts);
        } catch (IllegalArgumentException e) {
            getLogger().severe("The database settings in config.yml are not valid: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        } catch (UncheckedIOException e) {
            getLogger().severe("Stored API keys cannot be protected. " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        registerModels(settings);
        getCommand("agents").setExecutor(new AgentsCommand(this.provider));

        serverPrompts.reload();
        BuiltInTools.register(this.provider);
        new ScriptFolder(new File(getDataFolder(), "tools"), getLogger()).registerInto(this.provider::registerTool);

        getServer().getServicesManager().register(AgentService.class, this.provider, this, ServicePriority.Normal);
        getServer().getServicesManager().register(MCAgentsProvider.class, this.provider, this, ServicePriority.Normal);
        getLogger().info("MCAgents Plugin has been successfully enabled!");
    }

    private MCAgentsProvider connect(ProviderSettings settings, ToolRegistry tools, CategoryRegistry categories,
                                     PromptRegistry serverPrompts) {
        if (settings.serverKey().isBlank()) {
            getLogger().warning("No 'agents.token' is set in config.yml. "
                    + "Anything running as the server (console, admin actions) cannot reach the AI until one is.");
        }
        String type = getConfig().getString("database.type", "sqlite");
        getLogger().info("Using " + type + " storage...");
        return MCAgentsProviderFactory.create(type, DatabaseOptions.read(getConfig(), type, getDataFolder()),
                TokenSecret.resolve(getConfig().getString("token.secret"), getDataFolder().toPath(), getLogger()),
                settings, tools, categories, serverPrompts, getLogger());
    }

    /** Stores the models the owner named, so accounts can choose them from the first moment. */
    private void registerModels(ProviderSettings settings) {
        try {
            List<String> existing = this.provider.models().join();
            Stream.concat(settings.models().values().stream(),
                            ModalityFiles.load(getDataFolder().toPath(), getLogger()).values().stream().flatMap(Collection::stream))
                    .distinct().filter(model -> existing.stream().noneMatch(model::equalsIgnoreCase))
                    .forEach(model -> {
                        this.provider.addModel(model).join();
                        getLogger().info("Auto-registered OpenRouter model: " + model);
                    });
        } catch (RuntimeException e) {
            getLogger().severe("Could not register the configured models: " + ErrorText.of(e));
        }
    }

    @Override
    public void onDisable() {
        if (this.provider != null) {
            getServer().getServicesManager().unregisterAll(this);
            this.provider.close().join();
        }
        getLogger().info("MCAgents Plugin has been disabled!");
    }
}
