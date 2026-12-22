package io.github.mcpaimon.mcagents.common.client;

import java.util.Map;

/**
 * A tool the AI asked to run.
 *
 * @param toolName  The tool name.
 * @param arguments The arguments; never null.
 */
public record ToolCall(String toolName, Map<String, Object> arguments) {

    /** A model may leave the arguments out. */
    public ToolCall {
        arguments = arguments == null ? Map.of() : arguments;
    }
}
