package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves that {@code openrouter.url} is laid over the stored platform row: the
 * default when unset, the configured URL otherwise, and a change applies to the
 * next resolve without touching storage.
 */
class PlatformResolverTest {

    /**
     * A store holding platform rows in memory; every other call fails.
     */
    private static IAIDatabase store(List<AIPlatform> rows) {
        return (IAIDatabase) Proxy.newProxyInstance(
                IAIDatabase.class.getClassLoader(),
                new Class<?>[]{IAIDatabase.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAllPlatforms" -> CompletableFuture.completedFuture(List.copyOf(rows));
                    case "createPlatform" -> {
                        AIPlatform created = new AIPlatform(rows.size() + 1, (String) args[0], (String) args[1], null, null);
                        rows.add(created);
                        yield CompletableFuture.completedFuture(created);
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void usesOpenRouterByDefault() {
        List<AIPlatform> rows = new ArrayList<>();
        PlatformResolver resolver = new PlatformResolver(store(rows));

        assertEquals(PlatformResolver.OPENROUTER_URL, resolver.openRouter().join().url());
        assertEquals(PlatformResolver.OPENROUTER_URL, rows.get(0).url());
        assertFalse(resolver.isCustomUrl());
    }

    @Test
    void laysConfiguredUrlOverStoredRow() {
        List<AIPlatform> rows = new ArrayList<>(List.of(
                new AIPlatform(7, "openrouter", PlatformResolver.OPENROUTER_URL, null, null)));
        PlatformResolver resolver = new PlatformResolver(store(rows));
        resolver.setUrl(" https://ai.example.com/v1/ ");

        AIPlatform platform = resolver.openRouter().join();

        assertEquals(7, platform.id());
        assertEquals("https://ai.example.com/v1", platform.url());
        assertEquals(PlatformResolver.OPENROUTER_URL, rows.get(0).url());
        assertTrue(resolver.isCustomUrl());
    }

    @Test
    void appliesChangeToCachedRowAndBlankRestoresDefault() {
        PlatformResolver resolver = new PlatformResolver(store(new ArrayList<>()));
        resolver.openRouter().join();

        resolver.setUrl("http://localhost:8080/api/v1");
        assertEquals("http://localhost:8080/api/v1", resolver.openRouter().join().url());

        resolver.setUrl("  ");
        assertEquals(PlatformResolver.OPENROUTER_URL, resolver.openRouter().join().url());
        resolver.setUrl(null);
        assertEquals(PlatformResolver.OPENROUTER_URL, resolver.getUrl());
    }
}
