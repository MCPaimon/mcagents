package io.github.mcpaimon.mcagents.common.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.api.database.SelectedModel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins what every storage backend promises, run on SQLite because it needs no server. */
class DatabaseContractTest {

    @TempDir
    File folder;

    private final Account account = new Account("player", UUID.randomUUID());
    private AgentDatabase database;
    private int platform;

    @BeforeEach
    void open() {
        this.database = JdbcAgentDatabase.sqlite(new File(this.folder, "agents.db"));
        this.platform = this.database.platformId("openrouter", "https://openrouter.ai/api/v1").join();
    }

    @AfterEach
    void close() {
        this.database.close().join();
    }

    @Test
    void aPlatformIsFoundAgain() {
        assertEquals(this.platform, this.database.platformId("openrouter", "https://elsewhere").join());
        assertEquals(List.of(new AiPlatform(this.platform, "openrouter", "https://openrouter.ai/api/v1")), this.database.platforms().join());
    }

    @Test
    void aModelRegisteredTwiceIsListedOnce() {
        this.database.addModel(this.platform, "a/one").join();
        this.database.addModel(this.platform, "a/one").join();
        this.database.addModel(this.platform, "b/two").join();
        assertEquals(List.of("a/one", "b/two"),
                this.database.models(this.platform).join().stream().sorted().toList());
    }

    @Test
    void savingAKeyReplacesTheEarlierOne() {
        assertTrue(this.database.key(this.account, this.platform).join().isEmpty());
        this.database.saveKey(this.account, this.platform, "first").join();
        this.database.saveKey(this.account, this.platform, "second").join();
        assertEquals("second", this.database.key(this.account, this.platform).join().orElseThrow());
    }

    @Test
    void selectingAModelReplacesTheEarlierOne() {
        this.database.addModel(this.platform, "a/one").join();
        this.database.addModel(this.platform, "b/two").join();
        assertTrue(this.database.selectedModel(this.account).join().isEmpty());
        this.database.selectModel(this.account, this.platform, "a/one").join();
        this.database.selectModel(this.account, this.platform, "b/two").join();
        assertEquals(new SelectedModel(this.platform, "b/two"), this.database.selectedModel(this.account).join().orElseThrow());
    }

    @Test
    void choosingAModeReplacesTheEarlierOne() {
        assertTrue(this.database.mode(this.account).join().isEmpty());
        this.database.saveMode(this.account, AgentMode.MANUAL).join();
        this.database.saveMode(this.account, AgentMode.AGENTIC).join();
        assertEquals(AgentMode.AGENTIC, this.database.mode(this.account).join().orElseThrow());
        assertTrue(this.database.mode(new Account("player", UUID.randomUUID())).join().isEmpty());
    }

    @Test
    void eachLimitIsKeptByItselfAndReplaced() {
        assertEquals(Map.of(), this.database.limits(this.account).join());
        this.database.saveLimit(this.account, AgentLimit.SLAVES, 3).join();
        this.database.saveLimit(this.account, AgentLimit.SLAVES, AgentLimit.UNLIMITED).join();
        this.database.saveLimit(this.account, AgentLimit.ITERATIONS, 7).join();
        assertEquals(Map.of(AgentLimit.SLAVES, AgentLimit.UNLIMITED, AgentLimit.ITERATIONS, 7), this.database.limits(this.account).join());
        assertEquals(Map.of(), this.database.limits(new Account("player", UUID.randomUUID())).join());
    }

