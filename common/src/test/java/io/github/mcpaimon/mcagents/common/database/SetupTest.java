package io.github.mcpaimon.mcagents.common.database;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SetupTest {

    @Test
    void aFailedSetupRunsAgainAndAGoodOneDoesNot() {
        AtomicInteger runs = new AtomicInteger();
        Setup setup = new Setup(() -> {
            if (runs.incrementAndGet() == 1) {
                throw new IllegalStateException("The database is down.");
            }
        });
        setup.ended().join();
        setup.done().join();
        setup.done().join();
        assertEquals(2, runs.get());
    }
}
