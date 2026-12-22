package io.github.mcpaimon.mcagents.common.prompt;

import java.util.Arrays;
import java.util.List;

/** The comma-separated form a prompt's tool names are stored and typed in. */
public final class ToolNames {

    private ToolNames() {
    }

    /**
     * Splits a list, dropping blank entries.
     *
     * @param raw The comma-separated names; may be null.
     * @return The names, trimmed.
     */
    public static List<String> parse(String raw) {
        return raw == null ? List.of()
                : Arrays.stream(raw.split(",")).map(String::trim).filter(name -> !name.isEmpty()).toList();
    }

    /**
     * Joins names into the stored form.
     *
     * @param tools The names.
     * @return The comma-separated list.
     */
    public static String join(List<String> tools) {
        return String.join(", ", tools);
    }
}
