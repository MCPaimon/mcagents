package io.github.mcpaimon.mcagents.bukkit;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks what the server tells a player about the commands before any code of the plugin runs. */
class CommandVisibilityTest {

    private final YamlConfiguration plugin = new YamlConfiguration();

    CommandVisibilityTest() {
        // A permission node contains dots, the default path separator.
        plugin.options().pathSeparator('/');
        assertDoesNotThrow(() -> plugin.load(new File("src/main/resources/plugin.yml")));
    }

    @Test
    void theServerHidesEveryCommandFromAPlayerWithoutItsNodes() {
        Set<String> declared = plugin.getConfigurationSection("permissions").getKeys(false);
        ConfigurationSection commands = plugin.getConfigurationSection("commands");
        for (String command : commands.getKeys(false)) {
            for (String node : commands.getString(command + "/permission", "").split(";")) {
                assertTrue(declared.contains(node), "/" + command + " needs a declared node, not '" + node + "'");
            }
        }
    }

    @Test
    void theUsageThatEveryoneMaySeeNamesNoSubcommand() {
        ConfigurationSection commands = plugin.getConfigurationSection("commands");
        for (String command : commands.getKeys(false)) {
            assertFalse(commands.getString(command + "/usage").contains("|"), "/" + command);
        }
    }
}
