package io.github.mcpaimon.mcagents.bukkit.config;

import io.github.mcengine.mclibs.api.agent.AgentsSettings;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Reads what the settings say about the AI: models and limits. */
public final class ProviderConfig {

    /** The model of every modality that names none. */
    static final String DEFAULT_MODEL = "openrouter/free";
    private static final Pattern OTHER_PROVIDER = Pattern.compile("[^/:]+:.+");
    static final int DEFAULT_ITERATIONS = 5;
    static final int DEFAULT_SLAVE_TIMEOUT = 300;

    private ProviderConfig() {
    }

    /**
     * Reads the models that can be chosen beside those of {@link #read}, from the block {@code modalities}.
     *
     * @param config The plugin configuration.
     * @return The models, each once.
     */
    public static List<String> alternatives(ConfigurationSection config) {
        return Arrays.stream(Modality.values()).flatMap(modality -> config.getStringList("modalities." + modality.key()).stream())
                .map(ProviderConfig::model).filter(model -> !model.isEmpty()).distinct().toList();
    }

    /**
     * Reads the settings.
     *
     * @param config The plugin configuration.
     * @param shared The models that every plugin shares; {@code global} means the default model.
     * @return The settings; a missing or unusable value is replaced by its default.
     */
    public static ProviderSettings read(ConfigurationSection config, AgentsSettings shared) {
        Map<Modality, String> models = new EnumMap<>(Modality.class);
        for (Modality modality : Modality.values()) {
            models.put(modality, shared.globalModel(modality) ? DEFAULT_MODEL : shared.model(modality));
        }
        return new ProviderSettings(config.getString("openrouter.url"), models,
                iterations(config.getString("max_workflow_iterations", "")),
                Math.max(0, config.getInt("slave_timeout", DEFAULT_SLAVE_TIMEOUT)));
    }

    /** A model of OpenRouter is stored in lower case. Another provider, {@code provider:model}, may tell cases apart. */
    static String model(String written) {
        String model = written.trim();
        return OTHER_PROVIDER.matcher(model).matches() ? model : model.toLowerCase(Locale.ROOT);
    }

    /** A number of at least 1, or {@code unlimit}. */
    private static int iterations(String written) {
        if (written.trim().equalsIgnoreCase("unlimit")) {
            return Integer.MAX_VALUE;
        }
        try {
            int parsed = Integer.parseInt(written.trim());
            return parsed < 1 ? DEFAULT_ITERATIONS : parsed;
        } catch (NumberFormatException e) {
            return DEFAULT_ITERATIONS;
        }
    }
}
