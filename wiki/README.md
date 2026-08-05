# MCAgents Wiki

The full documentation for MCAgents. The root [`README.md`](../README.md) is the
overview; every detail lives here, one page per topic.

## Pages

| Page | Covers |
|---|---|
| [Installation](installation.md) | The module map, which jar to install, and building from source. |
| [Configuration](configuration.md) | `config.yml` in full — the OpenRouter models, console and tester credentials, and every database backend. |
| [Commands](commands.md) | Every `/ai` subcommand and the permission node that guards it. |
| [Tools](tools.md) | The built-in AI tools, the staged tool workflow, and prompt caching. |
| [Prompts](prompts.md) | The data files in `plugins/MCAgents/`, server prompts, player prompts, and tool suggestions. |
| [Testing](testing.md) | `/ai tester`, the `tester.json` registry, and the Markdown reports it writes. |
| [Architecture](architecture.md) | `MCAgentsProvider`, the module boundary, and the test that enforces it. |
| [Extensions](extensions.md) | How another plugin adds its own tools, and the migration notes for 4.0.0 and 5.0.0. |

## Contributor documentation

These stay at the repository root because the agent instruction set routes to
them directly:

- [`TOOL_CREATOR.md`](../TOOL_CREATOR.md) — rules and template for a new `AITool`.
- [`TESTER_CREATOR.md`](../TESTER_CREATOR.md) — registering a plugin's tests in `tester.json`.
- [`AGENTS.md`](../AGENTS.md), [`SKILLS.md`](../SKILLS.md), and [`.agents/`](../.agents) — contributor and agent instructions.
