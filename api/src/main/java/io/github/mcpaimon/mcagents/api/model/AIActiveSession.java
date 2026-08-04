package io.github.mcpaimon.mcagents.api.model;

import java.time.Instant;

/**
 * The platform and model an account is currently talking to, mirroring a row of
 * the {@code ai_account_active_session} table.
 *
 * <p>Each account has at most one active session: selecting a new platform or
 * model replaces the previous selection rather than adding to it. Every prompt
 * the account sends is answered by the pair recorded here.</p>
 *
 * @param accountType The account type, for example {@code player} or {@code console}.
 * @param accountUuid The account's unique identifier within that type.
 * @param platformId  The id of the selected platform.
 * @param modelId     The identifier of the selected model.
 * @param createdAt   When the account first selected a session.
 * @param updatedAt   When the selection was last changed.
 */
public record AIActiveSession(
    String accountType,
    String accountUuid,
    int platformId,
    String modelId,
    Instant createdAt,
    Instant updatedAt
) {}
