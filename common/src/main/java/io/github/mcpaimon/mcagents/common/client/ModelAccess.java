package io.github.mcpaimon.mcagents.common.client;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * What one AI call runs on.
 *
 * @param url   The base URL of the API.
 * @param model The model.
 * @param key   The API key that is spent.
 * @param recheck Reads the key again after the API refused it, because somebody may have changed it.
 * @param guard The rules for a caller nobody trusts, put in front of the instructions of every call;
 *              blank for a trusted one.
 */
public record ModelAccess(String url, String model, String key, Supplier<CompletableFuture<String>> recheck, String guard) {

    /**
     * Switches to another model on the same key.
     *
     * @param other The model.
     * @return The changed access.
     */
    public ModelAccess withModel(String other) {
        return new ModelAccess(this.url, other, this.key, this.recheck, this.guard);
    }

    /**
     * Switches to another key.
     *
     * @param other The key.
     * @return The changed access.
     */
    public ModelAccess withKey(String other) {
        return new ModelAccess(this.url, this.model, other, this.recheck, this.guard);
    }

    /** {@return whether the caller is held to the rules of the guard} */
    public boolean isGuarded() {
        return !this.guard.isBlank();
    }

    /** Leaves the key out, so logging a call never exposes it. */
    @Override
    public String toString() {
        return "ModelAccess[url=" + this.url + ", model=" + this.model + "]";
    }
}
