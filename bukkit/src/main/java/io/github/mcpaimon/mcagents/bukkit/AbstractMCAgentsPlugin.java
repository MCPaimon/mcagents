package io.github.mcpaimon.mcagents.bukkit;

import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.bukkit.config.AgentsConfig;
import io.github.mcpaimon.mcagents.bukkit.config.ModalityFiles;
import io.github.mcpaimon.mcagents.bukkit.config.WorkflowConfig;
import io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport;
import io.github.mcpaimon.mcagents.bukkit.storage.FileStorageBackend;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Shared bootstrap for every platform plugin entry point.
 *
 * <p>The enable and disable lifecycle is identical on SpigotMC, PaperMC, and
 * Folia: read the configuration, bring storage up through
 * {@link MCAgentsProvider}, install the server's API key, register the
 * OpenRouter models the configuration names, and wire the core features. All of
 * that lives here.</p>
 *
 * <p>The server gets no account of its own here. Its key is read from
 * {@code agents.token} in {@code config.yml} on every enable and handed to the
 * provider, so nothing about it is copied into storage. {@code agents.text} is
 * the server default model, and each of the nine modalities has its own model
 * under {@code agents}. Plugins built on MCAgents whose own {@code agents}
 * block says {@code global} read them through {@link #getAgentsToken()} and
 * the {@code getAgents{Modality}()} getters, such as {@link #getAgentsText()}.
 * The {@code modalities/} folder lists alternative models per modality.</p>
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
     * The file backend the category and prompt registries were loaded from;
     * null until {@link #onEnable()} has wired the core features.
     */
    private FileStorageBackend storageBackend;

    /**
     * The {@code agents} block read during {@link #onEnable()}; null until then.
     */
    private volatile AgentsConfig agentsConfig;

    /**
     * The alternative models of each modality, read from {@code modalities/}
     * during {@link #onEnable()}; empty until then.
     */
    private volatile Map<AgentsConfig.Modality, List<String>> alternatives = Map.of();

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
     * Gets the model MCAgents runs on by default: {@code agents.text} in
     * {@code config.yml}, or {@code agents.model} in a file written before the
     * modalities existed.
     *
     * <p>Kept for plugins built against MCAgents 6.2.0, which read the server
     * default through this method; it answers the same as
     * {@link #getAgentsText()}. Such plugins bind to MCAgents by reflection, so
     * the name and signature of this method are part of the public contract.</p>
     *
     * @return The server default model, or {@value AgentsConfig#DEFAULT_MODEL}
     *         when the plugin has not enabled.
     */
    public String getAgentsModel() {
        AgentsConfig config = this.agentsConfig;
        return (config == null) ? AgentsConfig.DEFAULT_MODEL : config.model();
    }

    /**
     * Gets MCAgents' model for one modality: {@code agents.{modality}} in
     * {@code config.yml}.
     *
     * <p>This is the value a plugin built on MCAgents uses when the same key in
     * its own {@code agents} block is {@code global}. Such plugins bind to
     * MCAgents by reflection, so the name and signature of this method, and of
     * the nine {@code getAgents{Modality}()} getters below, are part of the
     * public contract.</p>
     *
     * @param modality The modality key: {@code text}, {@code image},
     *                 {@code video}, {@code speech}, {@code decisions},
     *                 {@code embeddings}, {@code rerank}, {@code transcription}
     *                 or {@code audio}, in any case.
     * @return The model, or {@value AgentsConfig#DEFAULT_MODEL} when the key is
     *         unknown or the plugin has not enabled.
     */
    public String getAgentsModel(String modality) {
        AgentsConfig.Modality resolved = AgentsConfig.Modality.fromKey(modality);
        AgentsConfig config = this.agentsConfig;
        return (resolved == null || config == null) ? AgentsConfig.DEFAULT_MODEL : config.model(resolved);
    }

    /**
     * Gets the alternative models of one modality, read from
     * {@code modalities/{modality}.json}.
     *
     * @param modality The modality key, as for {@link #getAgentsModel(String)}.
     * @return The models, in file order; empty when the key is unknown, the
     *         file is unreadable, or the plugin has not enabled.
     */
    public List<String> getAgentsAlternatives(String modality) {
        AgentsConfig.Modality resolved = AgentsConfig.Modality.fromKey(modality);
        return (resolved == null) ? List.of() : this.alternatives.getOrDefault(resolved, List.of());
    }

    /**
     * Gets MCAgents' text model: {@code agents.text}, the server default.
     *
     * @return The model.
     */
    public String getAgentsText() {
        return getAgentsModel(AgentsConfig.Modality.TEXT.key());
    }

    /**
     * Gets MCAgents' image model: {@code agents.image}.
     *
     * @return The model.
     */
    public String getAgentsImage() {
        return getAgentsModel(AgentsConfig.Modality.IMAGE.key());
    }

    /**
     * Gets MCAgents' video model: {@code agents.video}.
     *
     * @return The model.
     */
    public String getAgentsVideo() {
        return getAgentsModel(AgentsConfig.Modality.VIDEO.key());
    }

    /**
     * Gets MCAgents' speech model: {@code agents.speech}.
     *
     * @return The model.
     */
    public String getAgentsSpeech() {
        return getAgentsModel(AgentsConfig.Modality.SPEECH.key());
    }

    /**
     * Gets MCAgents' decisions model: {@code agents.decisions}.
     *
     * @return The model.
     */
    public String getAgentsDecisions() {
        return getAgentsModel(AgentsConfig.Modality.DECISIONS.key());
    }

    /**
     * Gets MCAgents' embeddings model: {@code agents.embeddings}.
     *
     * @return The model.
     */
    public String getAgentsEmbeddings() {
        return getAgentsModel(AgentsConfig.Modality.EMBEDDINGS.key());
    }

    /**
     * Gets MCAgents' rerank model: {@code agents.rerank}.
     *
     * @return The model.
     */
    public String getAgentsRerank() {
        return getAgentsModel(AgentsConfig.Modality.RERANK.key());
    }

    /**
     * Gets MCAgents' transcription model: {@code agents.transcription}.
     *
     * @return The model.
     */
    public String getAgentsTranscription() {
        return getAgentsModel(AgentsConfig.Modality.TRANSCRIPTION.key());
    }

    /**
     * Gets MCAgents' audio model: {@code agents.audio}.
     *
     * @return The model.
     */
    public String getAgentsAudio() {
        return getAgentsModel(AgentsConfig.Modality.AUDIO.key());
    }

    /**
     * Gets the OpenRouter API key MCAgents spends as the server:
     * {@code agents.token} in {@code config.yml}.
     *
     * <p>This is the value a plugin built on MCAgents uses when its own
     * {@code agents.token} is {@code global}. Such plugins bind to MCAgents by
     * reflection, so the name and signature of this method are part of the
     * public contract.</p>
     *
     * @return The server's key, blank when none is configured or the plugin has
     *         not enabled.
     */
    public String getAgentsToken() {
        AgentsConfig config = this.agentsConfig;
        return (config == null) ? "" : config.token();
    }

    /**
     * Rereads the server prompt registry from {@code prompts.json}.
     *
     * <p>MCAgents has no command that sends a prompt any more, so it has none
     * that reloads one either. The operation itself still belongs here — the
     * file is MCAgents' own — and is exposed so the plugin that owns the
     * command can ask for it.</p>
     *
     * @return True when the registry was reread, false when the plugin has not
     *         enabled and there is nothing to reread.
     */
    public boolean reloadPrompts() {
        if (this.provider == null || this.storageBackend == null) {
            return false;
        }
        this.provider.clearPrompts();
        this.storageBackend.loadPromptsInto(this.provider);
        return true;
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
     * configured OpenRouter models, and registers the core features.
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
        this.provider.setOpenRouterUrl(getConfig().getString("openrouter.url"));
        this.provider.setWorkerTimeout(WorkflowConfig.read(getConfig()).workerTimeoutSeconds());
        this.agentsConfig = AgentsConfig.read(getConfig());
        this.alternatives = ModalityFiles.load(getDataFolder().toPath(), logger);
        applyServerApiKey();
        registerConfiguredModels();

        // Built-in core features: the /agents command, categories, tools, and prompts.
        this.storageBackend = MCAgentsCore.register(this, this.provider);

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
                WorkflowConfig.read(getConfig()).maxIterations(),
                getLogger());
    }

    /**
     * Reads the connection settings of one database type from
     * {@code database.<type>}.
     *
     * <p>The central server is the exception: its settings live in the
     * top-level {@code central_server} block every plugin on the network
     * shares. A config.yml from before that block still works, because
     * {@code database.api} (and {@code database.central}) are read underneath
     * it.</p>
     *
     * @param type The configured database type.
     * @return The settings of that section, empty when the section is absent.
     */
    private Map<String, Object> readDatabaseOptions(String type) {
        Map<String, Object> options = new HashMap<>();
        String normalized = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("central") || normalized.equals("api")) {
            putSection(options, "database.api");
            putSection(options, "database.central");
            putSection(options, "central_server");
        } else {
            putSection(options, "database." + type);
        }

        // SQLite stores a file name; resolve it against the data folder, which
        // is knowledge only this layer has.
        Object file = options.get("file");
        String fileName = (file == null) ? "mcagents.db" : file.toString();
        options.put("file", new File(getDataFolder(), fileName).getAbsolutePath());

        return options;
    }

    /**
     * Copies one configuration section's values into the options, overriding
     * any key an earlier section set.
     *
     * @param options The options being built.
     * @param path    The section path; an absent section adds nothing.
     */
    private void putSection(Map<String, Object> options, String path) {
        ConfigurationSection section = getConfig().getConfigurationSection(path);
        if (section != null) {
            options.putAll(section.getValues(false));
        }
    }

    /**
     * Installs the API key everything running as the server spends.
     *
     * <p>Read from {@code agents.token} rather than stored, so the file stays
     * the single source of truth: an operator who edits it and restarts is
     * using the new key, and no server key is ever written to the database.</p>
     *
     * <p>A blank key — or the shipped placeholder — is not an error at startup:
     * a server whose players all bring their own keys never needs one, so it is
     * reported as a warning and only the requests that actually run as the
     * server fail.</p>
     */
    private void applyServerApiKey() {
        AgentsConfig config = this.agentsConfig;
        this.provider.setServerApiKey(config.token());

        if (config.legacyKey()) {
            getLogger().warning("'" + AgentsConfig.LEGACY_TOKEN_PATH + "' is deprecated; move the key to 'agents.token' in config.yml.");
        }
        if (this.provider.getServerApiKey().isBlank()) {
            getLogger().warning("No 'agents.token' is set in config.yml. "
                    + "Anything running as the server (console, admin actions) cannot reach the AI until one is.");
        }
    }

    /**
     * Registers the model of every modality under {@code agents} and every
     * alternative model in {@code modalities/}, skipping the ones already
     * stored, and makes {@code agents.text} the server default.
     *
     * <p>OpenRouter itself needs no entry: it is the only platform MCAgents
     * talks to and the provider registers it on first use. All that is left to
     * configure is which of its models the server offers.</p>
     */
    private void registerConfiguredModels() {
        Logger logger = getLogger();
        AgentsConfig config = this.agentsConfig;

        try {
            List<String> existing = this.provider.getModels().join().stream().map(AIModel::modelId).toList();

            List<String> models = new ArrayList<>(config.models());
            for (List<String> alternatives : this.alternatives.values()) {
                for (String alternative : alternatives) {
                    if (!models.contains(alternative)) {
                        models.add(alternative);
                    }
                }
            }

            for (String model : models) {
                if (existing.stream().anyMatch(model::equalsIgnoreCase)) {
                    logger.info("Found existing OpenRouter model: " + model);
                    continue;
                }
                this.provider.registerModel(model).join();
                logger.info("Auto-registered OpenRouter model: " + model);
            }

            // agents.text answers for an account that has not selected one of
            // its own.
            this.provider.setDefaultModel(config.model());

            // Agents of the other modalities run on agents.{modality}; text
            // agents run on the caller's own model.
            for (AgentsConfig.Modality modality : AgentsConfig.Modality.values()) {
                this.provider.setModalityModel(modality.key(), config.model(modality));
            }
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Error during auto-creating OpenRouter models", e);
        }
    }

}
