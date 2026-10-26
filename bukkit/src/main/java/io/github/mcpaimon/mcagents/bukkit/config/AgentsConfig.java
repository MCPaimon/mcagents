package io.github.mcpaimon.mcagents.bukkit.config;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The {@code agents} block of {@code config.yml}: the OpenRouter API key
 * MCAgents runs on as the server, and its model for each of nine modalities.
 *
 * <pre>
 * agents:
 *   token: openrouter_api_key
 *   text: openrouter/free
 *   image: openrouter/free
 *   video: openrouter/free
 *   speech: openrouter/free
 *   decisions: openrouter/free
 *   embeddings: openrouter/free
 *   rerank: openrouter/free
 *   transcription: openrouter/free
 *   audio: openrouter/free
 * </pre>
 *
 * <p>{@code agents.text} is the server default, answering for every caller
 * that has not selected a model of its own. {@code agents.token} is the key
 * everything running as the server spends. Every value is also what a plugin
 * built on MCAgents uses when the same key in its own {@code agents} block
 * says {@code global}, read through {@code AbstractMCAgentsPlugin}'s public
 * getters, such as {@code getAgentsText()} and {@code getAgentsToken()}.</p>
 *
 * <p>Configurations written before these blocks existed keep working: a
 * missing {@code agents.text} falls back to the old {@code agents.model}, then
 * to the first entry of {@code openrouter.models}; a missing
 * {@code agents.token} falls back to the old {@code server_openrouter_api_key};
 * any other missing modality runs on {@value #DEFAULT_MODEL}.</p>
 *
 * @param model      The server default model — the text model — lower-cased; never blank.
 * @param token      The server's OpenRouter API key; blank when none is set.
 * @param models     Every model to register on startup, the default first, without duplicates.
 * @param legacyKey  True when the key came from the old {@code server_openrouter_api_key}.
 * @param modalities The model of each modality, lower-cased; never blank.
 */
public record AgentsConfig(String model, String token, List<String> models, boolean legacyKey,
                           Map<Modality, String> modalities) {

    /**
     * The nine modalities a model is configured for, each read from
     * {@code agents.{key}}.
     */
    public enum Modality {
        /** Chat and text generation; the server default model. */
        TEXT,
        /** Image generation and understanding. */
        IMAGE,
        /** Video generation and understanding. */
        VIDEO,
        /** Text to speech. */
        SPEECH,
        /** Short yes/no and classification decisions. */
        DECISIONS,
        /** Vector embeddings. */
        EMBEDDINGS,
        /** Reranking search results. */
        RERANK,
        /** Speech to text. */
        TRANSCRIPTION,
        /** Audio generation and understanding. */
        AUDIO;

        /**
         * Gets the key under {@code agents} this modality is read from, which
         * is also its file name under {@code modalities/}.
         *
         * @return The lower-case key, such as {@code text}.
         */
        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        /**
         * Finds a modality by key, ignoring case.
         *
         * @param key The key, such as {@code embeddings}.
         * @return The modality, or null when no modality has that key.
         */
        public static Modality fromKey(String key) {
            if (key == null) {
                return null;
            }
            for (Modality modality : values()) {
                if (modality.key().equalsIgnoreCase(key.trim())) {
                    return modality;
                }
            }
            return null;
        }
    }

    /**
     * The key the text model was read from before the modalities existed.
     */
    public static final String LEGACY_MODEL_PATH = "agents.model";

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
        Map<Modality, String> filled = new EnumMap<>(Modality.class);
        for (Modality modality : Modality.values()) {
            String value = (modalities == null) ? null : modalities.get(modality);
            filled.put(modality, (value == null || value.isBlank()) ? DEFAULT_MODEL : normalizeModel(value));
        }
        filled.put(Modality.TEXT, model);
        modalities = Collections.unmodifiableMap(filled);
    }

    /**
     * Gets the model of one modality.
     *
     * @param modality The modality.
     * @return The model, lower-cased; never blank.
     */
    public String model(Modality modality) {
        return this.modalities.get(modality);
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

        // isSet ignores the defaults Bukkit layers under the file, so only a
        // value the operator wrote counts; an older file keeps the model it had.
        String textPath = "agents." + Modality.TEXT.key();
        String model = config.isSet(textPath) ? normalizeModel(config.getString(textPath)) : "";
        if (model.isEmpty() && config.isSet(LEGACY_MODEL_PATH)) {
            model = normalizeModel(config.getString(LEGACY_MODEL_PATH));
        }
        if (model.isEmpty() && !extra.isEmpty()) {
            model = extra.get(0);
        }
        if (model.isEmpty()) {
            model = DEFAULT_MODEL;
        }

        Map<Modality, String> modalities = new EnumMap<>(Modality.class);
        for (Modality modality : Modality.values()) {
            String value = normalizeModel(config.getString("agents." + modality.key()));
            modalities.put(modality, value.isEmpty() ? DEFAULT_MODEL : value);
        }
        modalities.put(Modality.TEXT, model);

        List<String> models = new ArrayList<>();
        models.add(model);
        for (Modality modality : Modality.values()) {
            String value = modalities.get(modality);
            if (!models.contains(value)) {
                models.add(value);
            }
        }
        for (String entry : extra) {
            if (!models.contains(entry)) {
                models.add(entry);
            }
        }

        boolean legacy = !config.isSet("agents.token") && config.isSet(LEGACY_TOKEN_PATH);
        String token = normalizeToken(legacy
                ? config.getString(LEGACY_TOKEN_PATH)
                : config.getString("agents.token"));

        return new AgentsConfig(model, token, models, legacy, modalities);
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
