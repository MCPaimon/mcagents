---
name: 0011 Agent Mode of a Player
description: Each player chooses how often the AI asks before it uses a tool; the mode is kept here and counts in every plugin.
tags:
  - agents/decision
date: 2026-12-26
status: accepted
related:
  - "[[0010-a-person-confirms-tool-calls]]"
---

# 0011 Agent Mode of a Player

## Context

The owner wants a player to choose between an AI that never asks, one that asks before a dangerous tool, and one that asks before every tool, without a setting in every plugin. Decision 0010 only had the second, and the AI ended its turn while a call waited.

## Decision

- `AgentMode` has `AGENTIC`, `FILTER` (the default) and `MANUAL`. `ai_account_mode` keeps it for each player. `AgentRunner` reads it for every request.
- The console has a mode too, stored for the account `server`. It counts for everything that runs as the server. Any other caller has `FILTER`.
- `AgentTool#needsConfirmation` marks a dangerous tool.
- The AI waits for the answer, up to 2 minutes, and gets the result of the call or the refusal (`/agents deny`).
- `set_agent_mode` needs a confirmation, so a text the AI reads cannot lift the check.
- The rest of 0010 stays: the code the AI never sees, one caller, a new permission check, limits.

## Consequences

- In `AGENTIC` nothing protects a player from a text that makes the AI use a dangerous tool. The command and the wiki say so.
- `slave_timeout` is 300 seconds, because the time a person needs counts.
