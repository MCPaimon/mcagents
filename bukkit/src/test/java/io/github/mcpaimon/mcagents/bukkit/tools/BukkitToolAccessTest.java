package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.bukkit.permissions.PermissionDefault;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Naming a node that nobody declared must not open the tool to everyone. */
class BukkitToolAccessTest {

    private record NamedTool(String getName, String getPermission) implements AgentTool {
        @Override public String getDescription() { return ""; }
        @Override public String getParametersJsonSchema() { return "{}"; }
        @Override public List<String> getCategories() { return List.of(); }
        @Override public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) { return null; }
    }

    @Test
    void onlyTheDefaultNodeIsForEveryone() {
        assertEquals(PermissionDefault.TRUE, BukkitToolAccess.defaultOf(new NamedTool("clock", null)));
        assertEquals(PermissionDefault.TRUE, BukkitToolAccess.defaultOf(new NamedTool("clock", "mcpaimon.mcagents.tool.clock")));
        assertEquals(PermissionDefault.OP, BukkitToolAccess.defaultOf(new NamedTool("backup", "myserver.admin.backup")));
    }
}
