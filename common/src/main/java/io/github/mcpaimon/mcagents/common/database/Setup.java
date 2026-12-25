package io.github.mcpaimon.mcagents.common.database;

import io.github.mcpaimon.mcagents.common.Workers;

import java.util.concurrent.CompletableFuture;

/** Prepares a database before its first use, and again on the next use when that failed. */
final class Setup {

    private final Runnable work;
    private CompletableFuture<Void> latest;

    Setup(Runnable work) {
        this.work = work;
        done();
    }

    /** {@return a future that completes once the database is ready, and fails when this attempt did} */
    synchronized CompletableFuture<Void> done() {
        if (this.latest == null || this.latest.isCompletedExceptionally()) {
            this.latest = CompletableFuture.runAsync(this.work, Workers.POOL);
        }
        return this.latest;
    }

    /** {@return a future that completes when the latest attempt ended, whether it worked or not} */
    synchronized CompletableFuture<Void> ended() {
        return this.latest.handle((done, error) -> null);
    }
}
