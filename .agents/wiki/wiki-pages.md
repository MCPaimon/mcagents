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
updated: 2026-12-04
---

# Wiki Pages

The `wiki/` folder holds the human documentation, one page per topic. `README.md` routes to it. Do not copy these pages into `.agents/`; read or update them in place.

## Structure

| Page | Topic |
|---|---|
| `wiki/README.md` | Page index and the release log table (one row per version). |
| `wiki/installation.md` | Module map, which jar to install, build and publishing. |
| `wiki/configuration.md` | `config.yml`: the `agents` block, OpenRouter models, key encryption, database backends, the central API server, the Tables section. |
| `wiki/keys.md` | How a request's API key is resolved from its caller type. |
| `wiki/commands.md` | The `/agents` subcommands and the permission nodes. |
| `wiki/tools.md` | Built-in AI tools, custom tools, tool permissions, the staged tool workflow, prompt caching. |
| `wiki/prompts.md` | `categories.json`, `prompts.json` and account prompts. |
| `wiki/architecture.md` | `MCAgentsProvider`, the module boundary and layering. |
| `wiki/extensions.md` | How another plugin registers tools and sends prompts, plus migration notes. |
| `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md` | Release notes per version. |
| `TOOL_CREATOR.md` | Rules and template for writing a new `AITool` (repository root, referenced from Javadoc). |

## Rules and Invariants

- When a change alters behaviour that a page above describes, update that page in the same change.
