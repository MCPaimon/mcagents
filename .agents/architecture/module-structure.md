---
name: Module Structure and Boundaries
description: The eight mcagents Gradle modules, what each may contain and depend on, which ones publish, and the boundary rules that hold between them.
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
updated: 2026-12-04
---

# Module Structure and Boundaries

`mcagents` is a Gradle multi-project build of eight modules. All modules share the group `io.github.mcpaimon`, the base package `io.github.mcpaimon.mcagents` and the single `project-version` ([[gradle-properties]]). Sibling modules are wired with `project(':name')` references, never with published coordinates.

## Modules

| Module | Path | Publishes | Holds |
|---|---|---|---|
| api | `api/` | `mcagents-api` | Pure Java interfaces and immutable models: `api.database` (`IAIDatabase`), `api.model` (the `AI*` records), `api.provider` (`IAIAccountProvider`). Async through `CompletableFuture`. |
| tools | `tools/` | `mcagents-tools` | Pure Java tool contracts: `AITool`, `ToolAccess`, and the agent roster in `tools.agent`. Depends on `api` only. |
| common | `common/` | `mcagents-common` | Pure Java storage (SQLite, MySQL, PostgreSQL, MongoDB, the central server client in `common.central`) and the AI workflow, behind `MCAgentsProvider`. Depends on `api` and `tools`. |
| bukkit | `bukkit/` | `mcagents-bukkit` | Shared Bukkit core on the Spigot API: `AbstractMCAgentsPlugin`, `ProviderSetup`, `bukkit.config`, `Permissions`, `bukkit.account.CallerIdentity`, the `/agents` command, the tab completer, file storage, events and the built-in AI tools. Never depends on a platform module. |
| spigotmc | `platforms/spigotmc/` | no | SpigotMC entry point and `SpigotPlatformSupport`. Builds `MCAgentsSpigotMC`. |
| papermc | `platforms/papermc/` | no | PaperMC entry point and `PaperPlatformSupport`. Builds `MCAgentsPaperMC`. |
| foliamc | `platforms/foliamc/` | no | FoliaMC entry point and `FoliaPlatformSupport`. Builds `MCAgentsFoliaMC`. |
| engine | `platforms/engine/` | no | `MCAgentsEnginePlugin` detects the server at enable time and installs the matching `PlatformSupport`. Bundles the other three platform modules into the universal `MCAgents` jar. |

## Rules and Invariants

- `api` and `tools` stay pure Java. No Bukkit, Paper, Spigot or Folia type and no database driver. Tool implementations that need the Spigot API live in `bukkit` or in extensions, never in `tools`.
- `common` stays pure Java and owns storage and the AI workflow only.
- `MCAgentsProvider` is the whole public surface of `common`. It is a facade with no logic of its own: the work lives in `common.utils`, `common.database` and `common.client`, which `bukkit` and the platform modules may not name. Add a new responsibility in `common.utils` and delegate to it from the provider. ^provider-facade
- The package-private `DatabaseFactory` is the only place that names a concrete backend. Callers build a provider with `MCAgentsProvider.create(...)`.
- `ArchitectureBoundaryTest` fails the build when `bukkit` or a platform module names `IAIDatabase`, a backend, the workflow client or a `common.utils` internal (see [[test-suites]]).
- `bukkit` holds shared platform logic. `AbstractMCAgentsPlugin` owns the enable and disable lifecycle and `MCAgentsCore` the feature wiring. Anything that would appear in all three platform modules belongs here.
- Platform modules are thin. Each supplies one `PlatformSupport` (its async executor) and nothing else. A new platform means a new `PlatformSupport`, not a new bootstrap.
- The plugin's own persistence and AI calls run on `CompletableFuture` threads, not on a server scheduler. Work that must go back to the server uses `AbstractMCAgentsPlugin.getAsyncExecutor()`.
- Keep public class names, packages and public method signatures of `MCAgentsProvider` and the other published classes stable: other plugins compile against them and bind to them by reflection.

## Build and Publishing

- The root `build.gradle` applies the MCEngine convention plugin `io.github.mcengine.build-logic`, resolved from GitHub Packages in `settings.gradle` ([[0002-adopt-mcengine-convention-plugin]], credentials in [[github-packages-credentials]]).
- `api`, `tools`, `common` and `bukkit` publish to the `MCPaimon/mcagents` GitHub Packages repository with the artifact ids above. `tools` is added through `publishedModules` in the root `build.gradle`.
- Platform modules are shipped as plugin jars and must not carry `maven-publish`.
- Only `platforms/engine/build.gradle` registers `exportJar`; the three platform `build.gradle` files state that they have none.
- `TOOL_CREATOR.md` at the repository root holds the rules and template for writing a new `AITool`. It is referenced from Javadoc in `bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/tools/`; keep it at the root.

## Related

- [[provider-scope|Provider Scope]]: what the provider may and may not do.
- [Bukkit Shared Core Skill](../skills/shared-core/SKILL.md): how to edit `bukkit/`.
