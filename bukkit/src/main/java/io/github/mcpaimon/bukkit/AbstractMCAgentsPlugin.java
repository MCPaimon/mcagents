package io.github.mcpaimon.bukkit;

import io.github.mcpaimon.api.model.AIPlatform;
import io.github.mcpaimon.common.MCAgentsProvider;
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
 * {@link MCAgentsProvider}, register the platforms and models the configuration
 * names, configure the console account, wire the core features, and load the
 * extensions. All of that lives here.</p>
 *
 * <p>What genuinely differs between platforms is how work is scheduled off the
 * main thread and which host context the extension manager runs on. A platform
 * module supplies exactly that, through {@link #createAsyncExecutor()},
 * {@link #enableExtensions(Executor)}, and {@link #disableExtensions(Executor)},
 * and inherits everything else. Those three hooks are also why this class does
 * not name an extension type: the extension API is platform specific, and this
 * module stays on the pure Bukkit API.</p>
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
     * Supplies the executor that runs work off the main thread on this
     * platform.
     *
     * <p>Called once per lifecycle phase. On SpigotMC and PaperMC this is the
     * asynchronous Bukkit scheduler; on Folia it is the global async
     * scheduler.</p>
     *
     * @return The platform's asynchronous executor.
     */
    protected abstract Executor createAsyncExecutor();

    /**
     * Loads the extensions for this platform and registers their command.
     *
     * <p>Called at the end of a successful enable, once the provider and the
     * core features are ready, so an extension can rely on both.</p>
     *
     * @param executor The asynchronous executor extensions are loaded on.
     */
    protected abstract void enableExtensions(Executor executor);

    /**
     * Unloads the extensions for this platform.
     *
     * @param executor The executor to unload on. It runs work asynchronously
     *                 while the plugin is still enabled and inline once the
     *                 server has begun shutting it down, because a disabled
     *                 plugin can no longer schedule tasks.
     */
    protected abstract void disableExtensions(Executor executor);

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
     * Boots the plugin: brings storage up through the provider, applies the
     * configured platforms, models, and console account, registers the core
     * features, and loads the extensions.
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

        this.provider = createProvider();
        registerConfiguredPlatforms();
        registerConsoleAccount();

        // Built-in core features: the /ai command, chat listener, categories, and tools.
        MCAgentsCore.register(this, this.provider, this.aiChatSessions);

        logger.info("Loading extensions...");
        enableExtensions(createAsyncExecutor());

        logger.info("MCAgents Plugin has been successfully enabled!");
    }

    /**
     * Shuts the plugin down: unloads the extensions, then closes storage.
     */
    @Override
    public void onDisable() {
        disableExtensions(shutdownExecutor());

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
     * Registers every platform and model listed under {@code platforms} in
     * {@code config.yml}, skipping the ones already stored.
     *
     * <p>Each entry is {@code name,url,model1,model2,...}: the first two fields
     * describe the platform and every field after them is one of its models.
     * A malformed entry is reported and skipped rather than failing the
     * enable.</p>
     */
    private void registerConfiguredPlatforms() {
        Logger logger = getLogger();
        List<String> configured = getConfig().getStringList("platforms");

        if (configured.isEmpty()) {
            logger.warning("No platforms defined in config.yml or 'platforms' list is empty.");
            return;
        }

        try {
            List<AIPlatform> existing = this.provider.getPlatforms().join();

            for (String entry : configured) {
                String[] parts = entry.split(",");
                if (parts.length < 3) {
                    logger.warning("Invalid format in config.yml -> platforms. Expected 'name,url,model1,model2...', but got: " + entry);
                    continue;
                }

                String name = parts[0].trim();
                String url = parts[1].trim();

                AIPlatform target = existing.stream()
                        .filter(p -> p.displayName().equalsIgnoreCase(name))
                        .findFirst()
                        .orElse(null);

                if (target == null) {
                    target = this.provider.registerPlatform(name, url).join();
                    existing.add(target);
                    logger.info("Auto-registered new platform: " + name);
                } else {
                    logger.info("Found existing platform: " + name);
                }

                // Everything after the URL is a model of this platform.
                for (int i = 2; i < parts.length; i++) {
                    String model = parts[i].trim();
                    if (!model.isEmpty()) {
                        this.provider.registerModel(target.id(), model).join();
                        logger.info("Auto-registered model: " + model + " for platform: " + name);
                    }
                }
            }
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Error during auto-creating platforms/models", e);
        }
    }

    /**
     * Gives the console its token and active session from the {@code console}
     * section of {@code config.yml}.
     *
     * <p>Does nothing when the section is absent, or when it names a platform
     * that is not registered.</p>
     */
    private void registerConsoleAccount() {
        if (!getConfig().contains("console.platform")) {
            return;
        }

        String platformName = getConfig().getString("console.platform");
        String modelId = getConfig().getString("console.model");
        String token = getConfig().getString("console.token");
        Logger logger = getLogger();

        this.provider.getPlatforms().thenAccept(platforms -> platforms.stream()
                .filter(p -> p.displayName().equalsIgnoreCase(platformName))
                .findFirst()
                .ifPresent(platform -> {
                    this.provider.setupAccount("console", CONSOLE_UUID, platform.id(), token).join();
                    this.provider.setActiveSession("console", CONSOLE_UUID, platform.id(), modelId).join();
                    logger.info("Console AI Account successfully configured.");
                }));
    }

    /**
     * Builds the executor extensions are unloaded on.
     *
     * <p>Runs asynchronously while the plugin is still enabled, so unloading
     * never blocks the main thread, and inline once the server has disabled it,
     * because a disabled plugin can no longer schedule tasks.</p>
     *
     * @return The shutdown executor.
     */
    private Executor shutdownExecutor() {
        Executor async = createAsyncExecutor();
        return command -> {
            if (isEnabled()) {
                async.execute(command);
            } else {
                command.run();
            }
        };
    }
}
