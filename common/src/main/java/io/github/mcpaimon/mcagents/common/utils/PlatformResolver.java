package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Resolves the single AI platform MCAgents talks to, and remembers it.
 *
 * <p>OpenRouter is the only supported provider, so every account, session,
 * model, and log hangs off one stored row. Finding that row is a
 * lookup-or-create against the database, and the answer never changes while the
 * server runs — so it is resolved once and cached rather than queried on every
 * prompt.</p>
 *
 * <p>The base URL requests go to is not the stored one: it is
 * {@code openrouter.url} from config.yml, set with {@link #setUrl(String)} and
 * laid over the stored row each time the platform is resolved. The row is
 * created once and kept, so changing the setting and restarting is all it takes
 * to point MCAgents at another OpenRouter-compatible service, with no stored
 * data to migrate.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class PlatformResolver {

    /**
     * The display name the single supported AI platform is stored under.
     */
    public static final String OPENROUTER_NAME = "openrouter";

    /**
     * The base URL of the OpenRouter API, used when {@code openrouter.url} is
     * not set.
     */
    public static final String OPENROUTER_URL = "https://openrouter.ai/api/v1";

    /**
     * The store the platform row is read from and, on first run, written to.
     */
    private final IAIDatabase database;

    /**
     * The resolved row, once it is known. Volatile because workflow callbacks
     * resolve it from several threads.
     */
    private volatile AIPlatform openRouterPlatform;

    /**
     * The base URL requests go to, without a trailing slash. Volatile for the
     * same reason as the cached row.
     */
    private volatile String url = OPENROUTER_URL;

    /**
     * Builds a resolver over one storage backend.
     *
     * @param database The store the platform row lives in.
     */
    public PlatformResolver(IAIDatabase database) {
        this.database = database;
    }

    /**
     * Sets the base URL of the OpenRouter-compatible API every request goes to.
     *
     * @param url The base URL, such as {@code https://openrouter.ai/api/v1}. A
     *            trailing slash is stripped; {@code null} or blank restores
     *            {@link #OPENROUTER_URL}.
     */
    public void setUrl(String url) {
        this.url = normalize(url);
    }

    /**
     * Gets the base URL every request goes to.
     *
     * @return The configured base URL, without a trailing slash.
     */
    public String getUrl() {
        return this.url;
    }

    /**
     * Reports whether the base URL is anything other than OpenRouter's own.
     *
     * @return True when {@code openrouter.url} points somewhere else.
     */
    public boolean isCustomUrl() {
        return !OPENROUTER_URL.equals(this.url);
    }

    /**
     * Trims a configured URL and strips its trailing slashes, falling back to
     * {@link #OPENROUTER_URL} when nothing is left.
     *
     * @param url The configured value.
     * @return The URL to use.
     */
    static String normalize(String url) {
        String value = url == null ? "" : url.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value.isEmpty() ? OPENROUTER_URL : value;
    }

    /**
     * Resolves the OpenRouter platform, registering it on first use.
     *
     * <p>A second caller arriving before the first has finished may repeat the
     * lookup; both then see the same stored row, so the race costs one extra
     * query and nothing else.</p>
     *
     * @return A future completing with the stored OpenRouter platform, carrying
     *         the configured base URL.
     */
    public CompletableFuture<AIPlatform> openRouter() {
        return stored().thenApply(this::withUrl);
    }

    /**
     * Lays the configured base URL over a stored platform row.
     *
     * @param stored The row as stored.
     * @return The same row with {@link #getUrl()} as its URL.
     */
    private AIPlatform withUrl(AIPlatform stored) {
        String current = this.url;
        if (current.equals(stored.url())) {
            return stored;
        }
        return new AIPlatform(stored.id(), stored.displayName(), current, stored.createdAt(), stored.updatedAt());
    }

    /**
     * Looks up or creates the stored OpenRouter row, cached after the first answer.
     *
     * @return A future completing with the row as stored.
     */
    private CompletableFuture<AIPlatform> stored() {
        AIPlatform cached = this.openRouterPlatform;
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }
        return this.database.getAllPlatforms().thenCompose(platforms -> {
            Optional<AIPlatform> existing = platforms.stream()
                    .filter(p -> OPENROUTER_NAME.equalsIgnoreCase(p.displayName()))
                    .findFirst();
            if (existing.isPresent()) {
                this.openRouterPlatform = existing.get();
                return CompletableFuture.completedFuture(existing.get());
            }
            return this.database.createPlatform(OPENROUTER_NAME, OPENROUTER_URL).thenApply(created -> {
                this.openRouterPlatform = created;
                return created;
            });
        });
    }
}
