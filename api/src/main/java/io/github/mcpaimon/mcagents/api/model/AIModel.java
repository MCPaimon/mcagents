package io.github.mcpaimon.mcagents.api.model;

import java.time.Instant;

/**
 * One model offered by a platform, mirroring a row of the {@code ai_models}
 * table.
 *
 * <p>A model belongs to exactly one platform and is identified by the name that
 * platform's API expects, so the identifier is passed through to the provider
 * unchanged. Models stay configurable even though the platform does not:
 * OpenRouter serves many of them behind its single endpoint.</p>
 *
 * @param platformId The id of the platform offering this model.
 * @param modelId    The model identifier as the platform's API names it.
 * @param createdAt  When the model was registered.
 * @param updatedAt  When the model entry was last changed.
 */
public record AIModel(
    int platformId,
    String modelId,
    Instant createdAt,
    Instant updatedAt
) {}
