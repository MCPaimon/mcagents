# Changelog — 6.6.0

**Released:** 2026-10-27

MCAgents speaks the same central-server language as every other plugin on the
network, and gains a second brain: with `database.type: central`, the
`ask_global` tool asks the central server's own agent, which can search the
network-wide knowledge store and the web.

## Added

- **`ask_global`** (#57) — a tool that hands a question, with the caller's own
  OpenRouter key and model, to `POST /api/mcagents/ask_global` on the central
  server and returns its answer with sources. Registered, under a new
  `knowledge` category, only when `database.type` is `central`.
- `MCAgentsProvider.askGlobal(question, account)` and
  `MCAgentsProvider.isGlobalAgentAvailable()` (#57), for plugins that want to
  ask the central agent themselves.
- The top-level **`central_server`** block (`url`, `token`, `timeout_seconds`)
  (#56), the shape every plugin on the network shares. Requests to the central
  server now give up after `timeout_seconds` (default 120).

## Changed

- The central client moved to `io.github.mcpaimon.mcagents.common.central`
  (#56). It is internal to `common`, so no plugin code changes.
- `database.type: central` is the name of the central backend (#56). `api`
  still works as its old name, and `database.api` is still read underneath
  `central_server`, so an existing config.yml needs no edit — though only
  `central` turns on `ask_global`.

## Requires

- [`MCEngine/server-expressjs`](https://github.com/MCEngine/server-expressjs)
  0.1.0 or later for `ask_global`, with `SERVER_API_TOKEN` set.
