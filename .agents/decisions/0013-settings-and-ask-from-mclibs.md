---
name: 0013 Settings and Ask From MCLibs
description: There is no config.yml; MCLibs keeps the settings in a database, and ask and chat send the AI only the tools of this plugin.
tags:
  - agents/decision
date: 2026-12-26
status: accepted
related:
  - "[[provider-scope]]"
---

# 0013 Settings and Ask From MCLibs

## Context

The owner wants servers that share a database to share settings, an AI that changes settings, and prompts without the tools of every plugin.

## Decision

- `DefaultSettings`, in code, holds the defaults and explanations. `PluginSettings.load` of MCLibs fills `getConfig()` before anything reads it.
- A shared database of MCLibs is the default database of this plugin too, when the plugin has a database.
- `AgentCommands.enable` adds `ask` and `chat`. The lifecycle hands it the built-in tools, because their names have no prefix. The AI gets those whose node the player has.
- A credential is typed by a person and never reaches the AI.

## Consequences

- MCLibs 0.11.0 is needed.
- Since 10.3.0 the models are the shared `agents` settings of MCLibs.
- A new setting needs only `DefaultSettings` and the code that reads it.
- `softdepend` no longer names MCMultiverse and MCRealm: they register tools here, so they start later.
