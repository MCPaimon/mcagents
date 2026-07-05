package io.github.mcpaimon.api.model;

import java.time.Instant;

/**
 * Represents the ai_prompts table: a reusable prompt owned by an account.
 * The tools value is a comma-separated list of tool names the prompt is
 * limited to when run; an empty value means the full workflow is used.
 */
public record AIPrompt(
    String accountType,
    String accountUuid,
    String promptId,
    String prompt,
    String tools,
    Instant createdAt,
    Instant updatedAt
) {}
