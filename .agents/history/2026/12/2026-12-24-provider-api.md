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

### docs/agent-skill

- `skills/` holds ten skills for developers of other plugins, one job each. They cover every function of the provider that another plugin may call, and the events. The website publishes them.
- New skills for this repository: [Add a Provider Function](../../../skills/add-provider-function/SKILL.md) and [Add a Built-In Tool](../../../skills/add-built-in-tool/SKILL.md), which was a step of the Bukkit skill.
- Every skill stands alone: the facts that were behind links are in it.
- The duplicate name check of [Maintain Agent Docs](../../../skills/maintain-agent-docs/SKILL.md) leaves `SKILL.md` out.

## Verification

- The Java examples in `skills/` compile against the built jars and MCLibs 0.2.0. MCLibs 0.3.0, which they name, was not released yet.

- `./gradlew build` passes with 104 tests.
