package io.github.mcpaimon.mcagents.tools.agent;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnAgentToolTest {

    private final List<String> spawned = new ArrayList<>();

    private final SpawnAgentTool tool = new SpawnAgentTool((agentId, type, modality, task) -> {
        this.spawned.add(agentId + "|" + type + "|" + modality + "|" + task);
        return CompletableFuture.completedFuture("answer from " + agentId);
    });

    @Test
    void spawnsAnAgentForAnAvailableModality() {
        String result = this.tool.execute(Map.of("agent-id", "executor-1", "type", "Executor",
                "modality", "text", "task", "Find the time"), null).join();

        assertEquals("answer from executor-1", result);
        assertEquals(List.of("executor-1|EXECUTOR|TEXT|Find the time"), this.spawned);
    }

    @Test
    void acceptsTheSingularDecision() {
        this.tool.execute(Map.of("agent-id", "a", "type", "analyzer", "modality", "decision", "task", "t"), null).join();

        assertEquals(List.of("a|ANALYZER|DECISIONS|t"), this.spawned);
    }

    @Test
    void refusesAnUnavailableModality() {
        String result = this.tool.execute(Map.of("agent-id", "g", "type", "generator", "modality", "image", "task", "Draw"), null).join();

        assertEquals("This image service is not available.", result);
        assertTrue(this.spawned.isEmpty());
    }

    @Test
    void refusesAnUnknownModalityByName() {
        String result = this.tool.execute(Map.of("agent-id", "g", "type", "generator", "modality", "smell", "task", "t"), null).join();

        assertEquals("This smell service is not available.", result);
    }

    @Test
    void refusesAnUnknownTypeOrMissingFields() {
        assertTrue(this.tool.execute(Map.of("agent-id", "x", "type", "wizard", "modality", "text", "task", "t"), null).join().startsWith("Error"));
        assertTrue(this.tool.execute(Map.of("type", "executor", "modality", "text", "task", "t"), null).join().startsWith("Error"));
        assertTrue(this.spawned.isEmpty());
    }

    @Test
    void schemaRequiresAllFourParametersAndOffersOnlyAvailableModalities() {
        String schema = this.tool.getParametersJsonSchema();

        assertTrue(schema.contains("\"required\": [\"agent-id\", \"type\", \"modality\", \"task\"]"));
        assertTrue(schema.contains("[\"text\",\"decisions\",\"embeddings\",\"rerank\"]"));
    }

    @Test
    void rosterHasThirteenTypesAndNineModalities() {
        assertEquals(13, AGENT_TYPE.values().length);
        assertEquals(9, MODALITY.values().length);
        assertNull(AGENT_TYPE.fromKey("manager"));
        assertTrue(FinishTaskTool.isFinish("finish_task"));
    }
}
