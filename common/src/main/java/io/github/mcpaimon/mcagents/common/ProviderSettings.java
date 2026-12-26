package io.github.mcpaimon.mcagents.common;

import io.github.mcengine.mclibs.api.agent.Modality;

import java.util.Map;

/**
 * What the server owner configured for the AI.
 *
 * @param url                  The OpenRouter compatible API; blank for OpenRouter itself.
 * @param serverKey            The API key the server spends on OpenRouter, blank when there is none.
 * @param models               The model of each modality.
 * @param maxIterations        How many rounds an agent may take for a caller that chose no number.
 * @param slaveTimeoutSeconds  How long one slave may work; 0 for no limit.
 */
public record ProviderSettings(String url, String serverKey, Map<Modality, String> models, int maxIterations,
                               int slaveTimeoutSeconds) {

    /** The API that is used unless {@code openrouter.url} names another one. */
    public static final String DEFAULT_URL = "https://openrouter.ai/api/v1";

    /** Drops a trailing slash and fills in the default address. */
    public ProviderSettings {
        String trimmed = url == null ? "" : url.trim().replaceAll("/+$", "");
        url = trimmed.isEmpty() ? DEFAULT_URL : trimmed;
    }

    /**
     * Gets the model of a modality.
     *
     * @param modality The modality.
     * @return The model, blank when none is configured.
     */
    public String model(Modality modality) {
        return this.models.getOrDefault(modality, "");
    }

    /**
     * Limits the models to the ones a request can use.
     *
     * @param usable The model of each modality that has one.
     * @return The changed settings.
     */
    public ProviderSettings withModels(Map<Modality, String> usable) {
        return new ProviderSettings(this.url, this.serverKey, usable, this.maxIterations, this.slaveTimeoutSeconds);
    }

    /** Leaves the key out, so logging the settings never exposes it. */
    @Override
    public String toString() {
        return "ProviderSettings[url=" + this.url + ", models=" + this.models + "]";
    }
}
