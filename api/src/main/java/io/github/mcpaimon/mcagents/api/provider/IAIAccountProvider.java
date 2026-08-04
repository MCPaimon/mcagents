package io.github.mcpaimon.mcagents.api.provider;

/**
 * Describes an AI account owner that this module does not model itself.
 *
 * <p>MCAgents identifies an account by a type and a UUID rather than by a
 * player, so anything a third party plugin owns — a clan, a team, an NPC, a
 * region — can hold its own tokens, session, prompts, and logs. Implement this
 * interface and hand it to the workflow wherever a built-in {@code player} or
 * {@code console} account is accepted.</p>
 *
 * <p>Both values are read on every call and must stay stable for the lifetime
 * of the account they describe: together they are the key the stored data hangs
 * from.</p>
 */
public interface IAIAccountProvider {

    /**
     * Gets the account type this owner is stored under.
     *
     * @return The account type string, for example {@code player}, {@code console}, or {@code clan}.
     */
    String getAccountType();

    /**
     * Gets the identifier that distinguishes this owner from others of the same
     * type.
     *
     * @return The account UUID string, unique within the account type.
     */
    String getAccountUuid();
}
