---
name: Project Status
description: Current state of the mcagents repository, including implemented capabilities, build and test health, and versions, as last verified.
tags:
  - agents/state
updated: 2026-12-25
---

# Project Status

> [!abstract] Snapshot
> `project-version` is `8.3.0`. `MCAgentsProvider` is the one API file; it implements the MCLibs `AgentService`.

## Implemented Capabilities

- OpenRouter connectivity, the tool registry, the staged tool workflow and prompt caching, offered as `AgentService`: complete, see [[provider-scope]].
- Storage backends SQLite, MySQL, PostgreSQL, MongoDB and the central API server: complete, see [[module-structure]].
- API keys encrypted with AES-256-GCM and a generated secret: complete, see [[api-key-safety]].
- `/agents token`, `/agents model` and `/agents confirm` with permission nodes: complete, see [[0003-gate-admin-actions-by-op-or-node]].
- Tool calls that wait for a person: complete, see [[0010-a-person-confirms-tool-calls]].
- Per-tool permission nodes and per-player tool filtering: complete, see [[0004-default-true-for-undeclared-tool-nodes]].
- Shared `accounts` table on every backend: complete, see [[0005-key-accounts-to-shared-accounts-table]].
- Universal `MCAgents` jar for SpigotMC, PaperMC and FoliaMC: complete, see [[module-structure]].
- Ten published skills for developers of other plugins in `skills/`: complete, see [[2026-12-24-provider-api]].
- `/agents version check` and one check after every server start, through `PluginVersions` of MCLibs.

## Build and Test Health

| Check | Command | Last Result | Verified |
|-------|---------|-------------|----------|
| Tests | `./gradlew test` | pass, 123 tests | 2026-12-25 |
| Build | `./gradlew build` | pass | 2026-12-25 |

## Versions and Environment

- Project version `8.3.0`: `gradle.properties` (`project-version`).
- Gradle 9.9.4: `gradle/wrapper/gradle-wrapper.properties`.
- Java 25 toolchain from `io.github.mcengine.build-logic` `0.5.0`: `build.gradle`.
- foojay resolver `1.0.0`: `settings.gradle`.
- MCLibs `plugin-libs-*` `0.7.0` (compileOnly): the module `build.gradle` files.
- Spigot API `26.4-R0.1-SNAPSHOT` (compileOnly), HikariCP `7.1.0`, MongoDB driver `5.17.0`: `common/build.gradle`.
- `api-version: '1.20'` in `bukkit/src/main/resources/plugin.yml`.

## Last Change

- [[2026-12-25-security-audit|Security Audit]]
