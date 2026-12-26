package io.github.mcpaimon.mcagents.api.database;

import io.github.mcengine.mclibs.api.agent.AgentTool;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** How often a player or the console is asked before the AI uses a tool for them. A permission node counts in every mode. */
public enum AgentMode {

    /** Never asks. */
    AGENTIC,
    /** Asks before a tool that says it needs a confirmation. */
    FILTER,
    /** Asks before every tool. */
    MANUAL;

    /** The mode of a player and a console that chose none, and of every other account. */
    public static final AgentMode DEFAULT = FILTER;

    /** {@return the name people type and the storage keeps} */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Tells whether a person has to confirm a call.
     *
     * @param tool The tool the AI wants to use.
     * @return True when the call waits.
     */
    public boolean asks(AgentTool tool) {
        return switch (this) {
            case AGENTIC -> false;
            case FILTER -> tool.needsConfirmation();
            case MANUAL -> true;
        };
    }

    /**
     * Finds a mode by its name.
     *
     * @param key The name, in any case.
     * @return The mode, empty when there is none.
     */
    public static Optional<AgentMode> of(String key) {
        return Arrays.stream(values()).filter(mode -> mode.key().equalsIgnoreCase(key)).findFirst();
    }
}
