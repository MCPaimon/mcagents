package io.github.mcpaimon.mcagents.api.model;

import java.time.Instant;

/**
 * One account's stored credential for a single AI platform, mirroring a row of
 * the {@code ai_accounts} table.
 *
 * <p>An account is identified by a type and a UUID rather than by a player
 * alone, so a player, the console, and any third party owner described through
 * {@code IAIAccountProvider} all fit the same shape. One account holds one row
 * per platform it has a token for.</p>
 *
 * @param accountType The account type, for example {@code player} or {@code console}.
 * @param accountUuid The account's unique identifier within that type.
 * @param platformId  The id of the platform this token authorizes.
 * @param token       The encrypted API token; it is never stored in plain text.
 * @param createdAt   When the account first stored a token for this platform.
 * @param updatedAt   When the token was last replaced.
 */
public record AIAccount(
    String accountType,
    String accountUuid,
    int platformId,
    String token,
    Instant createdAt,
    Instant updatedAt
) {}
