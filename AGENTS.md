---
name: Agent Entry File
description: Entry point for AI agents working in mcagents. Summarizes the repository and links to detailed docs, skills, current state, and history.
tags:
  - agents/entry
updated: 2026-12-04
---

# Agent Entry File

> [!info] Audience
> This file and everything under `.agents/` are written for AI agents working in this repository. Human-facing documentation lives in `README.md` and `wiki/` (map: [Wiki Pages](.agents/wiki/wiki-pages.md)).

`mcagents` builds **MCAgents**, the MCPaimon core AI provider. It gives other plugins AI connectivity through OpenRouter, a tool registry and prompt caching. Talking to players belongs to those plugins. One universal jar runs on SpigotMC, PaperMC and FoliaMC.

## Tech Stack

- Java 25 toolchain, Gradle 9.5.0 multi-project build, convention plugin `io.github.mcengine.build-logic` (`build.gradle`, `gradle/wrapper/gradle-wrapper.properties`).
- Spigot API (compileOnly), HikariCP, SQLite, MySQL, PostgreSQL and MongoDB storage backends (`platforms/engine/build.gradle`, `common/`).
- JUnit tests per module, run with `./gradlew test`.
- Single version carrier: `project-version` in `gradle.properties`.

## Repository Map

| Path | Purpose |
|------|---------|
| `api/` | Pure Java interfaces and immutable models. |
| `tools/` | Pure Java tool contracts and the agent roster. |
| `common/` | Pure Java storage and AI workflow behind `MCAgentsProvider`. |
| `bukkit/` | Shared Bukkit core every platform builds on. |
| `platforms/spigotmc/`, `platforms/papermc/`, `platforms/foliamc/` | Thin per-platform entry points. |
| `platforms/engine/` | Universal entry point and the shipped `MCAgents` jar. |
| `wiki/` | Human documentation, not agent docs. |
| `.github/workflows/` | `publish.yml` and `release.yml`. |
| `TOOL_CREATOR.md` | Template for writing a tool, referenced from Java javadoc. Keep it at the root. |

## Key Boundaries

- `bukkit` and the platform modules reach storage and the AI only through `MCAgentsProvider`; `ArchitectureBoundaryTest` enforces it. See [Module Structure](.agents/architecture/module-structure.md).
- `/agents` has only `token` and `model`. No command here sends a prompt. See [Provider Scope](.agents/architecture/provider-scope.md).
- `api`, `tools` and `common` stay pure Java with no Bukkit types.

## External Integrations

- MCPaimon plugins such as MCAgentsChat consume the `mcagents-api`, `mcagents-tools` and `mcagents-common` artifacts and `MCAgentsProvider`. Contract detail: [Provider Scope](.agents/architecture/provider-scope.md).
- The MCEngine convention plugin and GitHub Actions supply the build and release pipeline: [Release Workflows](.agents/ci/release-workflows.md), [GitHub Packages Credentials](.agents/build/github-packages-credentials.md).

## Documentation

### Architecture

- [Module Structure and Boundaries](.agents/architecture/module-structure.md): the eight modules and their rules
- [Provider Scope](.agents/architecture/provider-scope.md): what the provider owns

### Build, CI and Conventions

- [Gradle Properties](.agents/build/gradle-properties.md): identity keys and version carrier
- [GitHub Packages Credentials](.agents/build/github-packages-credentials.md): environment variables for resolving packages
- [Release Workflows](.agents/ci/release-workflows.md): Publish and Release workflows
- [Java Code Style](.agents/conventions/java-code-style.md): import and comment rules

### Platforms, Testing and Wiki

- [SpigotMC Concurrency](.agents/platforms/spigotmc-concurrency.md): SpigotMC scheduling
- [PaperMC Concurrency](.agents/platforms/papermc-concurrency.md): PaperMC scheduling
- [FoliaMC Concurrency](.agents/platforms/foliamc-concurrency.md): Folia region threading
- [Test Suites](.agents/testing/test-suites.md): test classes and coverage
- [Wiki Pages](.agents/wiki/wiki-pages.md): map of the human `wiki/` pages

## Skills

- [Build and Test](.agents/skills/build/build-and-test.md): build modules, run tests, export the jar
- [Prepare a Release](.agents/skills/release/prepare-release.md): cut a `release/{version}` branch
- [Bukkit Shared Core Skill](.agents/skills/bukkit/shared-core.md): write code in `bukkit`
- [SpigotMC Module Skill](.agents/skills/platforms/spigotmc-module.md): change `platforms/spigotmc`
- [PaperMC Module Skill](.agents/skills/platforms/papermc-module.md): change `platforms/papermc`
- [FoliaMC Module Skill](.agents/skills/platforms/foliamc-module.md): change `platforms/foliamc`
- [Maintain Agent Docs](.agents/skills/agent-docs/maintain-agent-docs.md): keep these docs current

## State and History

- [Project Status](.agents/state/project-status.md): current state of the repository
- [Open Work](.agents/state/open-work.md): in-progress and planned work
- [Known Issues](.agents/state/known-issues.md): known bugs and limitations
- [History Index](.agents/history/history-index.md): chronological record of changes
- [Decisions Index](.agents/decisions/decisions-index.md): significant technical decisions

## Working Rules

- Before starting a task, read Project Status and Open Work.
- After changing the repository, update the affected `.agents/` files and add a history entry, as described in [Maintain Agent Docs](.agents/skills/agent-docs/maintain-agent-docs.md).
