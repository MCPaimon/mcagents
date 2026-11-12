---
name: tool-permissions
description: Task record for giving every AI tool a permission node and sending a player's request only the tools that player may use, released as 6.9.0.
---

# Tool permissions

**Status:** in progress

*Opened on project version 6.8.1.*

## Goal

A player never pays tokens for tool definitions they cannot use. Every tool has a
permission node, and a request made for a player carries only the tools that player is
allowed to call — an operator, or a holder of the node.

## Objective

* `AITool#getPermission()` exists as a default method; a tool that does not override it
  gets `mcpaimon.mcagents.tool.<tool_name>`.
* The workflow offers a player only usable tools, and only the categories that contain
  one; a tool-restricted prompt drops the provided tools the player cannot use.
* A tool call is refused at run time when the caller may not use the tool.
* The server caller may use every tool. An online player may use a tool when they are
  OP or hold its node. Anyone else only gets tools whose node defaults to `true`.
* A node no plugin declared is registered with `default: true`, so add-ons that have
  not been updated keep their tools for players.
* `create_model` uses `mcpaimon.mcagents.admin.model`; script tools take an optional
  `permission` key.
* Public signatures other plugins bind by reflection stay unchanged.
* `./gradlew build` passes; Publish and Release are green on 6.9.0.

## Decisions taken while the owner was away

| Question | Choice |
|---|---|
| Undeclared nodes | Registered with `default: true`: hiding is for tools a player is not allowed, not for tools a plugin forgot to declare. |
| Script tools | Stay open by default, as decided for 6.8.0; a `permission` key in the tool JSON gates one. |
| Version | `6.9.0`: a new default interface method and new nodes, nothing breaks. |

## Tasks

| # | Title | Branch | PR |
|---|---|---|---|
| 1 | Record the plan | `plan/tool-permissions` | |
| 2 | Gate tools by permission | `feat/tool-permissions` | |
| 3 | Release 6.9.0 | `release/6.9.0` | |

## Progress

### Task 1 — plan/tool-permissions

Record opened. Nothing built yet.
