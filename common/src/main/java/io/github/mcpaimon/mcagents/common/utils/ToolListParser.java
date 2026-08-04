package io.github.mcpaimon.mcagents.common.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Reads the comma-separated tool list a stored prompt carries.
 *
 * <p>A prompt row keeps its tools as one text column, so every caller that
 * loads one has to split it the same way — trimming the names and dropping the
 * empties a hand-edited file leaves behind. That parsing lives here rather than
 * being repeated at each call site.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class ToolListParser {

    /**
     * Prevents instantiation: this class is a holder of a static parser.
     */
    private ToolListParser() {
    }

    /**
     * Splits a comma-separated tool list into trimmed, non-empty tool names.
     *
     * @param raw The raw comma-separated tool names, possibly {@code null} or blank.
     * @return The parsed tool names; empty when none are given.
     */
    public static List<String> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> tools = new ArrayList<>(Arrays.asList(raw.split(",")));
        tools.replaceAll(String::trim);
        tools.removeIf(String::isBlank);
        return tools;
    }
}
