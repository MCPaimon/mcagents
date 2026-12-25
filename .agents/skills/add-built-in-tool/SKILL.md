---
name: add-built-in-tool
description: How to add an AI tool that ships inside the mcagents plugin, with its permission node, registration, test and docs. Use it when MCAgents itself, not another plugin, has to give the AI a new tool.
metadata:
  tags: agents/skill area/bukkit
  related: "module-structure api-key-safety"
  updated: "2026-12-24"
---

# Add a Built-In Tool

Adds a tool to the ones MCAgents registers itself.

## When to Use

- The tool works on keys, models, prompts or another thing MCAgents owns. A tool for the data of another plugin belongs in that plugin.

## Prerequisites

- You know whether every player or only operators may use it. If the request does not say, ask first.
- The provider offers what the tool needs. If not, add a function to `common/src/main/java/io/github/mcpaimon/mcagents/common/MCAgentsProvider.java` first.

## Steps

1. Add `{Name}Tool` to `bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/tools/`, package private and final. It implements `io.github.mcengine.mclibs.api.agent.AgentTool` and gets the `MCAgentsProvider` in its constructor.
   - `getName()`: snake_case, unique. `getDescription()`: written for the AI. `getParametersJsonSchema()`: a JSON object schema.
   - `getCategories()`: ids from `CategoryFile`: `account_management`, `system_management`, `admin`, `time`, `climate`.
   - `getPermission()`: `ToolAccess.defaultPermission(getName())`, which is `mcpaimon.mcagents.tool.{name}`, for a tool every player may use. An operator tool uses a constant in `Permissions`.
   - `needsConfirmation()`: true when it changes something that matters ([[0010-a-person-confirms-tool-calls]]).
   - `execute(arguments, caller)`: read arguments with `ToolArguments.text`, call the provider, return the text for the AI. Report a problem as a text that starts with `Error:`.
   - A tool about keys extends `TokenTool`, and one about prompts extends `PromptTool`.
2. When the tool reaches past the caller's own account, start with `AdminAccess.denial(caller, node, action)` and return the denial when there is one.
3. Add it to the list in `BuiltInTools#register`.
4. Declare the node in `bukkit/src/main/resources/plugin.yml`: the entry itself, with `default: true` or `default: op`, and as a child of `mcpaimon.mcagents.tool.*` or `mcpaimon.mcagents.admin`.
5. Add a test in `bukkit/src/test/java/io/github/mcpaimon/mcagents/bukkit/tools/` when the tool has logic. `GetTokenToolTest` shows how to build a provider on SQLite.
6. List the tool in `wiki/tools.md`, and an admin node in `wiki/commands.md`.
7. Run `./gradlew build`.

## Rules

- A tool runs on any thread. Never touch a world, entity or inventory in it directly, and never call `Bukkit.getScheduler()`, which Folia does not have.
- What a tool returns is sent to an AI service. It never holds a key.
- Never write a key into a log, an exception or an event reason.

## Verification

- The build passes.
- The node in `getPermission()` is in `plugin.yml`.
