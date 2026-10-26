package io.github.mcpaimon.mcagents.tools.agent;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.tools.AITool;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The tool a manager hands work to its agents with.
 *
 * <p>A manager never does the work itself: every piece of it goes to an agent
 * through this tool, and the agent's answer comes back as the tool's result.
 * The arguments are checked here, so a missing field, an unknown type, or a
 * modality that is not available is answered without spawning anything.</p>
 */
public final class SpawnAgentTool implements AITool {

    /**
     * The name this tool is called by.
     */
    public static final String NAME = "spawn_agent";

    /**
     * The argument naming the agent.
     */
    public static final String AGENT_ID = "agent-id";

    /**
     * The argument naming the kind of agent.
     */
    public static final String TYPE = "type";

    /**
     * The argument naming the modality the agent runs on.
     */
    public static final String MODALITY_ARG = "modality";

    /**
     * The argument carrying the work.
     */
    public static final String TASK = "task";

    /**
     * Runs the agents this tool spawns.
     */
    private final AgentSpawner spawner;

    /**
     * Builds the tool for one manager.
     *
     * @param spawner Runs each agent the manager asks for.
     */
    public SpawnAgentTool(AgentSpawner spawner) {
        this.spawner = spawner;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() {
        return NAME;
    }

    /** {@inheritDoc} */
    @Override
    public String getDescription() {
        return "Spawns an agent to do one task and returns its answer. Give every agent a new agent-id; "
                + "an id is never reused within a session. Call it several times at once to run agents in parallel.";
    }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        StringBuilder types = new StringBuilder();
        for (AGENT_TYPE type : AGENT_TYPE.values()) {
            types.append(types.isEmpty() ? "" : " ").append(type.key()).append(": ").append(type.description());
        }
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"" + AGENT_ID + "\": { \"type\": \"string\", \"description\": \"A new id for this agent, unique within the session, such as executor-1.\" },"
                + "    \"" + TYPE + "\": { \"type\": \"string\", \"enum\": " + keys(AGENT_TYPE.values()) + ", \"description\": \"" + escape(types.toString()) + "\" },"
                + "    \"" + MODALITY_ARG + "\": { \"type\": \"string\", \"enum\": " + availableModalities() + ", \"description\": \"The modality the agent runs on.\" },"
                + "    \"" + TASK + "\": { \"type\": \"string\", \"description\": \"The complete task for the agent, with every detail it needs.\" }"
                + "  },"
                + "  \"required\": [\"" + AGENT_ID + "\", \"" + TYPE + "\", \"" + MODALITY_ARG + "\", \"" + TASK + "\"]"
                + "}";
    }

    /** {@inheritDoc} */
    @Override
    public List<String> getCategories() {
        return List.of("agents");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        String agentId = text(arguments, AGENT_ID);
        String task = text(arguments, TASK);
        if (agentId.isEmpty() || task.isEmpty()) {
            return CompletableFuture.completedFuture("Error: spawn_agent needs both '" + AGENT_ID + "' and '" + TASK + "'.");
        }

        String rawType = text(arguments, TYPE);
        AGENT_TYPE type = AGENT_TYPE.fromKey(rawType);
        if (type == null) {
            return CompletableFuture.completedFuture("Error: unknown agent type '" + rawType + "'. Use one of " + keys(AGENT_TYPE.values()) + ".");
        }

        String rawModality = text(arguments, MODALITY_ARG);
        MODALITY modality = MODALITY.fromKey(rawModality);
        if (modality == null) {
            return CompletableFuture.completedFuture(MODALITY.unavailableMessage(rawModality.isEmpty() ? "unknown" : rawModality));
        }
        if (!modality.isAvailable()) {
            return CompletableFuture.completedFuture(modality.unavailableMessage());
        }

        return this.spawner.spawn(agentId, type, modality, task);
    }

    /**
     * Reads one argument as trimmed text.
     *
     * @param arguments The call's arguments.
     * @param key       The argument to read.
     * @return The text, empty when it is missing.
     */
    private static String text(Map<String, Object> arguments, String key) {
        Object value = (arguments == null) ? null : arguments.get(key);
        return (value == null) ? "" : value.toString().trim();
    }

    /**
     * Writes the keys of some enum constants as a JSON array.
     *
     * @param values The constants.
     * @return The array, such as {@code ["text","rerank"]}.
     */
    private static String keys(Enum<?>[] values) {
        StringBuilder json = new StringBuilder("[");
        for (Enum<?> value : values) {
            json.append(json.length() > 1 ? "," : "").append('"').append(value.name().toLowerCase(java.util.Locale.ROOT)).append('"');
        }
        return json.append(']').toString();
    }

    /**
     * Writes the keys of the available modalities as a JSON array.
     *
     * @return The array.
     */
    private static String availableModalities() {
        return keys(java.util.Arrays.stream(MODALITY.values()).filter(MODALITY::isAvailable).toArray(MODALITY[]::new));
    }

    /**
     * Escapes text for a JSON string.
     *
     * @param text The text.
     * @return The escaped text.
     */
    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
