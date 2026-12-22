package io.github.mcpaimon.mcagents.common.database;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.common.sql.SharedAccounts;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What differs between the SQL databases MCAgents can store its data in. */
enum SqlDialect {
    /** SQLite. */
    SQLITE(SharedAccounts.SQLITE),
    /** MySQL and MariaDB. */
    MYSQL(SharedAccounts.MYSQL),
    /** PostgreSQL. */
    POSTGRESQL(SharedAccounts.POSTGRESQL);

    private final SharedAccounts accounts;

    SqlDialect(SharedAccounts accounts) {
        this.accounts = accounts;
    }

    /** {@return the shared accounts table of this dialect} */
    SharedAccounts accounts() {
        return this.accounts;
    }

    /** {@return the statements that create MCAgents' own tables} */
    List<String> createTables() {
        String resource = "/schema/mcagents/" + name().toLowerCase(Locale.ROOT) + ".sql";
        try (InputStream in = SqlDialect.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + resource);
            }
            String script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return Arrays.stream(script.split(";")).map(String::strip).filter(sql -> !sql.isEmpty()).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Gets an account's UUID as the value its column takes.
     *
     * @param account The account.
     * @return The bind value.
     */
    Object uuid(Account account) {
        return this == POSTGRESQL ? account.uuid() : account.uuid().toString();
    }

    /**
     * Writes an insert that leaves an existing row as it is.
     *
     * @param table   The table.
     * @param columns The columns, one placeholder each.
     * @return The statement.
     */
    String insertIfAbsent(String table, String... columns) {
        String insert = insert(table, Stream.of(columns));
        return this == MYSQL ? insert.replace("INSERT INTO", "INSERT IGNORE INTO") : insert + " ON CONFLICT DO NOTHING";
    }

    /**
     * Writes an insert that replaces the values of an existing row.
     *
     * @param table  The table.
     * @param keys   The primary key columns.
     * @param values The other columns; the placeholders are the keys, then these.
     * @return The statement.
     */
    String upsert(String table, List<String> keys, List<String> values) {
        String insert = insert(table, Stream.concat(keys.stream(), values.stream()));
        if (this == MYSQL) {
            return insert + " ON DUPLICATE KEY UPDATE "
                    + values.stream().map(column -> column + " = VALUES(" + column + ")").collect(Collectors.joining(", "));
        }
        return insert + " ON CONFLICT (" + String.join(", ", keys) + ") DO UPDATE SET "
                + values.stream().map(column -> column + " = excluded." + column + ", ").collect(Collectors.joining())
                + "updated_at = CURRENT_TIMESTAMP";
    }

    private static String insert(String table, Stream<String> columns) {
        List<String> names = columns.toList();
        return "INSERT INTO " + table + " (" + String.join(", ", names) + ") VALUES ("
                + names.stream().map(name -> "?").collect(Collectors.joining(", ")) + ")";
    }
}
