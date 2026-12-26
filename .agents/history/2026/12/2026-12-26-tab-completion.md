---
name: Tab Completion
description: The completer of the agents command is registered, and token set completes the provider names.
tags:
  - agents/history
date: 2026-12-26
---

# Tab Completion

- `AgentsCommand` completed its subcommands, but `MCAgentsLifecycle` only set it as the executor. Bukkit then asks the executor, but `PluginVersions` and `AgentCommands` of MCLibs wrap the command and read a missing completer as one that completes nothing. Only `ask`, `chat` and `version` were left.
- `AgentsCommand#register` sets the executor and the completer together, and `AgentsCommandTest` holds it to that.
- `/agents token set` completes the provider names, which `ProviderSubcommand` keeps as last read.
- Released as `9.0.1`.

## Verification

- The `bukkit` tests passed on JDK 21 against a Folia API, except `GetTokenToolTest`, which that API does not let start, with or without this change. The Gradle build runs in the Publish workflow.
