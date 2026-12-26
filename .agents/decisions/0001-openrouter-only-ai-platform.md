---
name: 0001 OpenRouter as the Only AI Platform
description: MCAgents uses OpenRouter as its single AI platform, registered by the provider, while models stay configurable.
tags:
  - agents/decision
status: superseded
superseded-by: "[[0012-ai-providers]]"
related:
  - "[[provider-scope]]"
---

# 0001 OpenRouter as the Only AI Platform

## Context

Every account, session, model and log in the storage layer hangs off one AI platform, and other plugins call the provider without choosing a backend.

## Decision

OpenRouter is the only AI platform. `MCAgentsProvider` registers it on first use. No layer above the provider selects a platform. Models remain configurable, and `openrouter.url` in `config.yml` points the client at any OpenRouter-compatible service.

## Consequences

- No platform selector exists in `bukkit`, the platform modules or the public API.
- Adding another AI platform would be a new decision that supersedes this one.

## Evidence

- `README.md` ("One AI provider. OpenRouter, built in.")
- Commit `7d29430` (`feat(config): add openrouter.url for any OpenRouter-compatible service`)
- [[provider-scope]]
