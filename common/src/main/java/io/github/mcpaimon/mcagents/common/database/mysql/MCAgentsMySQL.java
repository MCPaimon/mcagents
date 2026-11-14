package io.github.mcpaimon.mcagents.common.database.mysql;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIActiveSession;
import io.github.mcpaimon.mcagents.api.model.AILog;
import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.api.model.AIPrompt;
import io.github.mcpaimon.mcagents.common.database.SharedAccounts;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * MySQL Database implementation.
 */
public class MCAgentsMySQL implements IAIDatabase {

    /**
     * The connection pool data source.
     */
    private final HikariDataSource dataSource;

    /**
     * Constructs the MySQL database connection and initializes tables.
     *
     * @param host     The database host.
     * @param port     The database port.
     * @param database The database name.
     * @param username The database user username.
     * @param password The database user password.
     */
    public MCAgentsMySQL(String host, int port, String database, String username, String password) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database + "?useSSL=false&serverTimezone=UTC");
        config.setUsername(username);
        config.setPassword(password);
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        this.dataSource = new HikariDataSource(config);
        initialize();
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> initialize() {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
                stmt.execute(SharedAccounts.MYSQL.createTableSql());
                stmt.execute("CREATE TABLE IF NOT EXISTS ai_platforms (id INT AUTO_INCREMENT PRIMARY KEY, display_name VARCHAR(255) NOT NULL UNIQUE, url TEXT NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP)");
                stmt.execute("CREATE TABLE IF NOT EXISTS ai_models (platform_id INT NOT NULL, model_id VARCHAR(255) NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY KEY (platform_id, model_id), FOREIGN KEY (platform_id) REFERENCES ai_platforms(id) ON DELETE CASCADE)");
                stmt.execute("CREATE TABLE IF NOT EXISTS ai_accounts (account_type VARCHAR(50) NOT NULL, account_uuid VARCHAR(36) NOT NULL, platform_id INT NOT NULL, token TEXT NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY KEY (account_type, account_uuid, platform_id), FOREIGN KEY (account_type, account_uuid) REFERENCES accounts (account_type, account_uuid) ON DELETE CASCADE, FOREIGN KEY (platform_id) REFERENCES ai_platforms(id) ON DELETE CASCADE)");
                stmt.execute("CREATE TABLE IF NOT EXISTS ai_log (id BIGINT AUTO_INCREMENT PRIMARY KEY, account_type VARCHAR(50) NOT NULL, account_uuid VARCHAR(36) NOT NULL, platform_id INT NOT NULL, model_id VARCHAR(255) NOT NULL, chat_history TEXT NOT NULL, token_total_usage INT NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY (account_type, account_uuid) REFERENCES accounts (account_type, account_uuid) ON DELETE RESTRICT, FOREIGN KEY (account_type, account_uuid, platform_id) REFERENCES ai_accounts(account_type, account_uuid, platform_id) ON DELETE RESTRICT, FOREIGN KEY (platform_id, model_id) REFERENCES ai_models(platform_id, model_id) ON DELETE RESTRICT)");
                stmt.execute("CREATE TABLE IF NOT EXISTS ai_account_active_session (account_type VARCHAR(50) NOT NULL, account_uuid VARCHAR(36) NOT NULL, platform_id INT NOT NULL, model_id VARCHAR(255) NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY KEY (account_type, account_uuid), FOREIGN KEY (account_type, account_uuid) REFERENCES accounts (account_type, account_uuid) ON DELETE CASCADE, FOREIGN KEY (platform_id, model_id) REFERENCES ai_models(platform_id, model_id) ON DELETE CASCADE)");
                stmt.execute("CREATE TABLE IF NOT EXISTS ai_prompts (account_type VARCHAR(50) NOT NULL, account_uuid VARCHAR(36) NOT NULL, prompt_id VARCHAR(255) NOT NULL, prompt TEXT NOT NULL, tools TEXT NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY KEY (account_type, account_uuid, prompt_id), FOREIGN KEY (account_type, account_uuid) REFERENCES accounts (account_type, account_uuid) ON DELETE CASCADE)");
            } catch (SQLException e) { 
                throw new RuntimeException("Failed to initialize MySQL schema", e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override 
    public CompletableFuture<Void> close() { 
        return CompletableFuture.runAsync(dataSource::close); 
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIPlatform> createPlatform(String displayName, String url) {
        return CompletableFuture.supplyAsync(() -> {
            int generatedId = -1;
            String sql = "INSERT INTO ai_platforms (display_name, url) VALUES (?, ?)";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, displayName); 
                ps.setString(2, url); 
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        generatedId = rs.getInt(1);
                    } else {
                        throw new SQLException("Creating platform failed.");
                    }
                }
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
            return getPlatform(generatedId).join().orElseThrow();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPlatform>> getPlatform(int id) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT * FROM ai_platforms WHERE id = ?";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(new AIPlatform(rs.getInt("id"), rs.getString("display_name"), rs.getString("url"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()));
                    }
                    return Optional.empty();
                }
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIPlatform>> getAllPlatforms() {
        return CompletableFuture.supplyAsync(() -> {
            List<AIPlatform> platforms = new ArrayList<>();
            String sql = "SELECT * FROM ai_platforms";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    platforms.add(new AIPlatform(rs.getInt("id"), rs.getString("display_name"), rs.getString("url"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()));
                }
                return platforms;
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIModel> createModel(int platformId, String modelId) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "INSERT IGNORE INTO ai_models (platform_id, model_id) VALUES (?, ?)";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, platformId); 
                ps.setString(2, modelId); 
                ps.executeUpdate();
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
            return getModel(platformId, modelId).join().orElseThrow();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIModel>> getModelsByPlatform(int platformId) {
        return CompletableFuture.supplyAsync(() -> {
            List<AIModel> models = new ArrayList<>();
            String sql = "SELECT * FROM ai_models WHERE platform_id = ?";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, platformId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        models.add(new AIModel(rs.getInt("platform_id"), rs.getString("model_id"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()));
                    }
                }
                return models;
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIModel>> getModel(int platformId, String modelId) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT * FROM ai_models WHERE platform_id = ? AND model_id = ?";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, platformId); 
                ps.setString(2, modelId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(new AIModel(rs.getInt("platform_id"), rs.getString("model_id"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()));
                    }
                    return Optional.empty();
                }
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIAccount> createOrUpdateAccount(String accountType, String accountUuid, int platformId, String token) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "INSERT INTO ai_accounts (account_type, account_uuid, platform_id, token) VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE token = VALUES(token)";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                SharedAccounts.MYSQL.ensure(conn, accountType, accountUuid);
                ps.setString(1, accountType); 
                ps.setString(2, accountUuid); 
                ps.setInt(3, platformId); 
                ps.setString(4, token); 
                ps.executeUpdate();
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
            return getAccount(accountType, accountUuid, platformId).join().orElseThrow();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIAccount>> getAccount(String accountType, String accountUuid, int platformId) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT * FROM ai_accounts WHERE account_type = ? AND account_uuid = ? AND platform_id = ?";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, accountType); 
                ps.setString(2, accountUuid); 
                ps.setInt(3, platformId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(new AIAccount(rs.getString("account_type"), rs.getString("account_uuid"), rs.getInt("platform_id"), rs.getString("token"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()));
                    }
                    return Optional.empty();
                }
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> deleteAccount(String accountType, String accountUuid) {
        return CompletableFuture.runAsync(() -> {
            String sql = "DELETE FROM ai_accounts WHERE account_type = ? AND account_uuid = ?";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, accountType); 
                ps.setString(2, accountUuid); 
                ps.executeUpdate();
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setActiveSession(String accountType, String accountUuid, int platformId, String modelId) {
        return CompletableFuture.runAsync(() -> {
            String sql = "INSERT INTO ai_account_active_session (account_type, account_uuid, platform_id, model_id) VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE platform_id = VALUES(platform_id), model_id = VALUES(model_id)";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                SharedAccounts.MYSQL.ensure(conn, accountType, accountUuid);
                ps.setString(1, accountType); 
                ps.setString(2, accountUuid); 
                ps.setInt(3, platformId); 
                ps.setString(4, modelId); 
                ps.executeUpdate();
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIActiveSession>> getActiveSession(String accountType, String accountUuid) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT * FROM ai_account_active_session WHERE account_type = ? AND account_uuid = ?";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, accountType); 
                ps.setString(2, accountUuid);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(new AIActiveSession(rs.getString("account_type"), rs.getString("account_uuid"), rs.getInt("platform_id"), rs.getString("model_id"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()));
                    }
                    return Optional.empty();
                }
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AILog> insertLog(String accountType, String accountUuid, int platformId, String modelId, String chatHistory, int tokenTotalUsage) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "INSERT INTO ai_log (account_type, account_uuid, platform_id, model_id, chat_history, token_total_usage) VALUES (?, ?, ?, ?, ?, ?)";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                SharedAccounts.MYSQL.ensure(conn, accountType, accountUuid);
                ps.setString(1, accountType); 
                ps.setString(2, accountUuid); 
                ps.setInt(3, platformId); 
                ps.setString(4, modelId); 
                ps.setString(5, chatHistory); 
                ps.setInt(6, tokenTotalUsage); 
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        return new AILog(rs.getLong(1), accountType, accountUuid, platformId, modelId, chatHistory, tokenTotalUsage, new Timestamp(System.currentTimeMillis()).toInstant());
                    }
                    throw new SQLException("Inserting log failed.");
                }
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AILog>> getLogsByAccount(String accountType, String accountUuid, int limit) {
        return CompletableFuture.supplyAsync(() -> {
            List<AILog> logs = new ArrayList<>();
            String sql = "SELECT * FROM ai_log WHERE account_type = ? AND account_uuid = ? ORDER BY created_at DESC LIMIT ?";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, accountType); 
                ps.setString(2, accountUuid); 
                ps.setInt(3, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        logs.add(new AILog(rs.getLong("id"), rs.getString("account_type"), rs.getString("account_uuid"), rs.getInt("platform_id"), rs.getString("model_id"), rs.getString("chat_history"), rs.getInt("token_total_usage"), rs.getTimestamp("created_at").toInstant()));
                    }
                }
                return logs;
            } catch (SQLException e) { 
                throw new RuntimeException(e); 
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIPrompt> createPrompt(String accountType, String accountUuid, String promptId, String prompt, String tools) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "INSERT IGNORE INTO ai_prompts (account_type, account_uuid, prompt_id, prompt, tools) VALUES (?, ?, ?, ?, ?)";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                SharedAccounts.MYSQL.ensure(conn, accountType, accountUuid);
                ps.setString(1, accountType);
                ps.setString(2, accountUuid);
                ps.setString(3, promptId);
                ps.setString(4, prompt);
                ps.setString(5, tools == null ? "" : tools);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
            return getPrompt(accountType, accountUuid, promptId).join().orElseThrow();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPrompt>> getPrompt(String accountType, String accountUuid, String promptId) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT * FROM ai_prompts WHERE account_type = ? AND account_uuid = ? AND prompt_id = ?";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, accountType);
                ps.setString(2, accountUuid);
                ps.setString(3, promptId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(new AIPrompt(rs.getString("account_type"), rs.getString("account_uuid"), rs.getString("prompt_id"), rs.getString("prompt"), rs.getString("tools"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()));
                    }
                    return Optional.empty();
                }
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIPrompt>> getPromptsByAccount(String accountType, String accountUuid) {
        return CompletableFuture.supplyAsync(() -> {
            List<AIPrompt> prompts = new ArrayList<>();
            String sql = "SELECT * FROM ai_prompts WHERE account_type = ? AND account_uuid = ? ORDER BY prompt_id ASC";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, accountType);
                ps.setString(2, accountUuid);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        prompts.add(new AIPrompt(rs.getString("account_type"), rs.getString("account_uuid"), rs.getString("prompt_id"), rs.getString("prompt"), rs.getString("tools"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()));
                    }
                }
                return prompts;
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPrompt>> updatePromptTools(String accountType, String accountUuid, String promptId, String tools) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "UPDATE ai_prompts SET tools = ?, updated_at = CURRENT_TIMESTAMP WHERE account_type = ? AND account_uuid = ? AND prompt_id = ?";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, tools == null ? "" : tools);
                ps.setString(2, accountType);
                ps.setString(3, accountUuid);
                ps.setString(4, promptId);
                if (ps.executeUpdate() == 0) {
                    return Optional.empty();
                }
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
            return getPrompt(accountType, accountUuid, promptId).join();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> deletePrompt(String accountType, String accountUuid, String promptId) {
        return CompletableFuture.runAsync(() -> {
            String sql = "DELETE FROM ai_prompts WHERE account_type = ? AND account_uuid = ? AND prompt_id = ?";
            try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, accountType);
                ps.setString(2, accountUuid);
                ps.setString(3, promptId);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        });
    }
}
