# Changelog — 6.7.0

**Released:** 2026-10-27

MCAgents can talk to any OpenRouter-compatible service, not only OpenRouter:
set `openrouter.url` to your own endpoint, or another provider's.

## Added

- **`openrouter.url`** (#59) — the base URL every AI request goes to, default
  `https://openrouter.ai/api/v1`. A blank value means OpenRouter. The stored
  platform row is left as it is and the setting is laid over it, so switching
  services is a config edit and a restart.
- `MCAgentsProvider.setOpenRouterUrl(url)` and
  `MCAgentsProvider.getOpenRouterUrl()` (#59).

## Changed

- `ask_global` sends a custom `openrouter.url` to the central server as
  `api_url` (#59), so the central agent spends the caller's key at the service
  it belongs to. The central server refuses a private or local address there.
