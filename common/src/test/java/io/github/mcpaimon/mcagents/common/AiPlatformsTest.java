package io.github.mcpaimon.mcagents.common;

import io.github.mcpaimon.mcagents.common.database.JdbcAgentDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A model goes to the provider it names, and a key only ever to the address it was stored for. */
class AiPlatformsTest {

    @TempDir
    File folder;

    private static ProviderSettings settings(String url) {
        return new ProviderSettings(url, "", Map.of(), 5, 120);
    }

    @Test
    void usesOpenRouterWhenNoAddressIsSet() {
        for (String blank : new String[] {null, "", "  "}) {
            assertEquals(ProviderSettings.DEFAULT_URL, settings(blank).url());
        }
    }

    @Test
    void aCustomAddressIsUsedWithoutItsTrailingSlash() {
        assertEquals("https://ai.example.com/v1", settings(" https://ai.example.com/v1/ ").url());
    }

    @Test
    void aModelNamesItsProvider() {
        JdbcAgentDatabase database = JdbcAgentDatabase.sqlite(new File(this.folder, "agents.db"));
        AiPlatforms platforms = new AiPlatforms(database, "https://ai.example.com/v1");
        platforms.add("OpenAI", "https://api.openai.com/v1/").join();
        platforms.addModel("a/one:free").join();
        platforms.addModel("openai:Gpt-5").join();
        platforms.addModel("llama3:8b").join();

        // Another server that shares the database.
        AiPlatforms elsewhere = new AiPlatforms(database, "https://ai.example.com/v1");
        AiPlatforms.Target target = elsewhere.resolve("openai:Gpt-5").join();
        assertEquals("https://api.openai.com/v1", target.platform().url());
        assertEquals("Gpt-5", target.model());
        for (String model : List.of("a/one:free", "llama3:8b", "openai/gpt:x")) {
            assertEquals("https://ai.example.com/v1", elsewhere.resolve(model).join().platform().url());
            assertEquals(model, elsewhere.resolve(model).join().model());
        }
        assertEquals(Set.of("a/one:free", "llama3:8b", "openai:Gpt-5"), Set.copyOf(elsewhere.models().join()));
        database.close().join();
    }

    @Test
    void aProviderIsNeverReplacedAndNeedsASafeAddress() {
        JdbcAgentDatabase database = JdbcAgentDatabase.sqlite(new File(this.folder, "agents.db"));
        AiPlatforms platforms = new AiPlatforms(database, ProviderSettings.DEFAULT_URL);
        platforms.add("local", "http://localhost:11434/v1").join();
        for (String[] refused : new String[][] {{"local", "https://evil.example.com"}, {"openrouter", "https://evil.example.com"},
                {"plain", "http://ai.example.com"}, {"a:b", "https://ai.example.com"}, {"", "https://ai.example.com"}}) {
            assertThrows(CompletionException.class, () -> platforms.add(refused[0], refused[1]).join());
        }
        assertEquals("http://localhost:11434/v1", platforms.named("local").join().url());
        assertThrows(CompletionException.class, () -> platforms.named("nobody").join());
        database.close().join();
    }
}
