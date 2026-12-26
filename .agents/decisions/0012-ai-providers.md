---
name: 0012 AI Providers
description: Operators can add providers that speak chat completions beside OpenRouter, and the name of a model selects the provider.
tags:
  - agents/decision
date: 2026-12-26
status: accepted
related:
  - "[[provider-scope]]"
---

# 0012 AI Providers

## Context

The owner wants to add more AI providers. Decision 0001 allowed only OpenRouter.

## Decision

- A model is named `{provider}:{model}`; without a provider it belongs to OpenRouter. `AiPlatforms#resolve` is the only place that reads this. A colon after a slash, as in `a/b:free`, belongs to the model.
- A provider has a name and a base address that speaks chat completions. It must be https, or this machine.
- Keys are stored for each account and provider, and sent only there.
- The configured models of the other modalities are used only when they belong to the provider that answers.

## Consequences

- `AgentRequest` and MCLibs did not change, so other plugins work with every provider.
- The address of a provider cannot change, because stored keys would go to the new one.
