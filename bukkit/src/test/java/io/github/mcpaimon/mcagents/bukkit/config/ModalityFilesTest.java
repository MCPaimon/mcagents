package io.github.mcpaimon.mcagents.bukkit.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves the {@code modalities/} folder is written once and read back.
 */
class ModalityFilesTest {

    @Test
    void writesNineDefaultFiles(@TempDir Path data) throws Exception {
        Map<AgentsConfig.Modality, List<String>> loaded = ModalityFiles.load(data, Logger.getAnonymousLogger());

        for (AgentsConfig.Modality modality : AgentsConfig.Modality.values()) {
            Path file = data.resolve("modalities").resolve(modality.key() + ".json");
            assertTrue(Files.exists(file), file.toString());
            assertEquals(ModalityFiles.DEFAULT_BODY, Files.readString(file));
            assertEquals(List.of("openrouter/free"), loaded.get(modality));
        }
    }

    @Test
    void keepsAndReadsAnEditedFile(@TempDir Path data) throws Exception {
        Path folder = Files.createDirectories(data.resolve("modalities"));
        Files.writeString(folder.resolve("text.json"),
                "{\"model\": \"OpenAI/GPT-5\", \"models\": [\"deepseek/deepseek-v4-flash\", \"openai/gpt-5\"]}");
        Files.writeString(folder.resolve("audio.json"), "not json");

        Map<AgentsConfig.Modality, List<String>> loaded = ModalityFiles.load(data, Logger.getAnonymousLogger());

        assertEquals(List.of("openai/gpt-5", "deepseek/deepseek-v4-flash"), loaded.get(AgentsConfig.Modality.TEXT));
        assertEquals(List.of(), loaded.get(AgentsConfig.Modality.AUDIO));
        assertEquals("not json", Files.readString(folder.resolve("audio.json")));
    }
}
