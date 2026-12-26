package io.github.mcpaimon.mcagents.tools.agent;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The tool a slave tells its master about something outside its scope with. The slave does not
 * work on it, so two slaves never do the same work, and the master decides who does.
 */
public final class ReportToMasterTool implements AgentTool {

    /** The name this tool is called by. */
    public static final String NAME = "report_to_master";

    private static final String FINDING = "finding";

    private final Consumer<String> report;

    /**
     * Builds the tool for one slave.
     *
     * @param report Receives what the slave found.
     */
    public ReportToMasterTool(Consumer<String> report) {
        this.report = report;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() {
        return NAME;
    }

    /** {@inheritDoc} */
    @Override
    public String getDescription() {
        return "Reports something you found outside your scope to your master, who decides what happens with it. "
                + "Never work on it yourself. Do not use it for the result of your own task.";
    }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"" + FINDING + "\": { \"type\": \"string\", \"description\": \"What you found, with every detail somebody needs to work on it.\" }"
                + "  },"
                + "  \"required\": [\"" + FINDING + "\"]"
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
        String finding = ToolArguments.text(arguments, FINDING);
        if (finding.isEmpty()) {
            return CompletableFuture.completedFuture("Error: report_to_master needs '" + FINDING + "'.");
        }
        this.report.accept(finding);
        return CompletableFuture.completedFuture("Your master has it. Do not work on it. Go on with your own scope.");
    }
}
