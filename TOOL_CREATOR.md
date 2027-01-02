**Global Instructions for AI Agents regarding Tool Creation**

This document outlines the strict rules and universal template for creating new AI tools for MCAgents. All AI agents must read and understand this workflow before generating any tool code.

## 1. The Contract (compileOnly)

A tool implements `AgentTool`, an interface of the MCLibs plugin. Always import MCLibs as `compileOnly`: the server loads it as a plugin, so its classes must never be bundled into your jar. No dependency on MCAgents is needed.

```gradle
repositories {
    maven {
        url = 'https://maven.pkg.github.com/MCEngine/mclibs'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    // AgentTool and ToolCaller (pure Java, no platform types)
    compileOnly 'io.github.mcengine:mclibs-api:0.12.0'
    // ToolArguments, which reads what the AI passed
    compileOnly 'io.github.mcengine:mclibs-common:0.12.0'
    // AgentServices, which registers the tools
    compileOnly 'io.github.mcengine:mclibs-bukkit:0.12.0'
}
```

In `plugin.yml`, add `depend: [MCLibs]` and `softdepend: [MCAgents]`.

## 2. Tools Code Structure

- **In your own plugin**: implement `AgentTool` and register the instances with `AgentServices.register(plugin, tools)` when the plugin enables. Without MCAgents that call only logs a line.
- **In this repository**: the built-in tools are in `io.github.mcpaimon.mcagents.bukkit.tools`. Add a new one to `BuiltInTools`. MCLibs is already on the compile path.
- The interface contract:
  - `getName()`: unique snake_case tool name the AI calls.
  - `getDescription()`: what the tool does, written for the AI model.
  - `getParametersJsonSchema()`: a valid JSON schema string for the arguments.
  - `getCategories()`: category IDs from `categories` in the settings of MCAgents. Add your own with `AgentService#registerCategory`.
  - `getPermission()`: the node a player needs before the tool is offered to the AI or run for them (operators always pass, the server is never restricted). Declare the node in your `plugin.yml` with `default: true` for player tools or `default: op` for admin tools. A node of your own that nobody declared is for operators. A built-in tool returns `ToolAccess.defaultPermission(getName())`, which is `mcpaimon.mcagents.tool.<name>`.
  - `needsConfirmation()`: return `true` for a tool that installs, deletes or changes something that matters. In the mode `filter`, the default, the person is shown each call and has to confirm it before it runs; `/agents mode` lets them choose to be asked for every tool, or for none. The default is `false`.
  - `execute(Map<String, Object> arguments, ToolCaller caller)`: the tool logic; returns a `CompletableFuture<String>`. It may run on any thread, so never touch the world or an inventory in it directly.
- A tool reports a problem as a text that starts with `Error:`, so the AI can act on it. A tool that throws or whose future fails does not break the run; the AI is told that it failed.
- `AdminAccess` is package private to the built-in tools. A tool in another plugin implements the same fail closed OP and permission checks itself.

## 3. Clarification Rule (Mandatory)
Before generating any tool code, you MUST verify who the target user of the tool is.
* **If the user does not clarify whether the tool is for "normal players" or "only OP (operators)", you MUST stop and ask the user for clarification.** 
* Player commands/tools typically do not need permission and OP checks, whereas OP commands require strict checks.

## 4. Permission Check Workflow
For tools that require authorization, you must implement the following logical workflow:
> "Check if player is op if not then check if player have permission if not then denied it"

## 5. Universal Code Template
Use the following universal Java template when generating a new tool in this repository. Replace placeholders with appropriate tool logic, parameters, and categories.

```java
package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.bukkit.Permissions;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Does one thing for the AI. */
final class UniversalCustomTool implements AgentTool {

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
        // Specify relevant categories
        return List.of("custom_category");
    }

    @Override
    public String getPermission() {
        // Declare the node in plugin.yml with default: op, and name it in Permissions.
        // A tool every player may use returns ToolAccess.defaultPermission(getName()) instead.
        return Permissions.ADMIN_PROVIDER;
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        // ========================================================================
        // Permission Workflow:
        // "check if player is op if not then check if player have permission if not then denied it"
        // ========================================================================
        Optional<String> denial = AdminAccess.denial(caller, Permissions.ADMIN_PROVIDER, "add AI providers");
        if (denial.isPresent()) {
            return CompletableFuture.completedFuture(denial.get());
        }

        // ========================================================================
        // Tool Logic Execution
        // ========================================================================
        String exampleParam = ToolArguments.text(arguments, "exampleParam");
        if (exampleParam.isEmpty()) {
            return CompletableFuture.completedFuture("Error: Missing 'exampleParam'.");
        }

        // Process tool logic...
        return CompletableFuture.completedFuture("Success: Action completed with parameter '" + exampleParam + "'.");
    }
}
```
