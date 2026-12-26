package io.github.mcpaimon.mcagents.tools.agent;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The tool a master hands work to its slaves with.
 *
 * <p>A master never does the work itself: every piece of it goes to a slave
 * through this tool, with a scope of its own, and the slave reports when it is done.
 * The arguments are checked here, so a missing field, an unknown type, or a
 * modality that is not available is answered without spawning anything.</p>
 */
public final class SpawnSlaveTool implements AgentTool {

    /**
     * The name this tool is called by.
     */
    public static final String NAME = "spawn_slave";

    /**
     * The argument naming the slave.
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
     * The argument limiting what the slave may work on.
     */
    public static final String SCOPE = "scope";

    /**
     * The argument carrying the work.
     */
    public static final String TASK = "task";

    /** The modalities an agent can run on: those answered with text. */
    private static final List<Modality> AVAILABLE =
            List.of(Modality.TEXT, Modality.DECISIONS, Modality.EMBEDDINGS, Modality.RERANK);

    /**
     * Starts the slaves this tool spawns.
     */
    private final SlaveSpawner spawner;

    /**
     * Builds the tool for one master.
     *
     * @param spawner Starts each slave the master asks for.
     */
    public SpawnSlaveTool(SlaveSpawner spawner) {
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
        return "Spawns a slave to do one task in a scope of its own. It reports to you when it is done. Give every slave a new "
                + "agent-id; an id is never reused within a session. Call it several times at once only for work that "
                + "splits into parts that do not depend on each other.";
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
                + "    \"" + AGENT_ID + "\": { \"type\": \"string\", \"description\": \"A new id for this slave, unique within the session, such as executor-1.\" },"
                + "    \"" + TYPE + "\": { \"type\": \"string\", \"enum\": " + keys(List.of(AGENT_TYPE.values())) + ", \"description\": \"" + escape(types.toString()) + "\" },"
                + "    \"" + MODALITY_ARG + "\": { \"type\": \"string\", \"enum\": " + keys(AVAILABLE) + ", \"description\": \"The modality the slave runs on.\" },"
                + "    \"" + SCOPE + "\": { \"type\": \"string\", \"description\": \"Exactly what this slave may work on and what it must leave to others. It never overlaps with the scope of another slave.\" },"
                + "    \"" + TASK + "\": { \"type\": \"string\", \"description\": \"The complete task for the slave, with every detail it needs.\" }"
                + "  },"
                + "  \"required\": [\"" + AGENT_ID + "\", \"" + TYPE + "\", \"" + MODALITY_ARG + "\", \"" + SCOPE + "\", \"" + TASK + "\"]"
                + "}";
    }

    /** {@inheritDoc} */
    @Override
    public List<String> getCategories() {
        return List.of("agents");
    }

    /** {@inheritDoc} */
    @Override
    public String getPermission() {
        return ToolAccess.defaultPermission(NAME);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        String agentId = ToolArguments.text(arguments, AGENT_ID);
        String task = ToolArguments.text(arguments, TASK);
        String scope = ToolArguments.text(arguments, SCOPE);
        if (agentId.isEmpty() || scope.isEmpty() || task.isEmpty()) {
            return CompletableFuture.completedFuture("Error: spawn_slave needs '" + AGENT_ID + "', '" + SCOPE + "' and '" + TASK + "'.");
        }

        String rawType = ToolArguments.text(arguments, TYPE);
        AGENT_TYPE type = AGENT_TYPE.fromKey(rawType);
        if (type == null) {
            return CompletableFuture.completedFuture("Error: unknown agent type '" + rawType + "'. Use one of " + keys(List.of(AGENT_TYPE.values())) + ".");
        }

        String asked = ToolArguments.text(arguments, MODALITY_ARG).toLowerCase(Locale.ROOT);
        String key = asked.equals("decision") ? Modality.DECISIONS.key() : asked;
        Optional<Modality> modality = AVAILABLE.stream().filter(available -> available.key().equals(key)).findFirst();
        if (modality.isEmpty()) {
            return CompletableFuture.completedFuture("This " + (key.isEmpty() ? "unknown" : key) + " service is not available.");
        }

        return CompletableFuture.completedFuture(this.spawner.spawn(agentId, type, modality.get(), scope, task));
    }

    /**
     * Writes the keys of some enum constants as a JSON array.
     *
     * @param values The constants.
     * @return The array, such as {@code ["text","rerank"]}.
     */
    private static String keys(Collection<? extends Enum<?>> values) {
        StringBuilder json = new StringBuilder("[");
        for (Enum<?> value : values) {
            json.append(json.length() > 1 ? "," : "").append('"').append(value.name().toLowerCase(Locale.ROOT)).append('"');
        }
        return json.append(']').toString();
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
