---
name: Agent Mode, Providers, Ask and Settings
description: A mode for each player, more AI providers, ask and chat, and settings in the database.
tags:
  - agents/history
date: 2026-12-26
---

# Agent Mode, Providers, Ask and Settings

- `AgentMode`, `/agents mode`, `/agents deny`, and calls the AI waits for: [[0011-agent-mode-of-a-player]].
- `AiPlatforms` replaces `OpenRouterPlatform`; `/agents provider`, `/agents model add`: [[0012-ai-providers]].
- `AgentSettingTools` (`get_ai_settings`, `set_agent_mode`, `select_model`, `add_provider`). `set_token` and `change_token` ask the person through `KeyQuestion`, and their events hold no key.
- `settings.yml` replaces `config.yml`, and `secret.key` moved into the settings: [[0013-settings-and-ask-from-mclibs]].

## Verification

- `./gradlew build` passes, and the jar links against folia-api 26.3.
