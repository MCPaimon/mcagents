package io.github.mcpaimon.mcagents.bukkit.config;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The {@code agents} block of {@code config.yml}: the model and the OpenRouter
 * API key MCAgents runs on as the server.
 *
 * <pre>
 * agents:
 *   model: openrouter/free
 *   token: openrouter_api_key
 * </pre>
 *
 * <p>{@code agents.model} is the server default, answering for every caller
 * that has not selected a model of its own. {@code agents.token} is the key
 * everything running as the server spends. Both are also what a plugin built
 * on MCAgents uses when its own {@code agents} block says {@code global}, read
 * through {@code AbstractMCAgentsPlugin#getAgentsModel()} and
 * {@code AbstractMCAgentsPlugin#getAgentsToken()}.</p>
 *
 * <p>Configurations written before this block existed keep working: a missing
 * {@code agents.token} falls back to the old {@code server_openrouter_api_key},
 * and a missing {@code agents.model} to the first entry of
 * {@code openrouter.models}.</p>
 *
 * @param model     The server default model, lower-cased; never blank.
 * @param token     The server's OpenRouter API key; blank when none is set.
 * @param models    Every model to register on startup, the default first, without duplicates.
 * @param legacyKey True when the key came from the old {@code server_openrouter_api_key}.
 */
public record AgentsConfig(String model, String token, List<String> models, boolean legacyKey) {

    /**
     * The model shipped as the server default.
     */
    public static final String DEFAULT_MODEL = "openrouter/free";

    /**
     * The placeholder {@code agents.token} ships with; it stands for "no key".
     */
    public static final String TOKEN_PLACEHOLDER = "openrouter_api_key";

    /**
     * The placeholder the old {@code server_openrouter_api_key} shipped with.
     */
    public static final String LEGACY_TOKEN_PLACEHOLDER = "your_openrouter_api_key";

    /**
     * The key the server's API key was read from before the {@code agents} block.
     */
    public static final String LEGACY_TOKEN_PATH = "server_openrouter_api_key";

    /**
     * Copies the model list so the record stays immutable.
     */
    public AgentsConfig {
        models = List.copyOf(models);
    }

    /**
     * Reads the {@code agents} block from a loaded configuration.
     *
     * @param config The root of {@code config.yml}.
     * @return The resolved settings.
     */
    public static AgentsConfig read(ConfigurationSection config) {
        List<String> extra = new ArrayList<>();
        for (String entry : config.getStringList("openrouter.models")) {
            String model = normalizeModel(entry);
            if (!model.isEmpty()) {
                extra.add(model);
            }
        }

        // isSet ignores the defaults Bukkit layers under the file, so an old
        // file without agents.model keeps the default it already had.
        String model = config.isSet("agents.model") ? normalizeModel(config.getString("agents.model")) : "";
        if (model.isEmpty() && !extra.isEmpty()) {
            model = extra.get(0);
        }
        if (model.isEmpty()) {
            String fallback = normalizeModel(config.getString("agents.model"));
            model = fallback.isEmpty() ? DEFAULT_MODEL : fallback;
        }

        List<String> models = new ArrayList<>();
        models.add(model);
        for (String entry : extra) {
            if (!models.contains(entry)) {
                models.add(entry);
            }
        }

        boolean legacy = !config.isSet("agents.token") && config.isSet(LEGACY_TOKEN_PATH);
        String token = normalizeToken(legacy
                ? config.getString(LEGACY_TOKEN_PATH)
                : config.getString("agents.token"));

        return new AgentsConfig(model, token, models, legacy);
    }

    /**
     * Trims and lower-cases a model identifier, so one model has one name.
     *
     * @param model The configured value; may be null.
     * @return The normalized identifier, empty when none was given.
     */
    static String normalizeModel(String model) {
        return (model == null) ? "" : model.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Trims a configured key and treats a shipped placeholder as no key.
     *
     * @param token The configured value; may be null.
     * @return The key, empty when none or a placeholder was given.
     */
    static String normalizeToken(String token) {
        String trimmed = (token == null) ? "" : token.trim();
        if (trimmed.equals(TOKEN_PLACEHOLDER) || trimmed.equals(LEGACY_TOKEN_PLACEHOLDER)) {
            return "";
        }
        return trimmed;
    }
}
