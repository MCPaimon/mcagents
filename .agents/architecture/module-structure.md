---
name: Module Structure and Boundaries
description: The four mcagents Gradle modules, what each may contain and depend on, which ones publish, and the boundary rules that hold between them.
tags:
  - agents/domain
  - area/architecture
related:
  - "[[provider-scope]]"
  - "[[test-suites]]"
  - "[[gradle-properties]]"
source-paths:
  - settings.gradle
  - build.gradle
  - api/
  - tools/
  - common/
  - bukkit/
updated: 2026-12-26
---

# Module Structure and Boundaries

`mcagents` is a Gradle multi-project build of four modules. All modules share the group `io.github.mcpaimon`, the base package `io.github.mcpaimon.mcagents` and the single `project-version` ([[gradle-properties]]). Sibling modules are wired with `project(':name')` references, never with published coordinates.

## Modules

| Module | Path | Publishes | Holds |
|---|---|---|---|
| api | `api/` | `mcagents-api` | `api.database`: `AgentDatabase`, the asynchronous storage contract, and `AgentMode`, `AgentLimit`, `AiPlatform` and `SelectedModel`. |
| tools | `tools/` | no | `ToolAccess`, the permission rule of a tool, and `tools.agent`: the agent types and the tools a master and its slaves talk with. |
| common | `common/` | `mcagents-common` | `MCAgentsProvider` (the API) and the parts it hands over to: storage, accounts and keys, prompts, the tool and category registries, the AI client and the agent workflow. Depends on `api` and `tools`. |
| bukkit | `bukkit/` | `mcagents-bukkit` | `MCAgentsLifecycle` (started by the main class), `bukkit.config`, `bukkit.storage` (prompts and categories in the settings), `bukkit.guard`, `bukkit.disk`, the `/agents` command, events and the built-in AI tools. Holds `plugin.yml` and `DefaultSettings`, and builds the server jar. |

`AiPlatforms` in the root package of `common` resolves a model name to its provider. `common` packages: `account` (`AccountStore`, `Spending`, `ServerAccess`, `TokenCipher`), `prompt`, `tool`, `client` (chat completions), `workflow` (`AgentRunner`, `MasterAgent`, `SlaveCrew`, `AgentWorkflow`), `central` (central server backend, `GlobalAgent` and `GlobalQuestions`) and `database` (`JdbcAgentDatabase` with `SqlDialect`, `MongoAgentDatabase`).

## Rules and Invariants

- Shared code comes from MCLibs as `compileOnly` and is never copied or shaded: the agent contract, the account key, the shared `accounts` table, the central HTTP client, tool arguments and error texts ([[0007-shared-code-from-mclibs]]).
- `api`, `tools` and `common` stay pure Java. No Bukkit, Paper, Spigot or Folia type. A tool that needs the Spigot API lives in `bukkit`.
- `MCAgentsProvider` is the API file and the only place where an API function is declared and documented. Each function calls one part and returns the answer. It has no loop, stream, cache, lock, log or storage call, and no getter for a part; `ProviderApiFileTest` enforces it ([[0008-one-api-file]]). ^provider-facade
- `MCAgentsProviderFactory` connects the parts. `bukkit` calls only it and the provider, and gives it what it reads from the settings: `ProviderSettings`, `ToolRegistry`, `CategoryRegistry` and `PromptRegistry`.
- `bukkit` never names `AgentDatabase`, `AiPlatforms`, `SavedPrompts`, `AccountPrompts` or anything in `common.account`, `common.central`, `common.client`, `common.database` or `common.workflow`.
- `ArchitectureBoundaryTest` fails the build when `bukkit` names one of them (see [[test-suites]]).
- The package-private `Storage` is the only place that names a concrete backend.
- SQLite, MySQL and PostgreSQL share `JdbcAgentDatabase`. What differs between them belongs in `SqlDialect` and the `schema/mcagents/*.sql` resources.
- One tool contract: MCLibs `AgentTool`. `ToolRegistry#execute` is the only place a tool runs, and it turns every failure into an error text. `AgentMode#asks` decides whether a call waits in `ToolConfirmations`; the AI waits for the answer ([[0011-agent-mode-of-a-player]]).
- `AgentRunner` runs an `AgentWorkflow` for a player with 0 slaves and a `MasterAgent` otherwise. `SlaveCrew` keeps the ids and scopes of the slaves apart and their number below the limit ([[0014-master-slaves-and-limits]]). An `AgentTask` is stopped when it timed out or when the future of the request is done; `AgentWorkflow` checks that before each AI call and tool.
- `Setup` creates the tables. It runs again on the next use when it failed.
- No class opens a file. `PluginDiskAccess` gives each plugin its own folder through `PluginFolder` of MCLibs, and finds the plugin by the calling class ([[0015-no-files-and-disk-access]]). ^no-files
- Threads and Folia rules are in [[server-threading]].
- The published API of this repository is `MCAgentsProvider` in `mcagents-common` and the events in `bukkit.event`. Everything else may change in any version ([[provider-scope]]).

## Build and Publishing

- The root `build.gradle` applies `io.github.mcengine.build-logic` 0.6.0 from the Gradle Plugin Portal and sets only `pluginName` ([[0002-adopt-mcengine-convention-plugin]]). The plugin supplies the repositories, the server APIs, JUnit, the module dependencies of `bukkit`, the `plugin.yml` values and the shaded jar, so `api` has no build file.
- `api`, `common` and `bukkit` publish to the `MCPaimon/mcagents` GitHub Packages repository as `mcagents-{module}`. `tools` does not publish.
- `./gradlew build` leaves the plugin at `build/libs/MCAgents-{version}.jar`.
- `tools` does not publish because nothing outside this repository uses it. `common` publishes for the provider, and `api` because the POM of `common` names it.
- `TOOL_CREATOR.md` at the repository root holds the rules and template for writing a new `AgentTool`. `README.md` and `wiki/` link to it; keep it at the root.
- `skills/` at the root is published on the website, so it holds only the public contract.

## Related

- [[provider-scope|Provider Scope]]: what the provider may and may not do.
- [Bukkit Shared Core Skill](../skills/shared-core/SKILL.md): how to edit `bukkit/`.
