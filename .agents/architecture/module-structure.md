---
name: Module Structure and Boundaries
description: The five mcagents Gradle modules, what each may contain and depend on, which ones publish, and the boundary rules that hold between them.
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
  - platforms/
updated: 2026-12-22
---

# Module Structure and Boundaries

`mcagents` is a Gradle multi-project build of five modules. All modules share the group `io.github.mcpaimon`, the base package `io.github.mcpaimon.mcagents` and the single `project-version` ([[gradle-properties]]). Sibling modules are wired with `project(':name')` references, never with published coordinates.

## Modules

| Module | Path | Publishes | Holds |
|---|---|---|---|
| api | `api/` | `mcagents-api` | Pure Java interfaces and immutable models: `api.database` (`IAIDatabase`), `api.model` (the `AI*` records), `api.provider` (`IAIAccountProvider`). Async through `CompletableFuture`. |
| tools | `tools/` | no | Pure Java tool contracts: `AITool`, `ToolAccess`, and the agent roster in `tools.agent`. Depends on `api` only. |
| common | `common/` | `mcagents-common` | Pure Java storage (SQLite, MySQL, PostgreSQL, MongoDB, the central server client in `common.central`) and the AI workflow, behind `MCAgentsProvider`. Depends on `api` and `tools`. |
| bukkit | `bukkit/` | `mcagents-bukkit` | Shared Bukkit core on the Spigot API: `AbstractMCAgentsPlugin`, `ProviderSetup`, `bukkit.config`, `Permissions`, `bukkit.account.CallerIdentity`, the `/agents` command, the tab completer, file storage, events and the built-in AI tools. Never depends on `platforms/engine`. |
| engine | `platforms/engine/` | no | `MCAgentsEnginePlugin`, `plugin.yml` and `config.yml`. Bundles the other modules into the `MCAgents` jar, which runs on SpigotMC, PaperMC and Folia. |

## Rules and Invariants

- `api` and `tools` stay pure Java. No Bukkit, Paper, Spigot or Folia type and no database driver. Tool implementations that need the Spigot API live in `bukkit` or in extensions, never in `tools`.
- `common` stays pure Java and owns storage and the AI workflow only.
- `MCAgentsProvider` is the whole public surface of `common`. It is a facade with no logic of its own: the work lives in `common.utils`, `common.database` and `common.client`, which `bukkit` and `platforms/engine` may not name. Add a new responsibility in `common.utils` and delegate to it from the provider. ^provider-facade
- The package-private `DatabaseFactory` is the only place that names a concrete backend. Callers build a provider with `MCAgentsProvider.create(...)`.
- `ArchitectureBoundaryTest` fails the build when `bukkit` or `platforms/engine` names `IAIDatabase`, a backend, the workflow client or a `common.utils` internal (see [[test-suites]]).
- `AbstractMCAgentsPlugin` owns the enable and disable lifecycle and `MCAgentsCore` the feature wiring.
- Threads and Folia rules are in [[server-threading]].
- Keep public class names, packages and public method signatures of `MCAgentsProvider` and the other published classes stable: other plugins compile against them and bind to them by reflection.

## Build and Publishing

- The root `build.gradle` applies `io.github.mcengine.build-logic` 0.3.0 from the Gradle Plugin Portal and sets only `pluginName` ([[0002-adopt-mcengine-convention-plugin]]). The plugin supplies the repositories, the server APIs, JUnit, the module dependencies of `bukkit` and `engine`, the `plugin.yml` values and the shaded jar, so `api` and `platforms/engine` have no build file.
- `api`, `common` and `bukkit` publish to the `MCPaimon/mcagents` GitHub Packages repository as `mcagents-{module}`. `tools` and `engine` do not publish.
- `./gradlew build` leaves the plugin at `platforms/engine/build/libs/MCAgents-{version}.jar`.
- `TOOL_CREATOR.md` at the repository root holds the rules and template for writing a new `AITool`. It is referenced from Javadoc in `bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/tools/`; keep it at the root.

## Related

- [[provider-scope|Provider Scope]]: what the provider may and may not do.
- [Bukkit Shared Core Skill](../skills/shared-core/SKILL.md): how to edit `bukkit/`.
