---
name: 0003 Gate Admin Tool Actions by OP or Permission Node
description: AI tool actions that reach past the caller's own account are allowed for operators or holders of an op-default permission node.
tags:
  - agents/decision
date: 2026-10-28
status: accepted
related:
  - "[[2026-10-28-plugin-refactor]]"
---

# 0003 Gate Admin Tool Actions by OP or Permission Node

> The node `mcpaimon.mcagents.admin.model` and `create_model` are gone since 11.0.0: [[2027-01-02-player-model]].

## Context

Admin tool actions (`create_model`, and token actions on another account) were OP-only with no node, so a server could not grant them to a non-operator.

## Decision

Accept OP or the node, in the order `TOOL_CREATOR.md` prescribes. Nodes are `mcpaimon.mcagents.admin.model` and `mcpaimon.mcagents.admin.token` under an `admin` parent and the `mcpaimon.mcagents.*` wildcard, defaulting to `op`. Player-facing commands keep `default: true`. Released as 6.8.0.

## Consequences

- Every node checked in code must be declared in `platforms/engine/src/main/resources/plugin.yml`.

## Evidence

- Commit `4034882` (`feat(permissions): guard admin tool actions with op-default nodes`)
- `bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/tools/ToolPermissions.java`
- [[2026-10-28-plugin-refactor]]
