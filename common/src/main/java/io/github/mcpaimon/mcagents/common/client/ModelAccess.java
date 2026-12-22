package io.github.mcpaimon.mcagents.common.client;

/**
 * What one AI call runs on.
 *
 * @param url   The base URL of the API.
 * @param model The model.
 * @param key   The API key that is spent.
 */
public record ModelAccess(String url, String model, String key) {

    /**
     * Switches to another model on the same key.
     *
     * @param other The model.
     * @return The changed access.
     */
    public ModelAccess withModel(String other) {
        return new ModelAccess(this.url, other, this.key);
    }

    /** Leaves the key out, so logging a call never exposes it. */
    @Override
    public String toString() {
        return "ModelAccess[url=" + this.url + ", model=" + this.model + "]";
    }
}
