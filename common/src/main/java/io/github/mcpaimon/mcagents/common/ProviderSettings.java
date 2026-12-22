package io.github.mcpaimon.mcagents.common;

import io.github.mcengine.mclibs.api.agent.Modality;

import java.util.Map;

/**
 * What the server owner configured for the AI.
 *
 * @param url                  The OpenRouter compatible API; blank for OpenRouter itself.
 * @param serverKey            The API key the server spends, blank when there is none.
 * @param models               The model of each modality.
 * @param maxIterations        How many rounds a manager and each of its agents may take.
 * @param workerTimeoutSeconds How long one agent may work; 0 for no limit.
 */
public record ProviderSettings(String url, String serverKey, Map<Modality, String> models, int maxIterations,
                               int workerTimeoutSeconds) {

    /** The API that is used unless {@code openrouter.url} names another one. */
    public static final String DEFAULT_URL = "https://openrouter.ai/api/v1";

    /** Drops a trailing slash and fills in the default address. */
    public ProviderSettings {
        String trimmed = url == null ? "" : url.trim().replaceAll("/+$", "");
        url = trimmed.isEmpty() ? DEFAULT_URL : trimmed;
    }

    /** {@return whether requests go to another service than OpenRouter} */
    public boolean isCustomUrl() {
        return !DEFAULT_URL.equals(this.url);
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

    /** Leaves the key out, so logging the settings never exposes it. */
    @Override
    public String toString() {
        return "ProviderSettings[url=" + this.url + ", models=" + this.models + "]";
    }
}
