---
name: Provider Scope
description: What MCAgents owns as the core AI provider and which features belong to other plugins that build on it.
tags:
  - agents/domain
  - area/architecture
related:
  - "[[module-structure]]"
  - "[[0001-openrouter-only-ai-platform]]"
  - "[[0007-shared-code-from-mclibs]]"
source-paths:
  - common/src/main/java/io/github/mcpaimon/mcagents/common/
  - bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/
updated: 2026-12-22
---

# Provider Scope

MCAgents is a provider, not a place to talk to an AI from.

## Rules and Invariants

- It owns AI connectivity, the tool registry and prompt caching.
- It does not own a conversation, a chat mode, conversation memory, or any command that sends a prompt. Those belong to the plugin that owns the feature, such as MCAgentsChat.
- The `/agents` command has exactly two subcommands, `token` and `model`. A third subcommand that talks to the AI is a design error. ^agents-command-scope
- OpenRouter is the only AI platform ([[0001-openrouter-only-ai-platform]]). The provider registers it on first use, and every account, session, model and log hangs off it, so no caller selects a platform. Models stay configurable because OpenRouter serves many of them behind one endpoint.

## The AgentService

`MCAgentsService` in `bukkit.service` implements the MCLibs `AgentService`, and `MCAgentsPlugin` registers it with Bukkit's services manager as the last step of enabling, only when `enable` is true. ^agent-service

- It is the only way in for other plugins. `MCAgentsProvider` and its parts have no stable names.
- `send` runs on the key in the request, or on the caller's own key when that is blank. `ToolCaller.SERVER` runs on `agents.token`. The future fails when no key pays or the AI cannot answer; it never returns an error as the answer.
- `resolveCredential` reports whether a key exists and never the key. `token()` returns the server's key, for the plugins whose `agents` block says `global`.
- `registerTool` replaces a tool of the same name, so a reloaded plugin leaves no stale tool.
- `MCAgentsServiceTest` pins this contract against a local HTTP server.

## Related

- [[module-structure|Module Structure and Boundaries]]: where each responsibility lives.
- Human docs: `wiki/commands.md`, `wiki/extensions.md`.
