package io.github.mcpaimon.mcagents.bukkit.disk;

import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** A plugin gets its own folder, found by the class that asks. */
class PluginDiskAccessTest {

    @TempDir
    Path folder;

    @Test
    void opensTheFolderOfThePluginThatAsks() throws Exception {
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getDataFolder()).thenReturn(this.folder.toFile());
        Files.writeString(this.folder.resolve("a.txt"), "hi");
        try (MockedStatic<JavaPlugin> plugins = mockStatic(JavaPlugin.class)) {
            plugins.when(() -> JavaPlugin.getProvidingPlugin(PluginDiskAccessTest.class)).thenReturn(plugin);
            assertEquals(Optional.of("hi"), new PluginDiskAccess().open().read("a.txt"));
        }
    }

    @Test
    void codeOutsideAPluginGetsNothing() {
        assertThrows(IllegalStateException.class, () -> new PluginDiskAccess().open());
    }
}
