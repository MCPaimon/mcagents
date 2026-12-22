package io.github.mcpaimon.mcagents.common.database;

import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIActiveSession;
import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.api.model.AIPrompt;
import io.github.mcpaimon.mcagents.common.database.sqlite.MCAgentsSQLite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins what every storage backend promises, run on SQLite because it needs no server. */
class DatabaseContractTest {

    private static final String TYPE = "player";

    @TempDir
    File folder;

    private final String uuid = UUID.randomUUID().toString();
    private IAIDatabase database;
    private int platform;

    @BeforeEach
    void open() {
        this.database = new MCAgentsSQLite(new File(this.folder, "agents.db"));
        this.database.initialize().join();
        this.platform = this.database.createPlatform("openrouter", "https://openrouter.ai/api/v1").join().id();
    }

    @AfterEach
    void close() {
        this.database.close().join();
    }

    @Test
    void aPlatformIsFoundAgain() {
        assertEquals(List.of(this.platform), this.database.getAllPlatforms().join().stream().map(p -> p.id()).toList());
    }

    @Test
    void aModelRegisteredTwiceIsListedOnce() {
        this.database.createModel(this.platform, "a/one").join();
        this.database.createModel(this.platform, "a/one").join();
        this.database.createModel(this.platform, "b/two").join();
        assertEquals(List.of("a/one", "b/two"),
                this.database.getModelsByPlatform(this.platform).join().stream().map(AIModel::modelId).sorted().toList());
    }

    @Test
    void savingAKeyReplacesTheEarlierOne() {
        assertTrue(this.database.getAccount(TYPE, this.uuid, this.platform).join().isEmpty());
        this.database.createOrUpdateAccount(TYPE, this.uuid, this.platform, "first").join();
        this.database.createOrUpdateAccount(TYPE, this.uuid, this.platform, "second").join();
        assertEquals("second", this.database.getAccount(TYPE, this.uuid, this.platform).join().map(AIAccount::token).orElseThrow());
    }

    @Test
    void selectingAModelReplacesTheEarlierOne() {
        this.database.createModel(this.platform, "a/one").join();
        this.database.createModel(this.platform, "b/two").join();
        assertTrue(this.database.getActiveSession(TYPE, this.uuid).join().isEmpty());
        this.database.setActiveSession(TYPE, this.uuid, this.platform, "a/one").join();
        this.database.setActiveSession(TYPE, this.uuid, this.platform, "b/two").join();
        assertEquals("b/two", this.database.getActiveSession(TYPE, this.uuid).join().map(AIActiveSession::modelId).orElseThrow());
    }

    @Test
    void aPromptIsNeverOverwrittenAndItsToolsCanChange() {
        this.database.createPrompt(TYPE, this.uuid, "b", "text", "one, two").join();
        this.database.createPrompt(TYPE, this.uuid, "b", "other", "").join();
        this.database.createPrompt(TYPE, this.uuid, "a", "first", null).join();
        assertEquals("text", this.database.getPrompt(TYPE, this.uuid, "b").join().orElseThrow().prompt());
        assertEquals(List.of("a", "b"),
                this.database.getPromptsByAccount(TYPE, this.uuid).join().stream().map(AIPrompt::promptId).toList());
        assertEquals("", this.database.getPrompt(TYPE, this.uuid, "a").join().orElseThrow().tools());

        assertEquals("three", this.database.updatePromptTools(TYPE, this.uuid, "b", "three").join().orElseThrow().tools());
        assertTrue(this.database.updatePromptTools(TYPE, this.uuid, "missing", "three").join().isEmpty());
        assertTrue(this.database.getPrompt(TYPE, UUID.randomUUID().toString(), "b").join().isEmpty());
    }

    @Test
    void aLogOfAnAccountWithAKeyIsSaved() {
        this.database.createModel(this.platform, "a/one").join();
        this.database.createOrUpdateAccount(TYPE, this.uuid, this.platform, "key").join();
        this.database.insertLog(TYPE, this.uuid, this.platform, "a/one", "User: hi", 7).join();
        assertEquals(1, this.database.getLogsByAccount(TYPE, this.uuid, 5).join().size());
    }
}