    @Test
    void aPromptIsNeverOverwrittenAndItsToolsCanChange() {
        this.database.addPrompt(this.account, new SavedPrompt("b", "text", List.of("one", "two"))).join();
        this.database.addPrompt(this.account, new SavedPrompt("b", "other", List.of())).join();
        this.database.addPrompt(this.account, new SavedPrompt("a", "first", null)).join();
        assertEquals("text", this.database.prompt(this.account, "b").join().orElseThrow().prompt());
        assertEquals(List.of("a", "b"),
                this.database.prompts(this.account).join().stream().map(SavedPrompt::id).toList());
        assertEquals(List.of(), this.database.prompt(this.account, "a").join().orElseThrow().tools());
        assertEquals(List.of("one", "two"), this.database.prompt(this.account, "b").join().orElseThrow().tools());

        assertTrue(this.database.updatePromptTools(this.account, "b", List.of("three")).join());
        assertEquals(List.of("three"), this.database.prompt(this.account, "b").join().orElseThrow().tools());
        assertFalse(this.database.updatePromptTools(this.account, "missing", List.of("three")).join());
        assertTrue(this.database.prompt(new Account("player", UUID.randomUUID()), "b").join().isEmpty());
    }

    @Test
    void aPromptCanBeChangedAndDeleted() {
        SavedPrompt changed = new SavedPrompt("b", "new", List.of("one"));
        assertFalse(this.database.updatePrompt(this.account, changed).join());
        this.database.addPrompt(this.account, new SavedPrompt("b", "text", List.of())).join();
        assertTrue(this.database.updatePrompt(this.account, changed).join());
        assertEquals(changed, this.database.prompt(this.account, "b").join().orElseThrow());
        assertFalse(this.database.deletePrompt(new Account("player", UUID.randomUUID()), "b").join());
        assertTrue(this.database.deletePrompt(this.account, "b").join());
        assertFalse(this.database.deletePrompt(this.account, "b").join());
    }

    @Test
    void aModelGoesWithTheChoicesOfItButNotWithItsConversations() {
        this.database.addModel(this.platform, "a/typo").join();
        this.database.addModel(this.platform, "a/used").join();
        this.database.selectModel(this.account, this.platform, "a/typo").join();
        this.database.addLog(this.account, this.platform, "a/used", "User: hi", 7).join();
        assertTrue(this.database.removeModel(this.platform, "a/typo").join());
        assertFalse(this.database.removeModel(this.platform, "a/typo").join());
        assertTrue(this.database.selectedModel(this.account).join().isEmpty());
        assertFalse(this.database.removeModel(this.platform, "a/used").join());
        assertTrue(this.database.models(this.platform).join().contains("a/used"));
    }

    @Test
    void aLogOfAnAccountWithAKeyIsSaved() throws SQLException {
        this.database.addModel(this.platform, "a/one").join();
        this.database.saveKey(this.account, this.platform, "key").join();
        this.database.addLog(this.account, this.platform, "a/one", "User: hi", 7).join();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + new File(this.folder, "agents.db"));
             ResultSet row = connection.createStatement().executeQuery("SELECT chat_history, token_total_usage FROM ai_log")) {
            assertTrue(row.next());
            assertEquals("User: hi", row.getString(1));
            assertEquals(7, row.getInt(2));
        }
    }

    @Test
    void aLogOfAnAccountWithoutAKeyIsSaved() {
        this.database.addModel(this.platform, "a/one").join();
        this.database.addLog(this.account, this.platform, "a/one", "User: hi", 7).join();
        assertEquals("", this.database.key(this.account, this.platform).join().orElse(""));

        this.database.saveKey(this.account, this.platform, "key").join();
        this.database.addLog(this.account, this.platform, "a/one", "User: hi", 7).join();
        assertEquals("key", this.database.key(this.account, this.platform).join().orElseThrow());
    }

    @Test
    void everySqliteConnectionChecksForeignKeys() throws SQLException {
        HikariConfig config = JdbcAgentDatabase.sqliteConfig(new File(this.folder, "other.db"));
        config.setMaximumPoolSize(2);
        try (HikariDataSource pool = new HikariDataSource(config);
             Connection first = pool.getConnection(); Connection second = pool.getConnection()) {
            for (Connection connection : List.of(first, second)) {
                try (ResultSet row = connection.createStatement().executeQuery("PRAGMA foreign_keys")) {
                    assertEquals(1, row.getInt(1));
                }
            }
        }
    }
}
