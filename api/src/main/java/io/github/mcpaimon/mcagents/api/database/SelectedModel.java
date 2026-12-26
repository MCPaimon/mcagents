package io.github.mcpaimon.mcagents.api.database;

/**
 * The model an account chose.
 *
 * @param platformId The platform it belongs to.
 * @param model      The model as the platform names it.
 */
public record SelectedModel(int platformId, String model) {
}
