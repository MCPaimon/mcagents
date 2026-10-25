# Changelog — 6.2.0

**Released:** 2026-10-25

Gathers the server's own AI settings into one `agents` block and lets plugins
built on MCAgents reuse them. A fresh install now defaults to OpenRouter's free
router, `openrouter/free`. Existing `config.yml` files keep working unchanged;
server owners who want the new layout move their key to `agents.token`.

## Added

- `agents.model` in `config.yml`, shipped as `openrouter/free`: the server
  default model, registered on startup (#42).
- `agents.token` in `config.yml`, shipped as the placeholder
  `openrouter_api_key`: the OpenRouter API key everything running as the server
  spends (#42).
- `AbstractMCAgentsPlugin#getAgentsModel()` and `#getAgentsToken()`, which a
  plugin whose own `agents.model` or `agents.token` is `global` reads by
  reflection (#42).

## Changed

- `openrouter.models` lists only extra models and ships empty; the deepseek
  default is gone, and `agents.model` is the server default instead of the
  list's first entry (#42).
- Model identifiers from `config.yml` are lower-cased when read (#42).

## Deprecated

- `server_openrouter_api_key`: still read when `agents.token` is missing, with a
  warning at startup (#42).
