package io.github.mcpaimon.mcagents.tools.agent;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnSlaveToolTest {

    private final List<String> spawned = new ArrayList<>();

    private final SpawnSlaveTool tool = new SpawnSlaveTool((agentId, type, modality, scope, task) -> {
        this.spawned.add(agentId + "|" + type + "|" + modality + "|" + scope + "|" + task);
        return "";
    });

    @Test
    void spawnsASlaveForAnAvailableModality() {
        String result = this.tool.execute(Map.of("agent-id", "executor-1", "type", "Executor",
                "modality", "text", "scope", "s", "task", "Find the time"), null).join();

        assertEquals("", result);
        assertEquals(List.of("executor-1|EXECUTOR|TEXT|s|Find the time"), this.spawned);
    }

    @Test
    void acceptsTheSingularDecision() {
        this.tool.execute(Map.of("agent-id", "a", "type", "analyzer", "modality", "decision", "scope", "s", "task", "t"), null).join();

        assertEquals(List.of("a|ANALYZER|DECISIONS|s|t"), this.spawned);
    }

    @Test
    void refusesAnUnavailableModality() {
        String result = this.tool.execute(Map.of("agent-id", "g", "type", "generator", "modality", "image", "scope", "s", "task", "Draw"), null).join();

        assertEquals("This image service is not available.", result);
        assertTrue(this.spawned.isEmpty());
    }

    @Test
    void refusesAnUnknownModalityByName() {
        String result = this.tool.execute(Map.of("agent-id", "g", "type", "generator", "modality", "smell", "scope", "s", "task", "t"), null).join();

        assertEquals("This smell service is not available.", result);
    }

    @Test
    void refusesAnUnknownTypeOrMissingFields() {
        assertTrue(this.tool.execute(Map.of("agent-id", "x", "type", "wizard", "modality", "text", "scope", "s", "task", "t"), null).join().startsWith("Error"));
        assertTrue(this.tool.execute(Map.of("type", "executor", "modality", "text", "scope", "s", "task", "t"), null).join().startsWith("Error"));
        assertTrue(this.tool.execute(Map.of("agent-id", "x", "type", "executor", "modality", "text", "task", "t"), null).join().contains("scope"));
        assertTrue(this.spawned.isEmpty());
    }

    @Test
    void schemaRequiresEveryParametersAndOffersOnlyAvailableModalities() {
        String schema = this.tool.getParametersJsonSchema();

        assertTrue(schema.contains("\"required\": [\"agent-id\", \"type\", \"modality\", \"scope\", \"task\"]"));
        assertTrue(schema.contains("[\"text\",\"decisions\",\"embeddings\",\"rerank\"]"));
    }

    @Test
    void rosterHasThirteenTypesAndNoMaster() {
        assertEquals(13, AGENT_TYPE.values().length);
        assertNull(AGENT_TYPE.fromKey("master"));
        assertTrue(FinishTaskTool.isFinish("finish_task"));
    }
}
