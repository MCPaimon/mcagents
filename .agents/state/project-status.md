---
name: Project Status
description: Current state of the mcagents repository, including implemented capabilities, build and test health, and versions, as last verified.
tags:
  - agents/state
updated: 2026-12-04
---

# Project Status

> [!abstract] Snapshot
> `project-version` is `6.10.0` (released 2026-11-15 per `wiki/README.md`). The provider, tool permission filtering and the shared `accounts` table are implemented. No code change is in progress on `master`.

## Implemented Capabilities

- OpenRouter connectivity, the tool registry, the staged tool workflow and prompt caching behind `MCAgentsProvider`: complete, see [[provider-scope]].
- Storage backends SQLite, MySQL, PostgreSQL, MongoDB and the central API server: complete, see [[module-structure]].
- `/agents token` and `/agents model` with permission nodes: complete, see [[0003-gate-admin-actions-by-op-or-node]].
- Per-tool permission nodes and per-player tool filtering: complete, see [[0004-default-true-for-undeclared-tool-nodes]].
- Shared `accounts` table on every backend: complete, see [[0005-key-accounts-to-shared-accounts-table]].
- Universal `MCAgents` jar for SpigotMC, PaperMC and FoliaMC: complete, see [[module-structure]].

## Build and Test Health

| Check | Command | Last Result | Verified |
|-------|---------|-------------|----------|
| Tests | `./gradlew test` | not run (JDK 25 toolchain not available in the docs environment) | 2026-12-04 |
| Build | `./gradlew build` | not run (JDK 25 toolchain not available in the docs environment) | 2026-12-04 |

## Versions and Environment

- Project version `6.10.0`: `gradle.properties` (`project-version`).
- Gradle 9.5.0: `gradle/wrapper/gradle-wrapper.properties`.
- Java 25 toolchain from `io.github.mcengine.build-logic` `0.1.0`: `build.gradle`.
- foojay resolver `1.0.0`: `settings.gradle`.
- Spigot API `26.3-R0.1-SNAPSHOT` (compileOnly), HikariCP `7.0.2`, MongoDB driver `5.7.0`: `platforms/engine/build.gradle`.
- `api-version: '1.20'` in every `plugin.yml` under `platforms/*/src/main/resources/`.

## Last Change

- [[2026-12-04-update-agent-docs|2026-12-04 Rebuild the agent docs to the agent docs rules]]
