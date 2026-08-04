package io.github.mcpaimon.mcagents.api.model;

import java.time.Instant;

/**
 * One completed conversation, mirroring a row of the {@code ai_log} table.
 *
 * <p>Written after an answer is produced so token spend stays attributable per
 * account, platform, and model. Log entries are append only: nothing updates or
 * rewrites one after it is stored.</p>
 *
 * @param id              The generated log id.
 * @param accountType     The account type the conversation belongs to.
 * @param accountUuid     The account's unique identifier within that type.
 * @param platformId      The id of the platform that answered.
 * @param modelId         The identifier of the model that answered.
 * @param chatHistory     The serialized conversation.
 * @param tokenTotalUsage The total tokens the conversation consumed, prompt and completion together.
 * @param createdAt       When the conversation was recorded.
 */
public record AILog(
    long id,
    String accountType,
    String accountUuid,
    int platformId,
    String modelId,
    String chatHistory,
    int tokenTotalUsage,
    Instant createdAt
) {}
