---
name: Agent Entry File
description: Entry point for AI agents working in mcagents. Summarizes the repository and links to detailed docs, skills, current state, and history.
tags:
  - agents/entry
updated: 2026-12-24
---

# Agent Entry File

> [!info] Audience
> This file and everything under `.agents/` are written for AI agents working in this repository. Human-facing documentation lives in `README.md` and `wiki/` (map: [Wiki Pages](.agents/wiki/wiki-pages.md)).

`mcagents` builds **MCAgents**, the MCPaimon core AI provider. It gives other plugins AI connectivity through OpenRouter and other providers, a tool registry and prompt caching. Talking to players belongs to those plugins. One universal jar runs on SpigotMC, PaperMC and FoliaMC.

## Tech Stack

- Java 25 toolchain, Gradle 9.9.4 multi-project build, convention plugin `io.github.mcengine.build-logic` 0.6.0 from the Gradle Plugin Portal (`build.gradle`, `gradle/wrapper/gradle-wrapper.properties`).
- MCLibs 0.16.0 (`mclibs-*`, compileOnly, from GitHub Packages): the agent contract and shared helpers. A hard dependency at runtime.
- Spigot API (compileOnly), HikariCP, SQLite, MySQL, PostgreSQL and MongoDB storage backends (`common/`).
- JUnit tests per module, run with `./gradlew test`.
- Single version carrier: `project-version` in `gradle.properties`.

## Repository Map

| Path | Purpose |
|------|---------|
| `api/` | The storage contract. |
| `tools/` | Tool permission rule and the agent roster. |
| `common/` | Pure Java: `MCAgentsProvider`, the one API file, and the storage, keys and AI workflow behind it. |
| `bukkit/` | The plugin on the Spigot API: lifecycle, command, events, built-in tools. Holds `plugin.yml` and `DefaultSettings`, and builds the server jar. |
| `skills/` | Published skills for developers of other plugins, one job per file. |
| `wiki/` | Human documentation, not agent docs. |
| `.github/workflows/` | `publish.yml` and `release.yml`. |
| `TOOL_CREATOR.md` | Template for writing a tool, referenced from `README.md` and `wiki/`. Keep it at the root. |

## Key Boundaries

- Other plugins reach MCAgents through `MCAgentsProvider`, which it registers as the MCLibs `AgentService` and under its own class. See [Provider Scope](.agents/architecture/provider-scope.md).
- `MCAgentsPlugin` holds only what the server calls and hands it to `MCAgentsLifecycle`. Put API in `MCAgentsProvider`, never in the plugin class.
- `common/src/main/java/io/github/mcpaimon/mcagents/common/MCAgentsProvider.java` declares the whole API and holds no logic. `bukkit` reaches storage and the AI only through it. Tests enforce both. See [Module Structure](.agents/architecture/module-structure.md).
- `/agents` sets how the AI works for a caller. No command here sends a prompt: `ask` and `chat` come from MCLibs and are run by MCAgentsChat. See [Provider Scope](.agents/architecture/provider-scope.md).
- A master answers alone or gives scoped work to slaves; limits are per player, and normal players are guarded: [Decision 0014](.agents/decisions/0014-master-slaves-and-limits.md).
- No class opens a file; `DiskAccess` gives each plugin its own folder: [Decision 0015](.agents/decisions/0015-no-files-and-disk-access.md).
- The mode of the player decides which tools wait for a confirmation: [Decision 0011](.agents/decisions/0011-agent-mode-of-a-player.md).
- No key ever reaches the AI or an event: [API Key Safety](.agents/security/api-key-safety.md).
- `api`, `tools` and `common` stay pure Java with no Bukkit types.
- Every change is written to the log of MCLibs: `AgentLogEntries` says what a call of `AgentDatabase` changed. Give a new storage function that changes something a case there, with a test, and never log a secret, chat text, a place or an item.

## External Integrations

