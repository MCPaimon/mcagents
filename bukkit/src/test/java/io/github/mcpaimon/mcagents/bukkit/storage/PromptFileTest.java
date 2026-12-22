package io.github.mcpaimon.mcagents.bukkit.storage;

import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcpaimon.mcagents.bukkit.service.SavedPrompts;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A typo in a file the owner edits must never cost them the rest of the file. */
class PromptFileTest {

    private static final String BROKEN = "{\"daily\": {\"prompt\": \"Good morning\"";

    @TempDir
    Path folder;

    private final Logger logger = Logger.getLogger("test");

    @Test
    void anUnreadableFileIsNotOverwritten() throws IOException {
        Files.writeString(this.folder.resolve("prompts.json"), BROKEN);
        new PromptFile(this.folder, this.logger).save(new SavedPrompt("new", "Text", List.of()));
        assertEquals(BROKEN, Files.readString(this.folder.resolve("prompts.json")));
    }

    @Test
    void reloadingAnUnreadableFileKeepsThePrompts() throws IOException {
        PromptFile file = new PromptFile(this.folder, this.logger);
        SavedPrompts prompts = new SavedPrompts(file, new PromptRegistry(this.logger, file::save), null);
        assertTrue(prompts.reload());
        List<String> before = prompts.serverPromptIds();

        Files.writeString(this.folder.resolve("prompts.json"), BROKEN);
        assertFalse(prompts.reload());
        assertEquals(before, prompts.serverPromptIds());
    }
}
