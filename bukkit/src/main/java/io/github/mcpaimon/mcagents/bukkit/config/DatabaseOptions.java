package io.github.mcpaimon.mcagents.bukkit.config;

import org.bukkit.configuration.ConfigurationSection;

import java.io.File;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The connection settings of the configured storage backend, read from
 * {@code config.yml} into the plain map {@code MCAgentsProvider.create} takes.
 */
public final class DatabaseOptions {

    /**
     * Prevents instantiation: this class is a holder of a static reader.
     */
    private DatabaseOptions() {
    }

    /**
     * Reads the connection settings of one database type from
     * {@code database.<type>}.
     *
     * <p>The central server is the exception: its settings live in the
     * top-level {@code central_server} block every plugin on the network
     * shares. A config.yml from before that block still works, because
     * {@code database.api} (and {@code database.central}) are read underneath
     * it.</p>
     *
     * @param config     The plugin configuration.
     * @param type       The configured database type.
     * @param dataFolder The plugin data folder the SQLite file name is resolved against.
     * @return The settings of that section, empty when the section is absent.
     */
    public static Map<String, Object> read(ConfigurationSection config, String type, File dataFolder) {
        Map<String, Object> options = new HashMap<>();
        String normalized = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("central") || normalized.equals("api")) {
            putSection(config, options, "database.api");
            putSection(config, options, "database.central");
            putSection(config, options, "central_server");
        } else {
            putSection(config, options, "database." + type);
        }

        // SQLite stores a file name; resolve it against the data folder, which
        // is knowledge only this layer has.
        Object file = options.get("file");
        String fileName = (file == null) ? "mcagents.db" : file.toString();
        options.put("file", new File(dataFolder, fileName).getAbsolutePath());

        return options;
    }

    /**
     * Copies one configuration section's values into the options, overriding
     * any key an earlier section set.
     *
     * @param config  The plugin configuration.
     * @param options The options being built.
     * @param path    The section path; an absent section adds nothing.
     */
    private static void putSection(ConfigurationSection config, Map<String, Object> options, String path) {
        ConfigurationSection section = config.getConfigurationSection(path);
        if (section != null) {
            options.putAll(section.getValues(false));
        }
    }
}
