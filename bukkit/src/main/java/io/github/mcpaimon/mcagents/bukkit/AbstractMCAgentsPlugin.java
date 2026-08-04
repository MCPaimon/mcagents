package io.github.mcpaimon.mcagents.bukkit;

import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Shared bootstrap for every platform plugin entry point.
 *
 * <p>The enable and disable lifecycle is identical on SpigotMC, PaperMC, and
 * Folia: read the configuration, bring storage up through
 * {@link MCAgentsProvider}, register the OpenRouter models the configuration
 * names, configure the console account, and wire the core features. All of that
 * lives here.</p>
 *
 * <p>What genuinely differs between platforms is how work is scheduled off the
 * main thread. That is gathered behind {@link PlatformSupport}, so a subclass
 * supplies one object and inherits everything else, and this module stays on
 * the pure Bukkit API without naming a Paper or Folia type.</p>
 *
 * <p>Because the platform difference is one object rather than three
 * overridden methods, it can be chosen at runtime as easily as at compile time.
 * That is what lets the universal engine jar detect the running server and
 * install the matching support, reusing this bootstrap unchanged.</p>
 */
public abstract class AbstractMCAgentsPlugin extends JavaPlugin {

    /**
     * The UUID the console's account and active session are stored under. The
     * console is not a player, so it needs a fixed identifier of its own.
     */
    private static final String CONSOLE_UUID = "00000000-0000-0000-0000-000000000000";

    /**
     * The provider every AI workflow and query goes through; null until
     * {@link #onEnable()} has built it, and after a failed enable.
     */
    private MCAgentsProvider provider;

    /**
     * The platform's scheduling support, resolved once during enable; null when
     * the plugin never enabled.
     */
    private PlatformSupport platformSupport;

    /**
     * The accounts currently in an AI chat session, shared with the command
     * that toggles them and the listener that reads them.
     *
     * <p>Concurrent because chat events are delivered asynchronously: the
     * listener reads this set off the main thread while the command mutates it
     * on the main thread.</p>
     */
    private final Set<UUID> aiChatSessions = ConcurrentHashMap.newKeySet();

    /**
     * Constructs the shared bootstrap.
     *
     * <p>Called implicitly by a platform entry point extending this class;
     * Bukkit constructs the plugin itself, so nothing else instantiates it.</p>
     */
    protected AbstractMCAgentsPlugin() {
    }

    /**
     * Supplies the support object for the platform this plugin runs on.
     *
     * <p>Called once during {@link #onEnable()}. A per-platform plugin returns
     * its own implementation; the universal engine jar detects the running
     * server and returns the matching one.</p>
     *
     * @return The platform's support object.
     */
    protected abstract PlatformSupport createPlatformSupport();

    /**
     * Gets the provider that serves as the central API for AI workflows and
     * queries.
     *
     * @return The active provider, or null when the plugin failed to enable.
     */
    public MCAgentsProvider getProvider() {
        return this.provider;
    }

    /**
     * Gets the accounts currently in an AI chat session.
     *
     * @return The live set of session ids; it is mutated as sessions start and end.
     */
    public Set<UUID> getAiChatSessions() {
        return this.aiChatSessions;
    }

    /**
     * Gets an executor that runs work off the main thread correctly on this
     * server.
     *
     * <p>The plugin's own persistence and AI calls do not need it — those run on
     * {@link java.util.concurrent.CompletableFuture} and its threads. Use this
     * for work that has to be handed back to the server, so the same call is
     * right on Folia, where the Bukkit scheduler does not exist, as on
     * SpigotMC.</p>
     *
     * @return The platform's asynchronous executor.
     * @throws IllegalStateException When the plugin has not enabled yet.
     */
    public Executor getAsyncExecutor() {
        if (this.platformSupport == null) {
            throw new IllegalStateException("The plugin has not enabled yet; no platform support is installed.");
        }
        return this.platformSupport.createAsyncExecutor(this);
    }

