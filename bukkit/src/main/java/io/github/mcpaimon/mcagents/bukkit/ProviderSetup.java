package io.github.mcpaimon.mcagents.bukkit;

import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.bukkit.config.AgentsConfig;
import io.github.mcpaimon.mcagents.bukkit.config.DatabaseOptions;
import io.github.mcpaimon.mcagents.bukkit.config.WorkflowConfig;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Builds the provider from {@code config.yml} and applies the settings it
 * takes at enable: the server key and the configured models.
 *
 * <p>{@link AbstractMCAgentsPlugin} owns the lifecycle and decides when each
 * step runs; this class only knows how each one reads the configuration.</p>
 */
final class ProviderSetup {

    /**
     * Prevents instantiation: this class is a holder of static setup steps.
     */
    private ProviderSetup() {
    }

    /**
     * Builds the provider around the backend named by {@code database.type}.
     *
     * <p>The connection settings are read straight from that type's own
     * configuration section, so a new backend needs no change here. The SQLite
     * file is the one setting resolved on this side: it is a name relative to
     * the plugin's data folder, which only the platform layer knows.</p>
     *
     * @param plugin The plugin whose configuration, data folder, and logger are used.
     * @return The provider, ready for use.
     */
    static MCAgentsProvider create(JavaPlugin plugin) {
        FileConfiguration config = plugin.getConfig();
        String type = config.getString("database.type", "sqlite");
        Map<String, Object> options = DatabaseOptions.read(config, type, plugin.getDataFolder());
        plugin.getLogger().info("Using " + type + " storage...");

        return MCAgentsProvider.create(
                type,
                options,
                config.getString("token.secret", "secretkey"),
                WorkflowConfig.read(config).maxIterations(),
                plugin.getLogger());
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
     *
     * @param provider The provider the key is installed on.
     * @param config   The {@code agents} block.
     * @param logger   The plugin logger the warnings go to.
     */
    static void applyServerApiKey(MCAgentsProvider provider, AgentsConfig config, Logger logger) {
        provider.setServerApiKey(config.token());

        if (config.legacyKey()) {
            logger.warning("'" + AgentsConfig.LEGACY_TOKEN_PATH + "' is deprecated; move the key to 'agents.token' in config.yml.");
        }
        if (provider.getServerApiKey().isBlank()) {
            logger.warning("No 'agents.token' is set in config.yml. "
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
     *
     * @param provider     The provider the models are registered through.
     * @param config       The {@code agents} block.
     * @param alternatives The alternative models of each modality.
     * @param logger       The plugin logger.
     */
    static void registerConfiguredModels(MCAgentsProvider provider, AgentsConfig config,
                                         Map<AgentsConfig.Modality, List<String>> alternatives, Logger logger) {
        try {
            List<String> existing = provider.getModels().join().stream().map(AIModel::modelId).toList();

            List<String> models = new ArrayList<>(config.models());
            for (List<String> modalityAlternatives : alternatives.values()) {
                for (String alternative : modalityAlternatives) {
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
                provider.registerModel(model).join();
                logger.info("Auto-registered OpenRouter model: " + model);
            }

            // agents.text answers for an account that has not selected one of
            // its own.
            provider.setDefaultModel(config.model());

            // Agents of the other modalities run on agents.{modality}; text
            // agents run on the caller's own model.
            for (AgentsConfig.Modality modality : AgentsConfig.Modality.values()) {
                provider.setModalityModel(modality.key(), config.model(modality));
            }
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Error during auto-creating OpenRouter models", e);
        }
    }
}
