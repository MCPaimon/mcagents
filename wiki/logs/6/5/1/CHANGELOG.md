# Changelog — 6.5.1

**Released:** 2026-10-26

*MCAgents names itself to the AI provider on every call.*

## Fixed

- **`HTTP-Referer`** (#53) — every request from `MCAgentsAPIClient` now sends
  `HTTP-Referer: https://github.com/MCPaimon` and `X-Title: MCAgents`, so OpenRouter-style
  providers attribute the traffic to MCAgents.
- **Agent settling order** (#55) — a worker's progress line and token count are now recorded
  before its report completes, so a "timed out" or "finished" line can no longer arrive after
  the manager's final answer, and the answer's token totals include every worker.
