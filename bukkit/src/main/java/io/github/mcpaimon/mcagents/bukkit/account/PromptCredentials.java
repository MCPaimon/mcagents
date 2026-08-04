package io.github.mcpaimon.mcagents.bukkit.account;

import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.plugin.Plugin;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Resolves the credential a prompt runs with, from whichever source owns it.
 *
 * <p>There are two sources and one rule for choosing between them: the console
 * and the tester read their model and token from {@code config.yml} on every
 * prompt, and everyone else uses the token they stored themselves with
 * {@code /ai token set} plus the model their active session selected. Players
 * therefore always spend their own token — the configured credential is never
 * a fallback for one of them.</p>
 */
public final class PromptCredentials {

    /**
     * Prevents instantiation: this class is a holder of static resolution helpers.
     */
    private PromptCredentials() {
    }

    /**
     * Resolves the credential for one account.
     *
     * @param plugin      The plugin whose configuration holds the console and tester credentials.
     * @param provider    The provider stored credentials are read through.
     * @param accountType The account type the prompt runs as.
     * @param accountUuid The account's unique identifier within that type.
     * @return A future completing with the credential, or empty when it cannot be resolved.
     */
    public static CompletableFuture<Optional<MCAgentsProvider.AICredential>> resolve(
            Plugin plugin, MCAgentsProvider provider, String accountType, String accountUuid) {

        ConfiguredAccount configured = configuredAccount(accountType);
        if (configured != null) {
            return CompletableFuture.completedFuture(configured.credential(plugin.getConfig()));
        }
        return provider.resolveCredential(accountType, accountUuid);
    }

    /**
     * Builds the message shown when an account's credential cannot be resolved.
     *
     * @param accountType The account type the prompt runs as.
     * @return The hint telling that account how to fix it.
     */
    public static String missingMessage(String accountType) {
        ConfiguredAccount configured = configuredAccount(accountType);
        if (configured != null) {
            return configured.missingCredentialMessage();
        }
        return "No AI model is selected. Use '/ai active set <model>' first.";
    }

    /**
     * Matches an account type to the configured account that owns it.
     *
     * @param accountType The account type to match.
     * @return The configured account, or null when the type stores its own credential.
     */
    private static ConfiguredAccount configuredAccount(String accountType) {
        if (ConfiguredAccount.CONSOLE.accountType().equalsIgnoreCase(accountType)) {
            return ConfiguredAccount.CONSOLE;
        }
        if (ConfiguredAccount.TESTER.accountType().equalsIgnoreCase(accountType)) {
            return ConfiguredAccount.TESTER;
        }
        return null;
    }
}
