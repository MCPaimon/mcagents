package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.AiPlatforms;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Keeps the OpenRouter key and model of the server at hand for plugins that ask without waiting. It
 * reads them again in the background, so a change another server made arrives here too.
 */
public final class ServerAccess {

    private static final long FRESH_NANOS = TimeUnit.SECONDS.toNanos(30);

    private record Values(String key, String model) {
    }

    private final AccountStore accounts;
    private final AiPlatforms platforms;
    private final Logger logger;
    private volatile Values values = new Values("", "");
    private volatile long readAt;

    /**
     * Creates the access and follows every change made on this server.
     *
     * @param accounts  The key and the model of the server.
     * @param platforms The provider of each model.
     * @param logger    Where a failed read is reported.
     */
    public ServerAccess(AccountStore accounts, AiPlatforms platforms, Logger logger) {
        this.accounts = accounts;
        this.platforms = platforms;
        this.logger = logger;
        accounts.onServerChange(this::refresh);
    }

    /** {@return the OpenRouter key of the server, blank when it has none} */
    public String key() {
        return current().key();
    }

    /** {@return the model of the server, blank when it is one of another provider than OpenRouter} */
    public String model() {
        return current().model();
    }

    /**
     * Reads the key and the model again.
     *
     * @return A future that completes when they are read, or when reading failed and the old ones stay.
     */
    public CompletableFuture<Void> refresh() {
        this.readAt = System.nanoTime();
        return this.platforms.named("").thenCompose(openRouter -> this.accounts.storedKey(ToolCaller.SERVER, openRouter))
                .thenCombine(this.accounts.model(ToolCaller.SERVER).thenCompose(this::ofOpenRouter), Values::new)
                .thenAccept(read -> this.values = read)
                .exceptionally(error -> {
                    this.logger.warning("Could not read the AI key and model of the server: " + error.getMessage());
                    return null;
                });
    }

    private Values current() {
        if (System.nanoTime() - this.readAt > FRESH_NANOS) {
            refresh();
        }
        return this.values;
    }

    private CompletableFuture<String> ofOpenRouter(String model) {
        return model.isBlank() ? CompletableFuture.completedFuture("")
                : this.platforms.resolve(model).thenApply(target -> target.platform().isOpenRouter() ? model : "");
    }
}
