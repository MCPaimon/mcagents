package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Decides which OpenRouter API key a request runs on, from the caller's type.
 *
 * <p>MCAgents never assumes whose key is being spent. Every request names who
 * is asking — a {@code player}, a {@code guild}, the {@code server} itself, or
 * a type some other plugin invented — and this class turns that name into a
 * key:</p>
 *
 * <ul>
 *   <li>{@value #PLAYER} — the key that player stored with
 *       {@code /agents token}.</li>
 *   <li>{@value #GUILD} — the key stored for that guild, read exactly the same
 *       way, under the guild's own identifier.</li>
 *   <li>{@value #SERVER} — the key from {@code server_openrouter_api_key} in
 *       {@code config.yml}. Everything the server itself runs resolves here:
 *       the console, an operator command acting for the server, an
 *       administrative action, and any scheduled or automated work.</li>
 * </ul>
 *
 * <p><strong>Extensible by design.</strong> A caller type nobody registered
 * reads the key stored under its own type and identifier, so a new kind of
 * owner — a party, a town, a Discord guild — works without a change here as
 * soon as its key is stored the ordinary way. A type that needs a key from
 * somewhere else (another plugin's storage, an environment variable, a remote
 * vault) registers a source of its own through
 * {@link MCAgentsProvider#registerCallerType(String, MCAgentsProvider.ApiKeySource)}
 * and takes over that name.</p>
 *
 * <p>Resolution never fails: a missing key, an unknown owner, or a source that
 * throws all resolve to an empty string, which callers report as "no API key"
 * rather than as a crash mid-prompt.</p>
 *
 * <p><strong>Internal.</strong> This class sits behind {@link MCAgentsProvider}
 * like the rest of {@code common.utils}; no module outside {@code common} may
 * name it, and {@code ArchitectureBoundaryTest} enforces that.</p>
 */
public final class ApiKeyResolver {

    /**
     * The caller type of a single player, who spends the key they stored
     * themselves.
     */
    public static final String PLAYER = "player";

    /**
     * The caller type of a guild, which spends the key stored for the guild
     * rather than one belonging to any of its members.
     */
    public static final String GUILD = "guild";

    /**
     * The caller type of the server itself: the console, operator and
     * administrative actions, and anything else running on the server's own
     * behalf. It spends {@code server_openrouter_api_key}.
     */
    public static final String SERVER = "server";

    /**
     * The source every caller type falls back to: the key the owner stored
     * under its own type and identifier.
     */
    private final MCAgentsProvider.ApiKeySource storedKeys;

    /**
     * The source registered for each caller type, keyed by the lower-cased type
     * name. Concurrent because a plugin may register a type while requests are
     * already being answered.
     */
    private final Map<String, MCAgentsProvider.ApiKeySource> sources = new ConcurrentHashMap<>();

    /**
     * The key everything running as the server spends, read from
     * {@code config.yml} by the platform layer. Blank until it is set, which
     * simply means the server has no key of its own.
     */
    private volatile String serverApiKey = "";

    /**
     * Builds the resolver around the store that holds owner keys.
     *
     * @param storedKeys The source reading the key an owner stored itself; it
     *                   backs {@value #PLAYER}, {@value #GUILD}, and every
     *                   caller type nobody registered a source for.
     */
    public ApiKeyResolver(MCAgentsProvider.ApiKeySource storedKeys) {
        this.storedKeys = storedKeys;
        this.sources.put(PLAYER, storedKeys);
        this.sources.put(GUILD, storedKeys);
        // Read through the field rather than captured, so a later configuration
        // reload takes effect on the next request without re-registering.
        this.sources.put(SERVER, (callerType, callerId) -> CompletableFuture.completedFuture(this.serverApiKey));
    }

    /**
     * Sets the key everything running as the server spends.
     *
     * @param apiKey The configured server key; null or blank leaves the server
     *               without one.
     */
    public void setServerApiKey(String apiKey) {
        this.serverApiKey = (apiKey == null) ? "" : apiKey.trim();
    }

    /**
     * Gets the key everything running as the server spends.
     *
     * @return The configured server key, blank when none is configured.
     */
    public String getServerApiKey() {
        return this.serverApiKey;
    }

    /**
     * Registers where one caller type's keys come from.
     *
     * <p>The three built-in types are registered already; supplying one of them
     * again replaces it, which is how a plugin that owns guilds can serve guild
     * keys from its own store instead of from MCAgents storage.</p>
     *
     * @param callerType The caller type this source answers for, matched case insensitively.
     * @param source     The source resolving that type's key.
     * @return True when the type was new, false when an existing source was replaced.
     */
    public boolean register(String callerType, MCAgentsProvider.ApiKeySource source) {
        if (callerType == null || callerType.isBlank() || source == null) {
            return false;
        }
        return this.sources.put(normalize(callerType), source) == null;
    }

    /**
     * Reports whether a caller type runs as the server, and therefore spends
     * the configured server key rather than a stored one.
     *
     * @param callerType The caller type to test.
     * @return True when the type is {@value #SERVER}.
     */
    public static boolean isServer(String callerType) {
        return callerType != null && SERVER.equalsIgnoreCase(callerType.trim());
    }

    /**
     * Resolves the API key one caller's request runs on.
     *
     * @param callerType The type of the caller; blank is treated as {@value #PLAYER}.
     * @param callerId   The caller's identifier within that type.
     * @return A future completing with the key, blank when the caller has none.
     */
    public CompletableFuture<String> resolve(String callerType, String callerId) {
        String type = AccountManager.normalize(callerType);
        MCAgentsProvider.ApiKeySource source = this.sources.getOrDefault(normalize(type), this.storedKeys);
        try {
            return source.resolve(type, callerId)
                    .thenApply(key -> (key == null) ? "" : key)
                    .exceptionally(e -> "");
        } catch (RuntimeException e) {
            // A source that throws outright must not take the request with it.
            return CompletableFuture.completedFuture("");
        }
    }

    /**
     * Lower-cases a caller type so registration and lookup agree however the
     * caller spelled it.
     *
     * @param callerType The caller type to normalize.
     * @return The lower-cased, trimmed type name.
     */
    private static String normalize(String callerType) {
        return callerType.trim().toLowerCase(Locale.ROOT);
    }
}
