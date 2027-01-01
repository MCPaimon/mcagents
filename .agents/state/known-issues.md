---
name: Known Issues
description: Known bugs, limitations, and technical debt currently present in the mcagents repository.
tags:
  - agents/state
updated: 2026-12-26
---

# Known Issues

## A Log of an Unregistered Model Is Not Saved ^log-unregistered-model

- **Where:** `AgentDatabase#addLog` on SQLite, MySQL and PostgreSQL
- **Symptom:** `ai_log` references `ai_models`, so `AgentService#log` fails for a model that is not registered.
- **Workaround:** Register the model, in the `agents` settings of MCLibs, under `modalities` in the settings or with the `create_model` tool.
- **Evidence:** `common/src/main/resources/schema/mcagents/`.

## New Models and Providers Show in the Command After a Delay ^model-list-refresh

- **Where:** `ModelSubcommand`, `ProviderSubcommand`
- **Symptom:** `/agents model set` does not offer a model that `create_model` just registered, because the list is only read when the plugin enables and after `/agents model` changed something. The same holds for `/agents token set` and a provider that the `add_provider` tool added.
- **Workaround:** Restart the server.
- **Evidence:** `bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/command/ModelSubcommand.java`.

## A Provider Cannot Be Changed or Removed ^provider-address

- **Where:** `AiPlatforms#add`
- **Symptom:** a wrong address stays, and so does its name.
- **Workaround:** add the provider under another name. A changed address would receive the keys stored for the old one.
- **Evidence:** [[0012-ai-providers]].

## A Key Typed Into a Conversation Reaches the AI Service ^key-in-a-prompt

- **Where:** any prompt
- **Symptom:** a player who writes a key into a conversation, without being asked by the game, sends it to the AI service. It is masked in `ai_log`.
- **Workaround:** none. The tools tell the AI never to ask for a key.
- **Evidence:** `bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/tools/SaveTokenTool.java`.

## The Guard Is a Prompt With Hard Limits Around It ^guard-is-a-prompt

- **Where:** `guard.prompt`, `PlayerGuard`, `CodeBlocks`
- **Symptom:** a player may still get code as plain text, because a model can be talked out of a rule. Code blocks are removed, and tools keep their permission checks. The guard does not reach the agent of the central server (`ask_global`).
- **Workaround:** none needed for safety: nothing in MCAgents runs code.
- **Evidence:** [[0014-master-slaves-and-limits]].

## Scopes Are Compared as Text ^scope-as-text

- **Where:** `SlaveCrew#spawn`
- **Symptom:** two scopes that mean the same in other words are accepted. The master and each slave are told the scopes of the others.
- **Workaround:** none.
- **Evidence:** `common/src/main/java/io/github/mcpaimon/mcagents/common/workflow/SlaveCrew.java`.
