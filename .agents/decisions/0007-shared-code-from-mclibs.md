---
name: 0007 Shared Code from MCLibs and AgentService as the Only API
description: MCAgents implements the MCLibs AgentService, uses the MCLibs AgentTool as its one tool contract, and keeps no stable provider facade.
tags:
  - agents/decision
date: 2026-12-22
status: accepted
related:
  - "[[provider-scope]]"
  - "[[module-structure]]"
  - "[[0006-provider-facade-boundary]]"
---

# 0007 Shared Code from MCLibs and AgentService as the Only API

## Context

Other plugins reached MCAgents by reflection on `MCAgentsProvider` and `AITool`, each with its own mirror of the types. The names and overloads of the provider could not change, so it had grown to one long facade. MCAgents also carried copies of the shared `accounts` table and the central server client.

## Decision

- Depend on the MCLibs plugin at runtime (`depend` in `plugin.yml`) and compile against its `plugin-libs-*` libraries as `compileOnly`.
- `AgentTool` and `ToolCaller` of MCLibs replace the tool contract and caller type of this repository. There is no adapter between two contracts.
- `MCAgentsService` implements `AgentService` and is registered with Bukkit's services manager. It is the only API for other plugins.
- This supersedes [[0006-provider-facade-boundary]]: `MCAgentsProvider` only connects the parts and hands them out, and its names may change. The part of 0006 that stays is that `bukkit` never names a storage backend or the AI client, which `ArchitectureBoundaryTest` still enforces.

## Update 2026-12-24

[[0008-one-api-file]] replaces the two points above about `MCAgentsService` and `MCAgentsProvider`. The provider implements `AgentService` itself and its names are an API again.

## Consequences

- A change to the agent contract fails the build of a consumer instead of failing at runtime.
- MCAgents needs MCLibs 0.1.0 or newer on the server, and a consumer built for MCAgents 6 does not work with 7.0.0.
- A build needs `GITHUB_ACTOR` and `GITHUB_TOKEN` ([[github-packages-credentials]]).

## Evidence

- `build.gradle`, `platforms/engine/src/main/resources/plugin.yml`, `common/src/main/java/io/github/mcpaimon/mcagents/common/MCAgentsProvider.java`
- [[2026-12-22-optimize-plugin]]
