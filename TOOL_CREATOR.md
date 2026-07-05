**Global Instructions for AI Agents regarding Tool Creation**

This document outlines the strict rules and universal template for creating new `AITool` classes in the MCAgents ecosystem. All AI agents must read and understand this workflow before generating any tool code.

## 1. Clarification Rule (Mandatory)
Before generating any tool code, you MUST verify who the target user of the tool is.
* **If the user does not clarify whether the tool is for "normal players" or "only OP (operators)", you MUST stop and ask the user for clarification.** 
* Player commands/tools typically do not need permission and OP checks, whereas OP commands require strict checks.

## 2. Permission Check Workflow
For tools that require authorization, you must implement the following logical workflow:
> "Check if player is op if not then check if player have permission if not then denied it"

## 3. Universal Code Template
Use the following universal Java template when generating a new tool. Replace placeholders with appropriate tool logic, parameters, and categories.

```java
package io.github.mcpaimon.bukkit.tools;

import io.github.mcpaimon.api.model.AIAccount;
import io.github.mcpaimon.api.tools.AITool;
import io.github.mcpaimon.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Universal Tool Template for MCAgents.
 */
public class UniversalCustomTool implements AITool {

    private final MCAgentsProvider provider;

    public UniversalCustomTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    @Override
    public String getName() {
        return "custom_tool_name";
    }

    @Override
    public String getDescription() {
        return "Description of what this tool does for the AI to understand.";
    }

    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"exampleParam\": { \"type\": \"string\", \"description\": \"An example parameter\" }"
                + "  },"
                + "  \"required\": [\"exampleParam\"]"
                + "}";
    }

    @Override
    public List<String> getCategories() {
        // Specify relevant categories from categories.json
        return List.of("custom_category");
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        
        // ========================================================================
        // Permission Workflow: 
        // "check if player is op if not then check if player have permission if not then denied it"
        // ========================================================================
        
        // Permission Check: console or online OP players only (fails closed)
        Optional<String> denied = ToolPermissions.requireOp(account, "register new models");
        if (denied.isPresent()) {
            // TODO: Implement specific permission node check here for non-OP players if applicable.
            // If the player is NOT OP and DOES NOT have the specific permission, then return denied.
            // Example: if (!PlayerHasPermission(account, "specific.node")) {
            return CompletableFuture.completedFuture(denied.get());
            // }
        }

        // ========================================================================
        // Tool Logic Execution
        // ========================================================================
        String exampleParam = (String) arguments.get("exampleParam");
        
        if (exampleParam == null || exampleParam.isBlank()) {
            return CompletableFuture.completedFuture("Error: Missing 'exampleParam'.");
        }

        // Process tool logic...
        return CompletableFuture.completedFuture("Success: Action completed with parameter '" + exampleParam + "'.");
    }
}
```
