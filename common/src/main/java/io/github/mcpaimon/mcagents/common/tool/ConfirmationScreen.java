package io.github.mcpaimon.mcagents.common.tool;

import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.util.List;

/** Shows a person what the AI wants to do, without the AI in between. */
@FunctionalInterface
public interface ConfirmationScreen {

    /**
     * Shows a call that waits.
     *
     * @param caller Who has to confirm it.
     * @param code   The one-time code that confirms it.
     * @param lines  The tool and its arguments, safe to print.
     * @return False when nobody is there to read it.
     */
    boolean show(ToolCaller caller, String code, List<String> lines);
}
