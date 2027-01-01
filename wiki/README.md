# MCAgents Wiki

The full documentation for MCAgents. The root [`README.md`](../README.md) is the
overview; every detail lives here, one page per topic.

## Pages

| Page | Covers |
|---|---|
| [Installation](installation.md) | The module map, which jar to install, and building from source. |
| [Configuration](configuration.md) | Every setting: the models, the server API key, key encryption, every database backend, and the tables with the shared `accounts` table they reference. |
| [API key resolution](keys.md) | Which key a request spends, what the server and its operators use, and how to store a key for an owner of your own. |
| [Commands](commands.md) | The `/agents` subcommands, the permission nodes (admin nodes included), and what replaced the old `/ai` surface. |
| [Tools](tools.md) | The built-in AI tools, master and slaves, the staged tool workflow, and prompt caching. |
| [Prompts](prompts.md) | The data files in `plugins/MCAgents/`, server prompts, account prompts, and tool suggestions. |
| [Architecture](architecture.md) | The modules, `MCAgentsProvider`, and the test that enforces the boundary. |
| [Extensions](extensions.md) | How another plugin adds its own tools and sends prompts through `AgentService`, and the migration notes. |

## Release logs

One `CHANGELOG.md` per version under `logs/{Major}/{Minor}/{Patch}/`, newest
first. The Release workflow attaches it to that version's GitHub release.

| Version | Released | Notes |
|---|---|---|
| 10.3.0 | 2027-01-01 | [CHANGELOG](logs/10/3/0/CHANGELOG.md) |
| 10.2.0 | 2026-12-28 | [CHANGELOG](logs/10/2/0/CHANGELOG.md) |
| 10.1.2 | 2026-12-28 | [CHANGELOG](logs/10/1/2/CHANGELOG.md) |
| 10.1.1 | 2026-12-26 | [CHANGELOG](logs/10/1/1/CHANGELOG.md) |
| 10.1.0 | 2026-12-26 | [CHANGELOG](logs/10/1/0/CHANGELOG.md) |
| 10.0.0 | 2026-12-26 | [CHANGELOG](logs/10/0/0/CHANGELOG.md) |
| 9.0.1 | 2026-12-26 | [CHANGELOG](logs/9/0/1/CHANGELOG.md) |
| 7.0.0 | 2026-12-22 | [CHANGELOG](logs/7/0/0/CHANGELOG.md) |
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

- [`TOOL_CREATOR.md`](../TOOL_CREATOR.md) — rules and template for a new `AgentTool`.
- [`AGENTS.md`](../AGENTS.md) and [`.agents/`](../.agents) — contributor and agent instructions, including the module skills.
