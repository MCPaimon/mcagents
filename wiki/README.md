# MCAgents Wiki

The full documentation for MCAgents. The root [`README.md`](../README.md) is the
overview; every detail lives here, one page per topic.

## Pages

| Page | Covers |
|---|---|
| [Installation](installation.md) | The module map, which jar to install, and building from source. |
| [Configuration](configuration.md) | `config.yml` in full — the OpenRouter models, the server API key, key encryption, every database backend, and the tables with the shared `accounts` table they reference. |
| [API key resolution](keys.md) | Which key a request spends, why anything running as the server falls back to `agents.token`, and how to add a caller type of your own. |
| [Commands](commands.md) | Both `/agents` subcommands, the permission nodes (admin nodes included), and what replaced the old `/ai` surface. |
| [Tools](tools.md) | The built-in AI tools, managers and agents, the staged tool workflow, and prompt caching. |
| [Prompts](prompts.md) | The data files in `plugins/MCAgents/`, server prompts, account prompts, and tool suggestions. |
| [Architecture](architecture.md) | `MCAgentsProvider`, the module boundary, and the test that enforces it. |
| [Extensions](extensions.md) | How another plugin adds its own tools, and the migration notes for 4.0.0, 5.0.0, and 6.0.0. |

## Release logs

One `CHANGELOG.md` per version under `logs/{Major}/{Minor}/{Patch}/`, newest
first. The Release workflow attaches it to that version's GitHub release.

| Version | Released | Notes |
|---|---|---|
| 6.10.0 | 2026-11-15 | [CHANGELOG](logs/6/10/0/CHANGELOG.md) |
| 6.9.0 | 2026-11-12 | [CHANGELOG](logs/6/9/0/CHANGELOG.md) |
| 6.8.1 | 2026-11-08 | [CHANGELOG](logs/6/8/1/CHANGELOG.md) |
| 6.8.0 | 2026-10-28 | [CHANGELOG](logs/6/8/0/CHANGELOG.md) |
| 6.7.0 | 2026-10-27 | [CHANGELOG](logs/6/7/0/CHANGELOG.md) |
| 6.6.0 | 2026-10-27 | [CHANGELOG](logs/6/6/0/CHANGELOG.md) |
| 6.5.1 | 2026-10-26 | [CHANGELOG](logs/6/5/1/CHANGELOG.md) |
| 6.5.0 | 2026-10-26 | [CHANGELOG](logs/6/5/0/CHANGELOG.md) |
| 6.4.0 | 2026-10-26 | [CHANGELOG](logs/6/4/0/CHANGELOG.md) |
| 6.3.0 | 2026-10-26 | [CHANGELOG](logs/6/3/0/CHANGELOG.md) |
| 6.2.0 | 2026-10-25 | [CHANGELOG](logs/6/2/0/CHANGELOG.md) |
| 6.1.0 | 2026-10-25 | [CHANGELOG](logs/6/1/0/CHANGELOG.md) |

## Contributor documentation

These stay at the repository root because the agent instruction set routes to
them directly:

- [`TOOL_CREATOR.md`](../TOOL_CREATOR.md) — rules and template for a new `AITool`.
- [`AGENTS.md`](../AGENTS.md), [`SKILLS.md`](../SKILLS.md), and [`.agents/`](../.agents) — contributor and agent instructions.
