---
name: 2026-12-24 Provider API
description: Task record for making MCAgentsProvider the one API file of MCAgents and giving every job another plugin has with it a skill.
tags:
  - agents/history
  - area/architecture
date: 2026-12-24
---

# 2026-12-24 Provider API

**Status:** done, not released

## Goal

One class holds the whole API of the plugin, and an agent can use or change it with nothing but a `SKILL.md`. Planned for version 8.0.0.

## Progress

### refactor/provider-api

- `MCAgentsProvider` implements `AgentService` and adds the functions for prompts, keys, models and the central server's agent ([[0008-one-api-file]]). `MCAgentsService` is gone.
- `MCAgentsProviderFactory` connects the parts.
- `SavedPrompts` moved from `bukkit` to `common` and now also decides between the server's and an account's prompts, which two tools did before. `PromptRegistry` reads the kept prompts itself.
- `GlobalQuestions` holds what the `ask_global` tool did: find the key and the model, then ask.
- The command, the built-in tools and the script folder work on the provider only. `ArchitectureBoundaryTest` covers more names.
- Tables, commands, permission nodes, configuration keys and tool names are unchanged.

## Verification

- `./gradlew build` passes with 104 tests.
