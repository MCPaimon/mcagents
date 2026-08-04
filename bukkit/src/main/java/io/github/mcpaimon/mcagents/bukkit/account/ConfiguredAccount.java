package io.github.mcpaimon.mcagents.bukkit.account;

import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.configuration.file.FileConfiguration;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/**
 * An account whose credential lives in {@code config.yml} rather than in the
 * database: the server console and the automated tester.
 *
 * <p>Neither is a player, so neither can run {@code /ai token set}. They used to
 * be given a database account seeded from the configuration at startup, which
 * meant their token was copied into storage and a stale copy survived every
 * later edit of {@code config.yml}. Instead the model and token are read from
 * the {@code <type>.model} and {@code <type>.token} keys each time a prompt
 * runs, so the file is the single source of truth and no console token is ever
 * persisted.</p>
 *
 * <p>The identifier is derived from the account type, so it is stable across
 * restarts without being a hardcoded UUID, and the console's session and logs
 * keep hanging off one identity.</p>
 */
public final class ConfiguredAccount {

    /**
     * The server console, whose credential is the {@code console} section.
     */
    public static final ConfiguredAccount CONSOLE = new ConfiguredAccount("console");

    /**
     * The automated {@code /ai tester} account, whose credential is the
     * {@code tester} section. It is deliberately separate from the console so a
     * test run never spends the console's token.
     */
    public static final ConfiguredAccount TESTER = new ConfiguredAccount("tester");

    /**
     * The account type this identity is stored under.
     */
    private final String accountType;

    /**
     * The identifier distinguishing this account from every other, derived from
     * the account type so it stays the same on every server start.
     */
    private final UUID id;

    /**
     * Constructs one configured identity.
     *
     * @param accountType The account type, which also names its configuration section.
     */
    private ConfiguredAccount(String accountType) {
        this.accountType = accountType;
        this.id = UUID.nameUUIDFromBytes(("mcagents:" + accountType).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Gets the account type this identity is stored under.
     *
     * @return The account type, for example {@code console}.
     */
    public String accountType() {
        return this.accountType;
    }

    /**
     * Gets the identifier this account's session, prompts, and logs hang off.
     *
     * @return The derived, stable account identifier.
     */
    public UUID id() {
        return this.id;
    }

    /**
     * Reads this account's credential from the plugin configuration.
     *
     * <p>Called on every prompt rather than cached, so an operator who edits
     * {@code config.yml} and reloads the plugin gets the new model or token
     * without a database change.</p>
     *
     * @param config The plugin configuration to read from.
     * @return The credential, or empty when the model or the token is missing.
     */
    public Optional<MCAgentsProvider.AICredential> credential(FileConfiguration config) {
        String modelId = config.getString(this.accountType + ".model");
        String token = config.getString(this.accountType + ".token");
        if (isBlank(modelId) || isBlank(token)) {
            return Optional.empty();
        }
        return Optional.of(new MCAgentsProvider.AICredential(this.accountType, this.id.toString(), modelId, token));
    }

    /**
     * Builds the message shown when this account's configuration is incomplete.
     *
     * @return An operator-facing hint naming the keys that must be set.
     */
    public String missingCredentialMessage() {
        return "The '" + this.accountType + "' section in config.yml is incomplete. Set "
                + this.accountType + ".model and " + this.accountType + ".token.";
    }

    /**
     * Reports whether a configured value is missing or empty.
     *
     * @param value The value to check.
     * @return True when the value is null or contains only whitespace.
     */
    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
