**Global Instructions for AI Agents regarding Tool Creation**

This document outlines the strict rules and universal template for creating new `AITool` classes in the MCAgents ecosystem. All AI agents must read and understand this workflow before generating any tool code.

## 1. Importing the Tools Module (compileOnly)

Custom tools are built against the pure Java `tools` submodule, published as `io.github.mcpaimon:mcagents-tools`. Always import it as `compileOnly` — the MCAgents plugin ships the classes at runtime, so they must never be bundled into your jar.

External projects (extensions and standalone tool packs):

```gradle
repositories {
    maven {
        name = "MCPaimon"
        url = "https://maven.pkg.github.com/MCPaimon/mcagents"
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    // The AITool interface (pure Java, no platform types)
    compileOnly 'io.github.mcpaimon:mcagents-tools:1.0.0'

    // Only when the tool logic needs the provider or the data models directly
    compileOnly 'io.github.mcpaimon:common:1.0.0'
}
```

Modules inside this repository use project references instead:

```gradle
dependencies {
    compileOnly project(':tools')
}
```

## 2. Tools Code Structure

- **`tools/`** (`io.github.mcpaimon:mcagents-tools`): pure Java only. It contains the `AITool` interface (`io.github.mcpaimon.mcagents.tools.AITool`) and its own code — no Bukkit, Paper, Spigot, or Folia types are allowed in this module. Because it is platform free, any project can depend on it to create custom tools.
- **`bukkit/`** (`io.github.mcpaimon:bukkit`): the built-in tool implementations in `io.github.mcpaimon.mcagents.bukkit.tools` (token management, model registration, the custom script tool loader) plus the shared `ToolPermissions` checks. Tools that need the Spigot API implement `AITool` here or in an extension, never inside `tools/`.
- **Custom tools**: implement `AITool` in your own project and register the instance through `MCAgentsProvider#registerTool`. The interface contract:
  - `getName()`: unique snake_case tool name the AI calls.
  - `getDescription()`: what the tool does, written for the AI model.
  - `getParametersJsonSchema()`: a valid JSON schema string for the arguments.
  - `getCategories()`: category IDs from `categories.json`.
  - `getPermission()`: the node a player needs before the tool is offered to the AI or run for them (operators always pass, the server is never restricted). Defaults to `mcpaimon.mcagents.tool.<name>`; override it to reuse a node your plugin already declares, and declare the node in every `plugin.yml` with `default: true` for player tools or `default: op` for admin tools.
  - `execute(Map<String, Object> arguments, AIAccount account)`: the tool logic; returns a `CompletableFuture<String>`. The `AIAccount` type comes from the `api` module, which `mcagents-tools` exposes transitively.
- `ToolPermissions` is package private to `io.github.mcpaimon.mcagents.bukkit.tools`; tools outside that package must implement the same fail closed OP and permission checks themselves.

## 3. Clarification Rule (Mandatory)
Before generating any tool code, you MUST verify who the target user of the tool is.
* **If the user does not clarify whether the tool is for "normal players" or "only OP (operators)", you MUST stop and ask the user for clarification.** 
* Player commands/tools typically do not need permission and OP checks, whereas OP commands require strict checks.

## 4. Permission Check Workflow
For tools that require authorization, you must implement the following logical workflow:
> "Check if player is op if not then check if player have permission if not then denied it"

## 5. Universal Code Template
Use the following universal Java template when generating a new tool. Replace placeholders with appropriate tool logic, parameters, and categories.

```java
package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.tools.AITool;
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
        
        // Permission Check: the server, online OP players, or holders of the node (fails closed).
        // Declare the node in all four plugin.yml files with default: op, and name it in Permissions.
        Optional<String> denied = ToolPermissions.requireOp(account, Permissions.ADMIN_MODEL, "register new models");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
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
