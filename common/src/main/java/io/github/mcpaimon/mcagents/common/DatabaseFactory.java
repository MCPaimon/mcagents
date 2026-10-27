package io.github.mcpaimon.mcagents.common;

import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.common.central.CentralBrainClient;
import io.github.mcpaimon.mcagents.common.central.MCAgentsAPI;
import io.github.mcpaimon.mcagents.common.database.mongodb.MCAgentsMongoDB;
import io.github.mcpaimon.mcagents.common.database.mysql.MCAgentsMySQL;
import io.github.mcpaimon.mcagents.common.database.postgresql.MCAgentsPostgreSQL;
import io.github.mcpaimon.mcagents.common.database.sqlite.MCAgentsSQLite;

import java.io.File;
import java.util.Locale;
import java.util.Map;

/**
 * Builds the storage backend named by {@code database.type}.
 *
 * <p><strong>Internal.</strong> This class is package-private on purpose: it is
 * the only place in the codebase that names a concrete backend, so the
 * {@code common.database.*} implementations stay reachable from exactly one
 * call site. Everything outside {@code common} obtains storage through
 * {@link MCAgentsProvider#create(String, Map, String, int, java.util.logging.Logger)}
 * and then talks to {@link MCAgentsProvider}, never to a backend directly.</p>
 */
final class DatabaseFactory {

    /**
     * Prevents instantiation of this factory holder.
     */
    private DatabaseFactory() {
    }

    /**
     * Creates the backend matching the configured {@code database.type} value.
     *
     * <p>Supported types are {@code sqlite} (the default), {@code mysql},
     * {@code postgresql}, {@code mongodb}, and {@code central} for the central
     * server ({@code api} is still read as its old name). The options map carries the connection settings of the
     * selected type's configuration section: {@code file} for SQLite (an
     * already resolved path, because this module never guesses a plugin data
     * folder); {@code host}, {@code port}, {@code database}, {@code username},
     * and {@code password} for MySQL and PostgreSQL; {@code uri} and
     * {@code database} for MongoDB; and {@code url}, {@code token} and
     * {@code timeout_seconds} for the central server.</p>
     *
     * @param type    The configured database type.
     * @param options The connection settings for that type.
     * @return The backend, not yet schema-initialized.
     * @throws IllegalArgumentException When the type is unknown.
     */
    static IAIDatabase create(String type, Map<String, Object> options) {
        String normalized = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "", "sqlite" -> new MCAgentsSQLite(
                new File(stringOption(options, "file", "mcagents.db")));
            case "mysql", "mariadb" -> new MCAgentsMySQL(
                stringOption(options, "host", "localhost"),
                intOption(options, "port", 3306),
                stringOption(options, "database", "mcagents"),
                stringOption(options, "username", "root"),
                stringOption(options, "password", ""));
            case "postgresql", "postgres" -> new MCAgentsPostgreSQL(
                stringOption(options, "host", "localhost"),
                intOption(options, "port", 5432),
                stringOption(options, "database", "mcagents"),
                stringOption(options, "username", "postgres"),
                stringOption(options, "password", ""));
            case "mongodb", "mongo" -> new MCAgentsMongoDB(
                stringOption(options, "uri", "mongodb://localhost:27017"),
                stringOption(options, "database", "mcagents"));
            case "central", "api" -> new MCAgentsAPI(
                stringOption(options, "url", "http://localhost:3000"),
                stringOption(options, "token", ""),
                intOption(options, "timeout_seconds", 120));
            default -> throw new IllegalArgumentException("Unknown database.type: " + type);
        };
    }

    /**
     * Builds the client for the central server's own agent, the one
     * {@code ask_global} talks to.
     *
     * <p>Only {@code database.type: central} turns it on. The old name
     * {@code api} keeps the storage working but not the agent: asking the
     * central brain is a central-server feature, opted into by name.</p>
     *
     * @param type    The configured database type.
     * @param options The connection settings for that type.
     * @return The client, or {@code null} when the type is not {@code central}.
     */
    static CentralBrainClient brain(String type, Map<String, Object> options) {
        String normalized = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        if (!normalized.equals("central")) {
            return null;
        }
        return new CentralBrainClient(
            stringOption(options, "url", "http://localhost:3000"),
            stringOption(options, "token", ""),
            intOption(options, "timeout_seconds", 120));
    }

    /**
     * Reports whether a backend reaches the MCAgents central API server rather
     * than a database this process talks to directly.
     *
     * <p>Lives here because it is the one other place that has to know a
     * concrete backend type; asking it through {@link MCAgentsProvider} keeps
     * that knowledge out of the platform modules.</p>
     *
     * @param database The backend to classify.
     * @return True when the backend is the central API client.
     */
    static boolean isRemote(IAIDatabase database) {
        return database instanceof MCAgentsAPI;
    }

    /**
     * Reads a string connection option.
     *
     * @param options  The connection settings.
     * @param key      The option key.
     * @param fallback The value used when the option is absent or null.
     * @return The option value.
     */
    private static String stringOption(Map<String, Object> options, String key, String fallback) {
        if (options == null) {
            return fallback;
        }
        Object value = options.get(key);
        return value != null ? value.toString() : fallback;
    }

    /**
     * Reads an integer connection option, accepting a numeric string as well as
     * a number so a YAML value quoted by hand still resolves.
     *
     * @param options  The connection settings.
     * @param key      The option key.
     * @param fallback The value used when the option is absent or not a number.
     * @return The option value.
     */
    private static int intOption(Map<String, Object> options, String key, int fallback) {
        if (options == null) {
            return fallback;
        }
        Object value = options.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}