    /**
     * Boots the plugin: brings storage up through the provider, applies the
     * configured OpenRouter models and console account, and registers the core
     * features.
     */
    @Override
    public void onEnable() {
        Logger logger = getLogger();

        saveDefaultConfig();
        if (!getConfig().getBoolean("enable", false)) {
            logger.warning("Plugin is set to 'enable: false' in config.yml. Shutting down MCAgents...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.platformSupport = createPlatformSupport();
        this.provider = createProvider();
        registerConfiguredModels();
        registerConsoleAccount();

        // Built-in core features: the /ai command, chat listener, categories, and tools.
        MCAgentsCore.register(this, this.provider, this.aiChatSessions);

        logger.info("MCAgents Plugin has been successfully enabled!");
    }

    /**
     * Shuts the plugin down, closing storage.
     */
    @Override
    public void onDisable() {
        if (this.provider != null) {
            this.provider.shutdown().join();
        }
        getLogger().info("MCAgents Plugin has been disabled!");
    }

    /**
     * Builds the provider around the backend named by {@code database.type}.
     *
     * <p>The connection settings are read straight from that type's own
     * configuration section, so a new backend needs no change here. The SQLite
     * file is the one setting resolved on this side: it is a name relative to
     * the plugin's data folder, which only the platform layer knows.</p>
     *
     * @return The provider, ready for use.
     */
    private MCAgentsProvider createProvider() {
        String type = getConfig().getString("database.type", "sqlite");
        Map<String, Object> options = readDatabaseOptions(type);
        getLogger().info("Using " + type + " storage...");

        return MCAgentsProvider.create(
                type,
                options,
                getConfig().getString("token.secret", "secretkey"),
                getConfig().getInt("max_workflow_iterations", 5),
                getLogger());
    }

    /**
     * Reads the connection settings of one database type from
     * {@code database.<type>}.
     *
     * @param type The configured database type.
     * @return The settings of that section, empty when the section is absent.
     */
    private Map<String, Object> readDatabaseOptions(String type) {
        Map<String, Object> options = new HashMap<>();
        ConfigurationSection section = getConfig().getConfigurationSection("database." + type);
        if (section != null) {
            options.putAll(section.getValues(false));
        }

        // SQLite stores a file name; resolve it against the data folder, which
        // is knowledge only this layer has.
        Object file = options.get("file");
        String fileName = (file == null) ? "mcagents.db" : file.toString();
        options.put("file", new File(getDataFolder(), fileName).getAbsolutePath());

        return options;
    }

    /**
     * Registers every model listed under {@code openrouter.models} in
     * {@code config.yml}, skipping the ones already stored, and makes the first
     * of them the server default.
     *
     * <p>OpenRouter itself needs no entry: it is the only platform MCAgents
     * talks to and the provider registers it on first use. All that is left to
     * configure is which of its models the server offers.</p>
     */
    private void registerConfiguredModels() {
        Logger logger = getLogger();
        List<String> configured = getConfig().getStringList("openrouter.models");

        if (configured.isEmpty()) {
            logger.warning("No models defined in config.yml under 'openrouter.models'; '/ai active set' will have nothing to offer.");
            return;
        }

        try {
            List<String> existing = this.provider.getModels().join().stream().map(AIModel::modelId).toList();

            for (String entry : configured) {
                String model = entry.trim();
                if (model.isEmpty()) {
                    continue;
                }
                if (existing.stream().anyMatch(model::equalsIgnoreCase)) {
                    logger.info("Found existing OpenRouter model: " + model);
                    continue;
                }
                this.provider.registerModel(model).join();
                logger.info("Auto-registered OpenRouter model: " + model);
            }

            // The first configured model answers for an account that has not
            // selected one of its own.
            this.provider.setDefaultModel(configured.get(0).trim());
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Error during auto-creating OpenRouter models", e);
        }
    }

    /**
     * Gives the console its token and active session from the {@code console}
     * section of {@code config.yml}.
     *
     * <p>Does nothing when the section is absent.</p>
     */
    private void registerConsoleAccount() {
        if (!getConfig().contains("console.token")) {
            return;
        }

        String modelId = getConfig().getString("console.model");
        String token = getConfig().getString("console.token");
        Logger logger = getLogger();

        this.provider.setupAccount("console", CONSOLE_UUID, token)
                .thenCompose(account -> this.provider.setActiveSession("console", CONSOLE_UUID, modelId))
                .thenRun(() -> logger.info("Console AI Account successfully configured."));
    }

}
