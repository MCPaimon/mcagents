package io.github.mcpaimon.mcagents.api.model;

import java.time.Instant;

/**
 * One configured AI provider endpoint, mirroring a row of the
 * {@code ai_platforms} table.
 *
 * <p>A platform is the unit accounts hold tokens for and models belong to.
 * Operators register platforms once, from the plugin configuration or through
 * the {@code create_platform} tool, and everyone else selects from them.</p>
 *
 * @param id          The generated platform id.
 * @param displayName The human readable platform name, for example {@code OpenAI}.
 * @param url         The base URL of the platform's API.
 * @param createdAt   When the platform was registered.
 * @param updatedAt   When the platform entry was last changed.
 */
public record AIPlatform(
    int id,
    String displayName,
    String url,
    Instant createdAt,
    Instant updatedAt
) {}
