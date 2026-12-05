---
name: 2026-10-28 Plugin Refactor
description: Task record of the command permission audit and the single-responsibility refactor of MCAgents, released as 6.8.0.
tags:
  - agents/history
  - area/permissions
date: 2026-10-28
related:
  - "[[0003-gate-admin-actions-by-op-or-node]]"
  - "[[module-structure]]"
---

# 2026-10-28 Plugin Refactor

**Status:** done

*Opened on project version 6.7.0; closed on 6.8.0.*

## Goal

MCAgents is easier to read and change, and nothing a normal player should not do
is reachable without a permission node. Every source file has one responsibility,
the oversized provider and client classes are split behind unchanged public
signatures, and every admin or risky path is guarded by a node declared in all
four `plugin.yml` files.

## Objective

* Every command, subcommand, and AI tool path is audited, with its node and
  default. Player-facing ones keep `default: true`; anything that reaches past
  the caller's own account requires a node that defaults to `op`.
* Every node checked in code is declared in the engine, spigotmc, papermc, and
  foliamc `plugin.yml`; the `*` and `admin` parents list every child.
* `MCAgentsProvider`, `MCAgentsAPIClient`, `AIWorkflowEngine`,
  `AbstractMCAgentsPlugin`, `MCAgentsAPI`, and `MCAgentsMongoDB` are split by
  delegating to new internal classes. Public class names, packages, and public
  method signatures stay exactly as they are, because other plugins bind to them
  by reflection and compile against them.
* `./gradlew build` passes; the chain merges in order; Publish and Release are
  green.

## Decisions taken while the owner was away

| Question | Choice |
|---|---|
| Shared instruction set | The `lxagents-agents-base` connector was not available; the local `.agents/` set and the organisation's instruction files were followed. |
| Gate for the AI tools | OP **or** the node, the order `TOOL_CREATOR.md` prescribes, so operators keep working and a server can grant the action to a non-operator. |
| Node names | `mcpaimon.mcagents.admin.model` and `mcpaimon.mcagents.admin.token` under an `admin` parent and the `mcpaimon.mcagents.*` wildcard. |
| Script tools | Left open: an external script is offered to the AI only because the server owner installed it. |
| Version | `6.8.0`: new permission nodes are a new surface, nothing breaks. |

## Tasks

| # | Title | Branch | PR |
|---|---|---|---|
| 1 | Require permissions for admin tool actions | `refactor/command-permissions` | #61 |
| 2 | Split oversized classes | `refactor/single-responsibility` | #62 |
| 3 | Release 6.8.0 | `release/6.8.0` | #63 |

## Progress

### Task 1 — refactor/command-permissions

Audit of every command and tool path:

| Path | Node | Default | Why |
|---|---|---|---|
| `/agents` (alias `/mcagents`) | `mcpaimon.mcagents.command` | `true` | Entry point; checked in the handler and as the command-level `permission:`. |
| `/agents token set` | `mcpaimon.mcagents.command.token` | `true` | Stores the caller's own key; console is refused and pointed at `agents.token`. |
| `/agents model set` | `mcpaimon.mcagents.command.model` | `true` | Selects the caller's own model from the registered list. |
| `create_model` tool | `mcpaimon.mcagents.admin.model` | `op` | Registers a model for every account on the server. |
| `get_token`/`set_token`/`change_token`/`delete_token` on another account | `mcpaimon.mcagents.admin.token` | `op` | Reads or changes another account's key, or spends it. Own account needs no node. |
| `create_prompt`, `add_prompt_tools` | none | — | A player writes only its own prompts; the server writes `prompts.json`. |
| `ask_global` | none | — | Spends the caller's own key. |
| External script tools | none | — | Installed by the server owner; noted as a follow-up. |

* The handlers already checked the command nodes and tab completion already hid
  withheld subcommands; both were verified, not changed.
* The tool checks were OP-only with no node; they now accept OP or the node.
* `wiki/commands.md`, `wiki/tools.md`, and the `TOOL_CREATOR.md` template
  describe the admin nodes.

### Task 2 — refactor/single-responsibility

Every public class name, package, and public method signature is unchanged;
each split delegates to new internal classes.

| Before | After |
|---|---|
| `MCAgentsProvider` | `utils.PromptDispatcher` (credential and every prompt path), `utils.ModelCatalog`, `utils.AccountPromptStore`, `utils.GlobalAgent` (`ask_global`) |
| `MCAgentsAPIClient` | `client.ChatRequests`, `client.OpenRouterTransport`, `client.ChatResponses` |
| `AIWorkflowEngine` | `utils.AgentWorkflow` (one agent's loop) |
| `MCAgentsAPI` | `central.CentralHttp`, `central.CentralRows` |
| `MCAgentsMongoDB` | `mongodb.MongoDocuments`, `mongodb.MongoFilters` |
| `AbstractMCAgentsPlugin` | `bukkit.ProviderSetup`, `bukkit.config.DatabaseOptions` |

* `MCAgentsProvider` stays long (about 1300 lines) because its public
  overloads, nested records and interfaces, and their Javadoc are the API other
  plugins compile against; every body is now a one-line delegation.
* A stale `@param platformId` that broke `:common:javadoc` was removed.
* `ArchitectureBoundaryTest` names the new `common.utils` internals.

### Task 3 — release/6.8.0

* `project-version` 6.7.0 → 6.8.0, `wiki/logs/6/8/0/CHANGELOG.md`, and its row
  in `wiki/README.md`.
* Done: the chain merges in order by rebase; Publish and Release follow the
  release merge.
