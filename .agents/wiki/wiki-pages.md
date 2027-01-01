---
name: Wiki Pages
description: Map of the human-facing documentation under wiki/ in the mcagents repository, so agents know which page to read or update for each topic.
tags:
  - agents/domain
  - area/wiki
related:
  - "[Prepare a Release](../skills/prepare-release/SKILL.md)"
source-paths:
  - wiki/
  - README.md
  - TOOL_CREATOR.md
updated: 2026-12-26
---

# Wiki Pages

The `wiki/` folder holds the human documentation, one page per topic. `README.md` routes to it. Do not copy these pages into `.agents/`; read or update them in place.

## Structure

| Page | Topic |
|---|---|
| `wiki/README.md` | Page index and the release log table (one row per version). |
| `wiki/installation.md` | Module map, which jar to install, build and publishing. |
| `wiki/configuration.md` | the settings: the shared `agents` settings, models, key encryption, the guard, database backends, the central API server, the Tables section. |
| `wiki/keys.md` | Whose API key a request spends. |
| `wiki/commands.md` | The `/agents` subcommands and the permission nodes. |
| `wiki/tools.md` | Built-in AI tools, custom tools, tool permissions, the staged tool workflow, prompt caching. |
| `wiki/prompts.md` | Prompts of the server and of accounts, and the tool categories. |
| `wiki/architecture.md` | `MCAgentsProvider`, the services it is registered as, the module boundary and layering. |
| `wiki/extensions.md` | How another plugin uses the `AgentService`: tools, prompts, events, plus migration notes. |
| `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md` | Release notes per version. |
| `TOOL_CREATOR.md` | Rules and template for writing a new `AgentTool` (repository root). |

## Rules and Invariants

- When a change alters behaviour that a page above describes, update that page in the same change.
