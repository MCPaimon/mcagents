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
updated: 2026-12-22
---

# Test Suites

JUnit tests live in `tools`, `common` and `bukkit`. Run them with the commands in [Build and Test](../skills/build-and-test/SKILL.md).

## Structure

| Path | Tests |
|---|---|
| `common/src/test/java/io/github/mcpaimon/mcagents/common/` | `ArchitectureBoundaryTest`, `ApiKeyResolverTest` |
| `common/src/test/java/io/github/mcpaimon/mcagents/common/central/` | `CentralBrainClientTest` |
| `common/src/test/java/io/github/mcpaimon/mcagents/common/database/` | `SharedAccountsTest`, `SQLiteSharedAccountsTest` |
| `common/src/test/java/io/github/mcpaimon/mcagents/common/utils/` | `AgentManagerTest`, `PlatformResolverTest`, `ToolAccessFilteringTest` |
| `bukkit/src/test/java/io/github/mcpaimon/mcagents/bukkit/config/` | `AgentsConfigTest`, `ModalityFilesTest`, `WorkflowConfigTest` |
| `tools/src/test/java/io/github/mcpaimon/mcagents/tools/agent/` | `SpawnAgentToolTest` |

## Key Concepts

- `ArchitectureBoundaryTest` reads the `bukkit` and `platforms/engine` sources and fails the build when one of them names a storage backend, `IAIDatabase`, the workflow client or another `common.utils` internal instead of going through `MCAgentsProvider` ([[module-structure#^provider-facade]]). Those sources are declared as inputs of `:common:test`, so a new violation always re-runs the check.
- `ApiKeyResolverTest` pins the caller-type key rule.
- `SharedAccountsTest` pins the SHA-256 of each canonical `accounts` statement; `SQLiteSharedAccountsTest` covers tables, foreign keys, writes and a second start.
- `CentralBrainClientTest`, `AgentManagerTest`, `PlatformResolverTest` and `ToolAccessFilteringTest` cover the central client, agent sessions, platform resolution and permission filtering of tools.

## Rules and Invariants

- Non-trivial logic in `bukkit` gets a JUnit test in `bukkit/src/test`.
