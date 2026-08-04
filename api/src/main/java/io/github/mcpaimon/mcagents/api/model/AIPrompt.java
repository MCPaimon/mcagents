package io.github.mcpaimon.mcagents.api.model;

import java.time.Instant;

/**
 * A reusable prompt owned by an account, mirroring a row of the
 * {@code ai_prompts} table.
 *
 * <p>Player prompts live here; the console's prompts live in
 * {@code prompts.json} instead. Both carry the same shape, so a caller handles
 * them the same way once loaded.</p>
 *
 * @param accountType The owning account's type.
 * @param accountUuid The owning account's unique identifier within that type.
 * @param promptId    The prompt id, unique within the account.
 * @param prompt      The prompt text sent to the AI.
 * @param tools       A comma separated list of tool names the prompt is limited
 *                    to when run; an empty value runs the full workflow.
 * @param createdAt   When the prompt was saved.
 * @param updatedAt   When the prompt was last changed.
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
