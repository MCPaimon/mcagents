package io.github.mcpaimon.mcagents.bukkit.account;

import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Who a request runs as: a caller type and an identifier within it.
 *
 * <p>This is the one place the platform layer decides that question, and
 * everything downstream follows from it — which API key is spent, whose model
 * answers, and whose logs the conversation lands in. The rule is deliberately
 * about the kind of caller rather than about permissions:</p>
 *
 * <ul>
 *   <li>A {@link Player} is a {@code player} identified by their UUID, so they
 *       always spend the key they stored themselves. An operator is still a
 *       player: holding a permission node does not start spending the server's
 *       key.</li>
 *   <li>Everything else — the console, a command block, a remote sender — runs
 *       as the {@code server} and spends
 *       {@code server_openrouter_api_key}.</li>
 * </ul>
 *
 * <p>An administrative action a plugin performs for the server, rather than for
 * whoever triggered it, asks for {@link #server()} directly instead of deriving
 * an identity from the sender.</p>
 *
 * <p>The server's identifier is derived from its type rather than hardcoded, so
 * it is the same on every start and the server's session, prompts, and logs keep
 * hanging off one identity.</p>
 */
public final class CallerIdentity {

    /**
     * The server itself: the console, administrative actions, and anything else
     * acting on the server's own behalf.
     */
    public static final CallerIdentity SERVER = new CallerIdentity(
            MCAgentsProvider.CALLER_TYPE_SERVER,
            UUID.nameUUIDFromBytes(("mcagents:" + MCAgentsProvider.CALLER_TYPE_SERVER).getBytes(StandardCharsets.UTF_8)));

    /**
     * The caller type this identity runs as.
     */
    private final String type;

    /**
     * The identifier distinguishing this caller from every other of its type.
     */
    private final UUID id;

    /**
     * Constructs one identity.
     *
     * @param type The caller type.
     * @param id   The identifier within that type.
     */
    private CallerIdentity(String type, UUID id) {
        this.type = type;
        this.id = id;
    }

    /**
     * Resolves the identity a command sender runs as.
     *
     * @param sender The sender running the command.
     * @return The player's own identity, or the server's for every other sender.
     */
    public static CallerIdentity of(CommandSender sender) {
        return (sender instanceof Player player) ? player(player.getUniqueId()) : SERVER;
    }

    /**
     * Builds the identity of one player.
     *
     * @param playerUuid The player's UUID.
     * @return The player's identity.
     */
    public static CallerIdentity player(UUID playerUuid) {
        return new CallerIdentity(MCAgentsProvider.CALLER_TYPE_PLAYER, playerUuid);
    }

    /**
     * Gets the identity everything running for the server shares.
     *
     * @return The server's identity.
     */
    public static CallerIdentity server() {
        return SERVER;
    }

    /**
     * Gets the caller type this identity runs as.
     *
     * @return The caller type, for example {@code player} or {@code server}.
     */
    public String type() {
        return this.type;
    }

    /**
     * Gets the identifier this caller's session, prompts, and logs hang off.
     *
     * @return The identifier.
     */
    public UUID id() {
        return this.id;
    }

    /**
     * Gets the identifier as the string the provider takes.
     *
     * @return The identifier in its textual form.
     */
    public String uuid() {
        return this.id.toString();
    }

    /**
     * Reports whether this identity runs as the server, and therefore spends
     * the configured server key.
     *
     * @return True for the server identity.
     */
    public boolean isServer() {
        return MCAgentsProvider.CALLER_TYPE_SERVER.equalsIgnoreCase(this.type);
    }
}
