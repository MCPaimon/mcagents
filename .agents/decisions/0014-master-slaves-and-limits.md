---
name: 0014 Master, Slaves, Limits and Guard
description: One master answers alone by default; a player can allow slaves with scopes of their own, sets their own limits, and normal players are guarded.
tags:
  - agents/decision
date: 2026-12-26
status: accepted
related:
  - "[[0011-agent-mode-of-a-player]]"
---

# 0014 Master, Slaves, Limits and Guard

## Context

Every prompt ran a manager and at least one agent, also for one step, which cost tokens. The owner wants each player to choose the number of agents and rounds, wants to write to the master while it works, and wants no player to make the AI write code.

## Decision

- The words are master and slave. `AgentLimit.SLAVES` is 0 to 10 or unlimited, 0 by default: `AgentWorkflow` answers as the master. From 1 on `MasterAgent` only delegates.
- The number is a maximum at one time. The master is told to use as few slaves as the task needs. `SlaveCrew.MOST_AT_ONCE` is a technical ceiling of 50 for everybody.
- Each slave has a scope that no other slave has. A slave reports what it finds outside it with `report_to_master`; that wakes the master, which continues a slave (`continue_slave`), spawns another or ignores it.
- `AgentLimit.ITERATIONS` is 1 to 100 or unlimited. `max_workflow_iterations` is the default of 5. `finish_task`, no more calls, or three equal rounds (`RepeatedCalls`) stop an agent without a limit. A change that worked is never run again in a later round (`DoneChanges`), so a tool that changes something must return true from `needsConfirmation()`.
- `ai_account_limits` keeps the limits of a player. A caller that is no player has the defaults.
- `FollowUps` of MCLibs carries messages into a running request. A new message starts the rounds again.
- `guard.prompt` stands before the system prompt of every call of a caller who is not the server, an operator or a holder of `mcpaimon.mcagents.unguarded`. `CodeBlocks` removes code from their answers.

## Consequences

- One step costs one agent.
- An unlimited player can spend every token of their own key; the command warns them.
- The guard cannot be complete, see [[known-issues#^guard-is-a-prompt]].
