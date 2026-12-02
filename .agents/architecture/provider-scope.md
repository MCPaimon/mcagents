---
name: Provider Scope
description: What MCAgents owns as the core AI provider and which features belong to other plugins
---

# Provider Scope

MCAgents is a provider, not a place to talk to an AI from.

- It owns AI connectivity, the tool registry and prompt caching.
- It does not own a conversation, a chat mode, conversation memory, or any command
  that sends a prompt. Those belong to the plugin that owns the feature, such as
  MCAgentsChat.
- The `/agents` command has exactly two subcommands, `token` and `model`. A third
  subcommand that talks to the AI is a design error.
- OpenRouter is the only AI platform. The provider registers it on first use, and
  every account, session, model and log hangs off it, so no layer above
  `MCAgentsProvider` selects a platform. Models stay configurable because OpenRouter
  serves many of them behind one endpoint.
