---
name: Known Issues
description: Known bugs, limitations, and technical debt currently present in the mcagents repository.
tags:
  - agents/state
updated: 2026-12-25
---

# Known Issues

## A Log of an Unregistered Model Is Not Saved ^log-unregistered-model

- **Where:** `AgentDatabase#addLog` on SQLite, MySQL and PostgreSQL
- **Symptom:** `ai_log` references `ai_models`, so `AgentService#log` fails for a model that is not registered.
- **Workaround:** Register the model, under `agents`, in a `modalities/*.json` file or with the `create_model` tool.
- **Evidence:** `common/src/main/resources/schema/mcagents/`.

## A Key Stored for the Server Is Never Used ^server-key-in-database

- **Where:** the `set_token` and `change_token` tools
- **Symptom:** With `targetAccountType` `server` they store a key, but the server always spends `agents.token`.
- **Workaround:** Set `agents.token` in `config.yml`.
- **Evidence:** `common/src/main/java/io/github/mcpaimon/mcagents/common/account/ApiKeyResolver.java`.

## New Models Show in the Command After a Delay ^model-list-refresh

- **Where:** `ModelSubcommand`
- **Symptom:** `/agents model set` does not offer a model that `create_model` just registered, because the list is only read when the plugin enables and after a successful selection.
- **Workaround:** Restart the server.
- **Evidence:** `bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/command/ModelSubcommand.java`.

## A Key Given to the AI Reaches the AI Service ^key-in-a-prompt

- **Where:** the `set_token` and `change_token` tools
- **Symptom:** A player who writes a key into a conversation sends it to the AI service. It is masked in `ai_log`, and the tool tells the AI to send people to `/agents token set`.
- **Workaround:** Deny `mcpaimon.mcagents.tool.set_token` and `mcpaimon.mcagents.tool.change_token`.
- **Evidence:** `bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/tools/SaveTokenTool.java`.
