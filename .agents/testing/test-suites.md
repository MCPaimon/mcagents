---
name: Test Suites
description: Where the mcagents JUnit tests live, what each test class covers, and how the architecture boundary test is wired into the build.
tags:
  - agents/domain
  - area/testing
related:
  - "[[module-structure]]"
  - "[Build and Test](../skills/build-and-test/SKILL.md)"
source-paths:
  - common/src/test/java/
  - bukkit/src/test/java/
  - tools/src/test/java/
updated: 2026-12-26
---

# Test Suites

JUnit tests live in `tools`, `common` and `bukkit`. Run them with the commands in [Build and Test](../skills/build-and-test/SKILL.md).

## Structure

| Path | Tests |
|---|---|
| `common/src/test/java/io/github/mcpaimon/mcagents/common/` | `ArchitectureBoundaryTest`, `ProviderApiFileTest`, `DatabaseContractTest`, `SetupTest`, `SQLiteSharedAccountsTest`, `AiPlatformsTest` |
| `common/.../account/` | `AccountStoreTest` |
| `common/.../central/` | `CentralAgentDatabaseTest`, `GlobalAgentTest` |
| `common/.../tool/` | `ToolRegistryTest`, `ToolConfirmationsTest` |
| `common/.../workflow/` | `MasterAgentTest`, `ToolAccessFilteringTest`, with the fake model client `ScriptedAnswers` |
| `bukkit/src/test/java/io/github/mcpaimon/mcagents/bukkit/` | `MCAgentsProviderTest` |
| `bukkit/.../config/` | `ProviderConfigTest`, `TokenSecretTest` |
| `bukkit/.../command/` | `AgentsCommandTest`, `ModelSubcommandTest`, `KeyQuestionTest` |
| `bukkit/.../storage/` | `PromptSettingsTest` |
| `bukkit/.../tools/` | `GetTokenToolTest`, `BukkitToolAccessTest` |
| `bukkit/.../guard/`, `bukkit/.../disk/` | `PlayerGuardTest`, `PluginDiskAccessTest` |
| `tools/src/test/java/io/github/mcpaimon/mcagents/tools/agent/` | `SpawnSlaveToolTest` |

## Key Concepts

- `ArchitectureBoundaryTest` reads the `bukkit` sources and fails the build when one of them names a `common` internal ([[module-structure#^provider-facade]]). Those sources are declared as inputs of `:common:test`, so a new violation always re-runs the check.
- `DatabaseContractTest` holds what every storage backend promises and runs on SQLite. MySQL, PostgreSQL and MongoDB need a server and have no test.
- `ProviderApiFileTest` reads the source of `MCAgentsProvider` and fails when it holds logic.
- `MCAgentsProviderTest` runs the whole provider on a temporary SQLite file and a local HTTP server that answers like OpenRouter.
- `ToolRegistryTest` covers tools that throw, return null or fail, and the permission check at execution.
- `MCAgentsProviderTest` pins whose key a request spends and that a refused key is read again, `AccountStoreTest` that a key never reaches the database in plain text, `TokenSecretTest` that a public secret is never used and `GetTokenToolTest` that no tool returns a key ([[api-key-safety]]).

## Rules and Invariants

- Non-trivial logic in `bukkit` gets a JUnit test in `bukkit/src/test`.
