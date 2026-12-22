---
name: 2026-12-22 Optimize Plugin
description: Task record for building MCAgents from one platform module, moving its shared code to MCLibs and fixing how API keys are kept; closes with release 7.0.0.
tags:
  - agents/history
  - area/build
date: 2026-12-22
---

# 2026-12-22 Optimize Plugin

**Status:** done

*Opened on project version 6.10.0.*

## Goal

Less code to maintain with the same behaviour. The build comes from the convention plugin, one platform module is left, code that other MCEngine family plugins also carry comes from the MCLibs plugin, and every other plugin reaches the AI through the `AgentService` contract of MCLibs. API keys are never shown to an AI and never stored in plain text.

## Tasks

| # | Title | Branch | Scope |
|---|---|---|---|
| 1 | Build with the convention plugin only | `build/convention-plugin` | Gradle files, `platforms/`, build docs |
| 2 | Use MCLibs and give every class one responsibility | `refactor/single-responsibility` | All modules, `AgentService` implementation |
| 3 | Keep keys safe | `fix/key-safety` | Token cipher, token tools, `token.secret`, JDBC connections |
| 4 | Release 7.0.0 | `release/7.0.0` | Version, changelog, `wiki/`, agent docs |

## Progress

### Task 1: build/convention-plugin

- `io.github.mcengine.build-logic` 0.3.0 comes from the Gradle Plugin Portal and supplies the dependencies, `plugin.yml` values and shaded jar that each module configured before.
- `platforms/spigotmc`, `platforms/papermc` and `platforms/foliamc` are gone. Only the engine jar was ever shipped.
- `PlatformSupport` is gone with them: its executor had no caller, because storage and AI calls never use a server scheduler.
- `exportJar` and `ENGINE_PLUGIN_JAR_PATH` are gone; the GitHub release ships the jar. `mcagents-tools` is no longer published.
- `./gradlew build` passes with 61 tests. `plugin.yml` in the jar is unchanged, and the jar lost only the classes named above.

### Task 2: refactor/single-responsibility

- MCAgents depends on MCLibs. `AITool`, `AIAccount`, the `accounts` statements, the central HTTP client and `CallerIdentity` of this repository are gone; the MCLibs types took their place ([[0007-shared-code-from-mclibs]]).
- `MCAgentsService` implements `AgentService` and `SavedPrompts` implements `PromptLibrary`.
- `MCAgentsProvider` became a set of parts with one responsibility each: accounts, keys, prompts, registries, runner. Overloads without a caller are gone.
- One `JdbcAgentDatabase` serves SQLite, MySQL and PostgreSQL. It closes its connection after every call, which the separate PostgreSQL backend did not do in `getAccount`, so its pool ran dry. `DatabaseContractTest` was written against the old SQLite backend first and covers the same promises through the new names.
- `AbstractMCAgentsPlugin`, `MCAgentsCore` and `MCAgentsEnginePlugin` became `MCAgentsPlugin`.
- Fallbacks for old settings are gone: `agents.model`, `server_openrouter_api_key`, `database.type: api`, `database.api`, `prompts.yml` and `test_tools.yml`.
- A request that cannot be answered now fails its future instead of returning the error as the answer.
- `./gradlew build` passes with 66 tests.

### Task 3: fix/key-safety

- `token.secret` no longer runs on a public default: a blank value or `secretkey` is replaced by a random secret in `secret.key`.
- A key that cannot be encrypted is not saved, and a stored value that cannot be decrypted counts as no key.
- `get_token` reports whether a key is set and never the key.
- SQLite checks foreign keys on every connection, not only on the one that created the tables.
- A conversation of the server or of an account without a key can be logged. `ai_log` references `ai_accounts`, so the row is added first with a blank key.
- `delete_token` works with central storage, which refuses a blank key.
- A request that names its tools cannot run another registered tool.
- `prompts.json` and `categories.json` are not overwritten when they cannot be read, and a failed reload keeps the prompts in memory.
- `/agents model set` stores the registered spelling of a model.
- Schema files are found under a Turkish default locale.
- The PostgreSQL connection leak was already gone with the shared JDBC backend of Task 2. No test covers it, because it needs a PostgreSQL server.
- Every fix except the locale one has a test. `./gradlew build` passes with 80 tests.

### Task 4: release/7.0.0

- `project-version` is 7.0.0, with `wiki/logs/7/0/0/CHANGELOG.md` and the state docs.

## Outcome

- Not tested here: MySQL, PostgreSQL and MongoDB storage, and the jar on a running server.
- Limitations that remain are in [[known-issues]].
