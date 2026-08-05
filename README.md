# MCAgents

The MCPaimon Minecraft AI framework: it lets players and operators talk to AI
agents in game, and gives those agents safe, permission-aware tools to read and
manage the server.

## What it is

MCAgents is assembled as a single Gradle multi project build under the group
`io.github.mcpaimon` and the base package `io.github.mcpaimon.mcagents`. It runs
on **SpigotMC**, **PaperMC**, and **FoliaMC** — one universal `MCAgents.jar`
detects the server at startup and installs the matching scheduling support.

- **One command.** `/ai` (alias `/mcagents`) covers asking, continued chat,
  models, tokens, saved prompts, and the automated test runner — each behind its
  own permission node.
- **One AI provider.** OpenRouter, built in. Models stay configurable because
  OpenRouter serves many of them behind a single endpoint, and every account
  spends its own API key.
- **Tools, not just answers.** The agent calls built-in tools, external scripts,
  and tools registered by other plugins, resolved through a staged workflow that
  keeps token usage low.
- **Your choice of storage.** SQLite, MySQL, PostgreSQL, MongoDB, or a central
  API server shared by a whole network of Minecraft servers.

## Getting started

1. Install `MCAgents.jar` (the `engine` module build) into `plugins/` and start
   the server once.
2. Set the OpenRouter models the server offers in `plugins/MCAgents/config.yml`.
3. Store your key with `/ai token set <token>`, then `/ai ask`.

Build from source with `./gradlew build`.

## Documentation

Everything else lives in the [`wiki/`](wiki/) folder:

| Page | Covers |
|---|---|
| [Installation](wiki/installation.md) | The module map, which jar to install, and building from source. |
| [Configuration](wiki/configuration.md) | `config.yml` in full — models, console and tester credentials, and every database backend. |
| [Commands](wiki/commands.md) | Every `/ai` subcommand and the permission node that guards it. |
| [Tools](wiki/tools.md) | The built-in AI tools, the staged tool workflow, and prompt caching. |
| [Prompts](wiki/prompts.md) | The data files in `plugins/MCAgents/`, server prompts, player prompts, and tool suggestions. |
| [Testing](wiki/testing.md) | `/ai tester`, the `tester.json` registry, and the reports it writes. |
| [Architecture](wiki/architecture.md) | `MCAgentsProvider`, the module boundary, and the test that enforces it. |
| [Extensions](wiki/extensions.md) | How another plugin adds its own tools, and the 4.0.0 and 5.0.0 migration notes. |

## Contributing

Read [`INDEX.md`](INDEX.md) for the repository structure, then [`AGENTS.md`](AGENTS.md),
[`SKILLS.md`](SKILLS.md), and the [`.agents/`](.agents) folder for the
contributor and agent instructions. [`TOOL_CREATOR.md`](TOOL_CREATOR.md) and
[`TESTER_CREATOR.md`](TESTER_CREATOR.md) hold the templates for a new tool and a
new test.

## License

Copyright (c) 2026 MCPaimon. All rights reserved. See [`LICENSE`](LICENSE).
