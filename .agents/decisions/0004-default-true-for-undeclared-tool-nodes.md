---
name: 0004 Per-Tool Permission Nodes with Default True for Undeclared Nodes
description: Every AI tool has a permission node, a player is offered only usable tools, and a node no plugin declared is registered with default true.
tags:
  - agents/decision
date: 2026-11-12
status: accepted
related:
  - "[[2026-11-12-tool-permissions]]"
---

# 0004 Per-Tool Permission Nodes with Default True for Undeclared Nodes

## Context

Players paid tokens for tool definitions they could not use, and add-on tools registered by older plugins declare no node.

## Decision

`AITool#getPermission()` defaults to `mcpaimon.mcagents.tool.<tool_name>`. The workflow offers a player only tools they may use (OP or the node). `ToolPermissionRegistrar` registers a node no plugin declared with `default: true`, so add-ons that have not been updated keep their tools. Script tools stay open unless their JSON sets a `permission` key. Released as 6.9.0.

## Consequences

- Hiding applies to tools a player is not allowed, not to tools a plugin forgot to declare.
- All four `plugin.yml` files declare `mcpaimon.mcagents.tool.*` and the built-in tool nodes.

## Evidence

- Commit `ba73503` (`feat(tools): offer and run only the tools a caller may use`)
- `tools/`, `bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/tools/BukkitToolAccess.java`
- [[2026-11-12-tool-permissions]]