- MCLibs (`MCEngine/mclibs`) holds the agent contract that MCAgents implements and every consumer, such as MCAgentsChat, calls: [Provider Scope](.agents/architecture/provider-scope.md).
- The MCEngine convention plugin and GitHub Actions supply the build and release pipeline: [Release Workflows](.agents/ci/release-workflows.md), [GitHub Packages Credentials](.agents/build/github-packages-credentials.md).

## Documentation

### Architecture

- [Module Structure and Boundaries](.agents/architecture/module-structure.md): the four modules and their rules
- [Provider Scope](.agents/architecture/provider-scope.md): what the provider owns

### Build, CI and Conventions

- [Gradle Properties](.agents/build/gradle-properties.md): identity keys and version carrier
- [GitHub Packages Credentials](.agents/build/github-packages-credentials.md): environment variables for publishing
- [Release Workflows](.agents/ci/release-workflows.md): Publish and Release workflows
- [Java Code Style](.agents/conventions/java-code-style.md): import and comment rules

### Platforms, Security, Testing and Wiki

- [Server Threading](.agents/platforms/server-threading.md): threads and Folia rules
- [API Key Safety](.agents/security/api-key-safety.md): encryption, the secret and what must never show a key
- [Test Suites](.agents/testing/test-suites.md): test classes and coverage
- [Wiki Pages](.agents/wiki/wiki-pages.md): map of the human `wiki/` pages

## Skills

For changing this repository:

- [Build and Test](.agents/skills/build-and-test/SKILL.md): build modules, run tests, export the jar
- [Prepare a Release](.agents/skills/prepare-release/SKILL.md): cut a `release/{version}` branch
- [Bukkit Shared Core Skill](.agents/skills/shared-core/SKILL.md): write code in `bukkit`
- [Add a Provider Function](.agents/skills/add-provider-function/SKILL.md): add one function to the API
- [Add a Built-In Tool](.agents/skills/add-built-in-tool/SKILL.md): add an AI tool MCAgents ships
- [Maintain Agent Docs](.agents/skills/maintain-agent-docs/SKILL.md): keep these docs current

For using the plugin from another one (published, public contract only):

- [mcagents-add-tool](skills/mcagents-add-tool/SKILL.md): give the AI agents a tool, with its permission node
- [mcagents-ask-agent](skills/mcagents-ask-agent/SKILL.md): send a prompt or a conversation and show the answer
- [mcagents-ask-central-agent](skills/mcagents-ask-central-agent/SKILL.md): ask the agent of the central server
- [mcagents-choose-model](skills/mcagents-choose-model/SKILL.md): list, register and choose models
- [mcagents-guard-key-tools](skills/mcagents-guard-key-tools/SKILL.md): watch or stop the key and model tools with events
- [mcagents-read-prompts](skills/mcagents-read-prompts/SKILL.md): read the saved prompts
- [mcagents-read-settings](skills/mcagents-read-settings/SKILL.md): use the models, address and key of the server
- [mcagents-resolve-credential](skills/mcagents-resolve-credential/SKILL.md): check the model and key of a player
- [mcagents-save-prompt](skills/mcagents-save-prompt/SKILL.md): save a prompt and limit its tools
- [mcagents-store-key](skills/mcagents-store-key/SKILL.md): store, remove and check a key

## State and History

- [Project Status](.agents/state/project-status.md): current state of the repository
- [Open Work](.agents/state/open-work.md): in-progress and planned work
- [Known Issues](.agents/state/known-issues.md): known bugs and limitations
- [History Index](.agents/history/history-index.md): chronological record of changes
- [Decisions Index](.agents/decisions/decisions-index.md): significant technical decisions

## Working Rules

- Before starting a task, read Project Status and Open Work.
- After changing the repository, update the affected `.agents/` files and add a history entry, as described in [Maintain Agent Docs](.agents/skills/maintain-agent-docs/SKILL.md).
