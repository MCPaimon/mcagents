package io.github.mcpaimon.mcagents.common.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.common.MCLibsProvider;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.api.database.SelectedModel;
import io.github.mcpaimon.mcagents.common.Workers;
import io.github.mcpaimon.mcagents.common.prompt.ToolNames;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Stores everything in SQLite, MySQL or PostgreSQL. */
public final class JdbcAgentDatabase implements AgentDatabase {

    private static final String OF_ACCOUNT = " WHERE account_type = ? AND account_uuid = ?";

    private final SqlDialect dialect;
    private final HikariDataSource pool;
    /** Completes once the tables exist; every call waits for it. */
    private final Setup setup;

    private JdbcAgentDatabase(SqlDialect dialect, HikariConfig config) {
        this.dialect = dialect;
        this.pool = new HikariDataSource(config);
        this.setup = new Setup(this::createTables);
    }

    /**
     * Opens a SQLite file, creating it and its folder when they are missing.
     *
     * @param file The database file.
     * @return The database.
     */
    public static JdbcAgentDatabase sqlite(File file) {
        // SQLite creates the file, but not the folder it is in.
        file.getAbsoluteFile().getParentFile().mkdirs();
        return new JdbcAgentDatabase(SqlDialect.SQLITE, sqliteConfig(file));
    }

