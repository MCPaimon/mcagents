package io.github.mcpaimon.mcagents.common;

import io.github.mcpaimon.mcagents.common.database.JdbcAgentDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The configured address changes where calls go, never which stored platform the data belongs to. */
class OpenRouterPlatformTest {

    @TempDir
    File folder;

    private static ProviderSettings settings(String url) {
        return new ProviderSettings(url, "", Map.of(), 5, 120);
    }

    @Test
    void usesOpenRouterWhenNoAddressIsSet() {
        for (String blank : new String[] {null, "", "  "}) {
            assertEquals(ProviderSettings.DEFAULT_URL, settings(blank).url());
            assertFalse(settings(blank).isCustomUrl());
        }
    }

    @Test
    void aCustomAddressIsUsedWithoutItsTrailingSlash() {
        assertEquals("https://ai.example.com/v1", settings(" https://ai.example.com/v1/ ").url());
        assertTrue(settings("https://ai.example.com/v1").isCustomUrl());
    }

    @Test
    void theStoredPlatformAndItsModelsAreFoundAgain() {
        JdbcAgentDatabase database = JdbcAgentDatabase.sqlite(new File(this.folder, "agents.db"));
        OpenRouterPlatform first = new OpenRouterPlatform(database);
        first.addModel("a/one").join();

        OpenRouterPlatform second = new OpenRouterPlatform(database);
        assertEquals(first.id().join(), second.id().join());
        assertEquals(List.of("a/one"), second.models().join());
        database.close().join();
    }
}
