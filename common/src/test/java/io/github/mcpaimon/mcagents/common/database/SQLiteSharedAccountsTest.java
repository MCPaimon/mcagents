package io.github.mcpaimon.mcagents.common.database;

import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.common.database.sqlite.MCAgentsSQLite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the SQLite backend against a real file to prove it creates the shared
 * {@code accounts} table, keys every account row to it, and inserts the
 * account before the first write.
 */
class SQLiteSharedAccountsTest {

    @TempDir
    Path folder;

    private MCAgentsSQLite database;

    @BeforeEach
    void open() {
        this.database = new MCAgentsSQLite(file());
        this.database.initialize().join();
    }

    @AfterEach
    void close() {
        this.database.close().join();
    }

    @Test
    void createsTheSharedAccountsTableAndNoAccountProperty() throws SQLException {
        Set<String> tables = new HashSet<>();
        try (Connection conn = connect(); Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'")) {
            while (rs.next()) {
                tables.add(rs.getString("name"));
            }
        }
        assertTrue(tables.contains("accounts"), tables.toString());
        assertFalse(tables.contains("account_property"), tables.toString());
    }

    @Test
    void everyAccountKeyedTableReferencesAccounts() throws SQLException {
        for (String table : new String[] {"ai_accounts", "ai_log", "ai_account_active_session", "ai_prompts"}) {
            Set<String> referenced = new HashSet<>();
            try (Connection conn = connect(); Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("PRAGMA foreign_key_list(" + table + ")")) {
                while (rs.next()) {
                    referenced.add(rs.getString("table") + "." + rs.getString("from") + "->" + rs.getString("to"));
                }
            }
            assertTrue(referenced.contains("accounts.account_type->account_type"), table + " " + referenced);
            assertTrue(referenced.contains("accounts.account_uuid->account_uuid"), table + " " + referenced);
        }
    }

    @Test
    void insertsTheAccountBeforeEveryAccountKeyedWrite() throws SQLException {
        AIPlatform platform = this.database.createPlatform("OpenRouter", "https://openrouter.ai").join();
        this.database.createModel(platform.id(), "model").join();

        String key = UUID.randomUUID().toString();
        String session = UUID.randomUUID().toString();
        String prompt = UUID.randomUUID().toString();
        this.database.createOrUpdateAccount("player", key, platform.id(), "token").join();
        this.database.insertLog("player", key, platform.id(), "model", "[]", 1).join();
        this.database.setActiveSession("player", session, platform.id(), "model").join();
        this.database.createPrompt("player", prompt, "id", "text", "").join();

        for (String uuid : new String[] {key, session, prompt}) {
            assertEquals(1, countAccounts(uuid), uuid);
        }
    }

    @Test
    void reusesAnAccountsTableAnotherPluginCreated() throws SQLException {
        String uuid = UUID.randomUUID().toString();
        this.database.createPrompt("player", uuid, "id", "text", "").join();
        this.database.close().join();

        // A second start, as when MCMultiverse or MCRealm created the table first.
        this.database = new MCAgentsSQLite(file());
        this.database.initialize().join();
        this.database.createPrompt("player", uuid, "other", "text", "").join();

        assertEquals(1, countAccounts(uuid));
        assertEquals(2, this.database.getPromptsByAccount("player", uuid).join().size());
    }

    private int countAccounts(String uuid) throws SQLException {
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM accounts WHERE account_type = ? AND account_uuid = ?")) {
            ps.setString(1, "player");
            ps.setString(2, uuid);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private File file() {
        return new File(this.folder.toFile(), "agents.db");
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + file().getAbsolutePath());
    }
}
