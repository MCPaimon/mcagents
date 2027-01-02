---
name: Project Status
description: Current state of the mcagents repository, including implemented capabilities, build and test health, and versions, as last verified.
tags:
  - agents/state
updated: 2027-01-02
---

# Project Status

> [!abstract] Snapshot
> `project-version` is `10.4.1`. `MCAgentsProvider` is the one API file; it implements the MCLibs `AgentService`.

## Implemented Capabilities

- Connectivity to OpenRouter and other providers ([[0012-ai-providers]]), the tool registry, the staged tool workflow and prompt caching, offered as `AgentService`: complete, see [[provider-scope]].
- Storage backends SQLite, MySQL, PostgreSQL, MongoDB and the central API server: complete, see [[module-structure]].
- API keys encrypted with AES-256-GCM and a generated secret: complete, see [[api-key-safety]].
- Every `/agents` subcommand with permission nodes: complete, see [[0003-gate-admin-actions-by-op-or-node]].
- Tool calls that wait for a person, and the mode of each player: complete, see [[0011-agent-mode-of-a-player]].
- `/agents ask` and `chat`, settings in the database of MCLibs: complete, see [[0013-settings-and-ask-from-mclibs]].
- Per-tool permission nodes and per-player tool filtering: complete, see [[0004-default-true-for-undeclared-tool-nodes]].
- Shared `accounts` table on every backend: complete, see [[0005-key-accounts-to-shared-accounts-table]].
- Universal `MCAgents` jar for SpigotMC, PaperMC and FoliaMC: complete, see [[module-structure]].
- Ten published skills for developers of other plugins in `skills/`: complete, see [[2026-12-24-provider-api]].
- One master per message, slaves with scopes, limits of each player and the guard: complete, see [[0014-master-slaves-and-limits]].
- One key and model of the server for the console and every operator: complete, see [[0016-server-key-for-operators]].
- No files, and `DiskAccess` for every plugin: complete, see [[0015-no-files-and-disk-access]].
- Tab completion of every `/agents` subcommand, registered by `AgentsCommand#register`: complete, see [[2026-12-26-tab-completion]].
- The read-only tools `find_player` and `list_online_players` in every conversation: complete, see [[2027-01-02-confirm-buttons-and-player-tools]].
- `/agents version check` and one check after every server start, through `PluginVersions` of MCLibs.
- `/agents log`, and every change in the event and audit log of MCLibs: complete, see [[2026-12-28-event-and-audit-log]]

## Build and Test Health

| Check | Command | Last Result | Verified |
|-------|---------|-------------|----------|
| Tests | `./gradlew test` | passed | 2026-12-28 |
| Build | `./gradlew build` | passed | 2026-12-28 |

## Versions and Environment

- Project version `10.4.1`: `gradle.properties` (`project-version`).
- Gradle 9.9.4: `gradle/wrapper/gradle-wrapper.properties`.
- Java 25 toolchain from `io.github.mcengine.build-logic` `0.6.0`: `build.gradle`.
- foojay resolver `1.0.0`: `settings.gradle`.
- MCLibs `mclibs-*` `0.16.0` (compileOnly): the module `build.gradle` files.
- Spigot API `26.4-R0.1-SNAPSHOT` (compileOnly), HikariCP `7.1.0`, MongoDB driver `5.17.0`: `common/build.gradle`.
- `api-version: '1.20'` in `bukkit/src/main/resources/plugin.yml`.

## Last Change

- [[2027-01-02-changes-run-once|Changes Run Once]]
- [[2027-01-02-confirm-buttons-and-player-tools|Confirm Buttons and Player Tools]]