    static HikariConfig sqliteConfig(File file) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:sqlite:" + file.getAbsolutePath());
        config.setDriverClassName("org.sqlite.JDBC");
        config.setMaximumPoolSize(1);
        // SQLite leaves foreign keys off unless each connection turns them on.
        config.addDataSourceProperty("foreign_keys", "true");
        return config;
    }

    /**
     * Connects to MySQL or MariaDB.
     *
     * @param host     The host.
     * @param port     The port.
     * @param database The database name.
     * @param username The user.
     * @param password The password.
     * @param verifyTls Whether to refuse a server without a valid certificate.
     * @return The database.
     */
    public static JdbcAgentDatabase mysql(String host, int port, String database, String username, String password,
                                          boolean verifyTls) {
        return server(SqlDialect.MYSQL, MCLibsProvider.mysqlUrl(host, port, database, verifyTls), username, password);
    }

    /**
     * Connects to PostgreSQL.
     *
     * @param host     The host.
     * @param port     The port.
     * @param database The database name.
     * @param username The user.
     * @param password The password.
     * @param verifyTls Whether to refuse a server without a valid certificate.
     * @return The database.
     */
    public static JdbcAgentDatabase postgresql(String host, int port, String database, String username, String password,
                                               boolean verifyTls) {
        return server(SqlDialect.POSTGRESQL, MCLibsProvider.postgresqlUrl(host, port, database, verifyTls), username, password);
    }

    private static JdbcAgentDatabase server(SqlDialect dialect, String url, String username, String password) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        // The server starts without its database; the first use that reaches it creates the tables.
        config.setInitializationFailTimeout(-1);
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        return new JdbcAgentDatabase(dialect, config);
    }

    @Override
    public CompletableFuture<Void> close() {
        // Closing under the setup that still runs would cut it off halfway.
        return this.setup.ended().thenRunAsync(this.pool::close, Workers.POOL);
    }

    @Override
    public CompletableFuture<Integer> platformId(String name, String url) {
        return run(connection -> {
            update(connection, this.dialect.insertIfAbsent("ai_platforms", "display_name", "url"), name, url);
            return select(connection, "SELECT id FROM ai_platforms WHERE display_name = ?", row -> row.getInt(1), name)
                    .getFirst();
        });
    }

    @Override
    public CompletableFuture<List<AiPlatform>> platforms() {
        return run(connection -> select(connection, "SELECT id, display_name, url FROM ai_platforms ORDER BY id",
                row -> new AiPlatform(row.getInt(1), row.getString(2), row.getString(3))));
    }

    @Override
    public CompletableFuture<Void> addModel(int platformId, String model) {
        return write(null, this.dialect.insertIfAbsent("ai_models", "platform_id", "model_id"), platformId, model);
    }

    @Override
    public CompletableFuture<List<String>> models(int platformId) {
        return run(connection -> select(connection, "SELECT model_id FROM ai_models WHERE platform_id = ?",
                row -> row.getString(1), platformId));
    }

    @Override
    public CompletableFuture<Void> saveKey(Account account, int platformId, String key) {
        return write(account, this.dialect.upsert("ai_accounts",
                        List.of("account_type", "account_uuid", "platform_id"), List.of("token")),
                account.type(), this.dialect.uuid(account), platformId, key);
    }

    @Override
    public CompletableFuture<Optional<String>> key(Account account, int platformId) {
        return first("SELECT token FROM ai_accounts" + OF_ACCOUNT + " AND platform_id = ?", row -> row.getString(1),
                account.type(), this.dialect.uuid(account), platformId);
    }

    @Override
    public CompletableFuture<Void> selectModel(Account account, int platformId, String model) {
        return write(account, this.dialect.upsert("ai_account_active_session",
                        List.of("account_type", "account_uuid"), List.of("platform_id", "model_id")),
                account.type(), this.dialect.uuid(account), platformId, model);
    }

    @Override
    public CompletableFuture<Optional<SelectedModel>> selectedModel(Account account) {
        return first("SELECT platform_id, model_id FROM ai_account_active_session" + OF_ACCOUNT,
                row -> new SelectedModel(row.getInt(1), row.getString(2)),
                account.type(), this.dialect.uuid(account));
    }

    @Override
    public CompletableFuture<Void> saveMode(Account account, AgentMode mode) {
        return write(account, this.dialect.upsert("ai_account_mode", List.of("account_type", "account_uuid"), List.of("agent_mode")),
                account.type(), this.dialect.uuid(account), mode.key());
    }

    @Override
    public CompletableFuture<Optional<AgentMode>> mode(Account account) {
        return first("SELECT agent_mode FROM ai_account_mode" + OF_ACCOUNT, row -> row.getString(1),
                account.type(), this.dialect.uuid(account)).thenApply(stored -> stored.flatMap(AgentMode::of));
    }

    @Override
    public CompletableFuture<Void> saveLimit(Account account, AgentLimit limit, int amount) {
        return write(account, this.dialect.upsert("ai_account_limits", List.of("account_type", "account_uuid", "limit_name"), List.of("amount")),
                account.type(), this.dialect.uuid(account), limit.key(), amount);
    }

    @Override
    public CompletableFuture<Map<AgentLimit, Integer>> limits(Account account) {
        return run(connection -> {
            Map<AgentLimit, Integer> limits = new EnumMap<>(AgentLimit.class);
            select(connection, "SELECT limit_name, amount FROM ai_account_limits" + OF_ACCOUNT,
                    row -> Map.entry(row.getString(1), row.getInt(2)), account.type(), this.dialect.uuid(account))
                    .forEach(row -> AgentLimit.of(row.getKey()).ifPresent(limit -> limits.put(limit, row.getValue())));
            return limits;
        });
    }

    @Override
    public CompletableFuture<Void> addLog(Account account, int platformId, String model, String transcript, int totalTokens) {
        // A log row references ai_accounts, where the server and an account without a key have no row yet.
        return write(account, this.dialect.insertIfAbsent("ai_accounts", "account_type", "account_uuid", "platform_id", "token"),
                account.type(), this.dialect.uuid(account), platformId, "").thenCompose(added -> write(account, "INSERT INTO ai_log (account_type, account_uuid, platform_id, model_id, chat_history, "
                        + "token_total_usage) VALUES (?, ?, ?, ?, ?, ?)",
                account.type(), this.dialect.uuid(account), platformId, model, transcript, totalTokens));
    }

    @Override
    public CompletableFuture<Void> addPrompt(Account account, SavedPrompt prompt) {
        return write(account, this.dialect.insertIfAbsent("ai_prompts",
                        "account_type", "account_uuid", "prompt_id", "prompt", "tools"),
                account.type(), this.dialect.uuid(account), prompt.id(), prompt.prompt(), ToolNames.join(prompt.tools()));
    }

    @Override
    public CompletableFuture<Optional<SavedPrompt>> prompt(Account account, String id) {
        return first("SELECT prompt_id, prompt, tools FROM ai_prompts" + OF_ACCOUNT + " AND prompt_id = ?",
                JdbcAgentDatabase::prompt, account.type(), this.dialect.uuid(account), id);
    }

    @Override
    public CompletableFuture<List<SavedPrompt>> prompts(Account account) {
        return run(connection -> select(connection, "SELECT prompt_id, prompt, tools FROM ai_prompts" + OF_ACCOUNT
                + " ORDER BY prompt_id", JdbcAgentDatabase::prompt, account.type(), this.dialect.uuid(account)));
    }

    @Override
    public CompletableFuture<Boolean> updatePromptTools(Account account, String id, List<String> tools) {
        return run(connection -> update(connection, "UPDATE ai_prompts SET tools = ?, updated_at = CURRENT_TIMESTAMP"
                + OF_ACCOUNT + " AND prompt_id = ?", ToolNames.join(tools), account.type(), this.dialect.uuid(account), id) > 0);
    }

    @Override
    public CompletableFuture<Boolean> updatePrompt(Account account, SavedPrompt prompt) {
        return run(connection -> update(connection, "UPDATE ai_prompts SET prompt = ?, tools = ?, updated_at = CURRENT_TIMESTAMP"
                + OF_ACCOUNT + " AND prompt_id = ?", prompt.prompt(), ToolNames.join(prompt.tools()), account.type(),
                this.dialect.uuid(account), prompt.id()) > 0);
    }

    @Override
    public CompletableFuture<Boolean> deletePrompt(Account account, String id) {
        return run(connection -> update(connection, "DELETE FROM ai_prompts" + OF_ACCOUNT + " AND prompt_id = ?",
                account.type(), this.dialect.uuid(account), id) > 0);
    }

    @Override
    public CompletableFuture<Boolean> removeModel(int platformId, String model) {
        // The choices of accounts go with it, through their foreign key.
        return run(connection -> update(connection, "DELETE FROM ai_models WHERE platform_id = ? AND model_id = ? AND NOT EXISTS "
                + "(SELECT 1 FROM ai_log WHERE ai_log.platform_id = ? AND ai_log.model_id = ?)",
                platformId, model, platformId, model) > 0);
    }

    private void createTables() {
        try (Connection connection = this.pool.getConnection(); Statement statement = connection.createStatement()) {
            this.dialect.accounts().createTable(connection);
            for (String sql : this.dialect.createTables()) {
                statement.execute(sql);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create the MCAgents tables: " + e.getMessage(), e);
        }
    }

    private static SavedPrompt prompt(ResultSet row) throws SQLException {
        return new SavedPrompt(row.getString(1), row.getString(2), ToolNames.parse(row.getString(3)));
    }

    /** Runs one change, adding the account its row references first. */
    private CompletableFuture<Void> write(Account account, String sql, Object... values) {
        return run(connection -> {
            if (account != null) {
                this.dialect.accounts().ensure(connection, account);
            }
            update(connection, sql, values);
            return null;
        });
    }

    private <T> CompletableFuture<Optional<T>> first(String sql, SqlFunction<ResultSet, T> row, Object... values) {
        return run(connection -> select(connection, sql, row, values).stream().findFirst());
    }

    private <T> CompletableFuture<T> run(SqlFunction<Connection, T> work) {
        return this.setup.done().thenApplyAsync(done -> {
            try (Connection connection = this.pool.getConnection()) {
                return work.apply(connection);
            } catch (SQLException e) {
                throw new CompletionException(e);
            }
        }, Workers.POOL);
    }

    private static int update(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            return statement.executeUpdate();
        }
    }

    private static <T> List<T> select(Connection connection, String sql, SqlFunction<ResultSet, T> row, Object... values)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            try (ResultSet rows = statement.executeQuery()) {
                List<T> read = new ArrayList<>();
                while (rows.next()) {
                    read.add(row.apply(rows));
                }
                return read;
            }
        }
    }

    private static void bind(PreparedStatement statement, Object... values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
    }

    /** A step that reads or writes through JDBC. */
    @FunctionalInterface
    private interface SqlFunction<A, B> {
        B apply(A input) throws SQLException;
    }
}
