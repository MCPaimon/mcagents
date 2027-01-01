---
name: Provider Scope
description: What MCAgents owns as the core AI provider and which features belong to other plugins that build on it.
tags:
  - agents/domain
  - area/architecture
related:
  - "[[module-structure]]"
  - "[[0012-ai-providers]]"
  - "[[0007-shared-code-from-mclibs]]"
source-paths:
  - common/src/main/java/io/github/mcpaimon/mcagents/common/
  - bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/
updated: 2026-12-26
---

# Provider Scope

MCAgents is a provider, not a place to talk to an AI from.

## Rules and Invariants

- It owns AI connectivity, the tool registry and prompt caching.
- It does not own a conversation, a chat mode, conversation memory, or any command that sends a prompt. Those belong to the plugin that owns the feature, such as MCAgentsChat.
- The `/agents` command has `token`, `model`, `server`, `provider`, `mode`, `slave`, `iterations`, `set unlimit`, `confirm` and `deny`, beside the version check. `ask` and `chat` come from `AgentCommands` of MCLibs, and MCAgentsChat runs them. MCAgents itself sends no prompt. ^agents-command-scope
- OpenRouter is always there, and an operator can add providers that speak chat completions ([[0012-ai-providers]]). The name of a model selects the provider, so a caller passes no platform.
- The mode and the limits of a player live here and count for every plugin ([[0011-agent-mode-of-a-player]], [[0014-master-slaves-and-limits]]).
- It owns the way to files for every plugin ([[0015-no-files-and-disk-access]]).

## The Provider and the AgentService

`MCAgentsProvider` in `common` implements the MCLibs `AgentService`. `MCAgentsLifecycle` registers the one object under both classes with Bukkit's services manager as the last step of enabling, and unregisters it before it closes the storage. ^agent-service

- A plugin that asks an agent or adds a tool uses `AgentService` and compiles against MCLibs only. `MCAgentsProvider` adds the functions for stored keys, models, saving prompts and the central server's agent, and needs `mcagents-common`. The parts behind it have no stable names.
- `hasKey` tells whether a key exists. No function returns a key an account stored.
- `send` runs on the key in the request, or on the key `Spending` finds for the caller when that is blank: an operator uses the key and the model of the server ([[0016-server-key-for-operators]]). The future fails when no key pays or the AI cannot answer; it never returns an error as the answer.
- `resolveCredential` reports whether a key exists and never the key. `token()` returns the server's key for OpenRouter from `ServerAccess`, for the plugins while the shared `agents.token` setting of MCLibs is `global`.
- `registerTool` replaces a tool of the same name, so a reloaded plugin leaves no stale tool.
- `MCAgentsProviderTest` pins this contract against a local HTTP server.

## Related

- [[module-structure|Module Structure and Boundaries]]: where each responsibility lives.
- Human docs: `wiki/commands.md`, `wiki/extensions.md`.
