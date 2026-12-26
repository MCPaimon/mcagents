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
- **Workaround:** Register the model, under `agents`, in a `modalities/*.json` file or with the `create_model` tool.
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
