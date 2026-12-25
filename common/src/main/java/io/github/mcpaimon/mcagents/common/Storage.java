package io.github.mcpaimon.mcagents.common;

import io.github.mcengine.mclibs.common.central.CentralHttpClient;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.common.central.CentralAgentDatabase;
import io.github.mcpaimon.mcagents.common.central.GlobalAgent;
import io.github.mcpaimon.mcagents.common.database.JdbcAgentDatabase;
import io.github.mcpaimon.mcagents.common.database.MongoAgentDatabase;

import java.io.File;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;

/**
 * What {@code database.type} connects to.
 *
 * @param database    Where the data is kept.
 * @param globalAgent The central server's own agent; null with every other type.
 */
record Storage(AgentDatabase database, GlobalAgent globalAgent) {

    private static final int CENTRAL_TIMEOUT_SECONDS = 120;

    /**
     * Connects.
     *
     * @param type    The {@code database.type}; blank for SQLite.
     * @param options The connection options of that type.
     * @return The storage.
     * @throws IllegalArgumentException When the type or an address is not valid.
     */
    static Storage open(String type, Map<String, Object> options) {
        Options read = new Options(options);
        return switch (type == null ? "" : type.trim().toLowerCase(Locale.ROOT)) {
            case "", "sqlite" -> local(JdbcAgentDatabase.sqlite(new File(read.text("file", "mcagents.db"))));
            case "mysql", "mariadb" -> local(JdbcAgentDatabase.mysql(read.text("host", "localhost"),
                    read.number("port", 3306), read.text("database", "mcagents"),
                    read.text("username", "root"), read.text("password", ""), read.flag("ssl")));
            case "postgresql", "postgres" -> local(JdbcAgentDatabase.postgresql(read.text("host", "localhost"),
                    read.number("port", 5432), read.text("database", "mcagents"),
                    read.text("username", "postgres"), read.text("password", ""), read.flag("ssl")));
            case "mongodb", "mongo" -> local(new MongoAgentDatabase(
                    read.text("uri", "mongodb://localhost:27017"), read.text("database", "mcagents")));
            case "central" -> central(read);
            default -> throw new IllegalArgumentException("Unknown database.type: " + type);
        };
    }

    private static Storage local(AgentDatabase database) {
        return new Storage(database, null);
    }

    private static Storage central(Options options) {
        int seconds = options.number("timeout_seconds", CENTRAL_TIMEOUT_SECONDS);
        CentralHttpClient http = new CentralHttpClient(options.text("url", "http://localhost:3000"),
                options.text("token", ""), Duration.ofSeconds(seconds > 0 ? seconds : CENTRAL_TIMEOUT_SECONDS));
        return new Storage(new CentralAgentDatabase(http), new GlobalAgent(http));
    }

    /** Reads options that may be missing or hold a number as text. */
    private record Options(Map<String, Object> values) {

        String text(String key, String fallback) {
            Object value = this.values.get(key);
            return value == null ? fallback : value.toString();
        }

        boolean flag(String key) {
            return Boolean.parseBoolean(text(key, "").trim());
        }

        int number(String key, int fallback) {
            try {
                return Integer.parseInt(text(key, "").trim());
            } catch (NumberFormatException e) {
                return fallback;
            }
        }
    }
}
