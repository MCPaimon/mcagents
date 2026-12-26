# MCAgents

The core AI provider of the MCPaimon ecosystem: it gives every plugin that uses
it one way to reach an AI, one registry of safe, permission-aware tools,
and one staged workflow that keeps token usage low.

MCAgents does not talk to players. Chatting is
[MCAgentsChat](https://github.com/MCPaimon/mcagents-chat); NPCs are
MCAgentsNPC; anything else is your own plugin. A plugin reaches MCAgents through
the `AgentService` of [MCLibs](https://github.com/MCEngine/mclibs), so it
needs no dependency on MCAgents itself.

## What it is

MCAgents is assembled as a single Gradle multi project build under the group
`io.github.mcpaimon` and the base package `io.github.mcpaimon.mcagents`. It runs
on **SpigotMC**, **PaperMC**, and **FoliaMC** with one
universal `MCAgents.jar`.

- **One command.** `/agents` stores your key, chooses your model and your mode, and answers a tool call that
  waits for you. With MCAgentsChat, `/agents ask` and `/agents chat` do the same in your own words.
- **Any AI provider.** OpenRouter is built in and serves many models. Add OpenAI or any other service that speaks the
  same API with `/agents provider add`.
- **You choose how free the AI is.** `/agents mode` has `agentic` (never asks you), `filter` (asks before a dangerous
  tool, the default) and `manual` (asks before every tool). Each player has their own mode, and every plugin follows it.
- **You choose how many agents work.** One master answers alone, or `/agents slave set` lets it share the work among
  slaves, each in a scope of its own.
- **Keys resolved by caller type.** A player spends their own key, a guild the
  guild's. The server has one key and one model for the console and every operator,
  set once with `/agents server` and shared by all servers with the same database.
- **Tools, not just answers.** Built-in tools and tools
  registered by other plugins, resolved through a staged workflow with prompt
  caching.
- **Keys stay with you.** When the AI helps you with a key, the game asks you for it. The AI only hears whether it was saved.
- **Your choice of storage.** SQLite, MySQL, PostgreSQL, MongoDB, or a central
  API server shared by a whole network of Minecraft servers.

## Getting started

1. Install [MCLibs](https://github.com/MCEngine/mclibs/releases) and
   `MCAgents.jar` into `plugins/` and start the server once.
2. Store your own key with `/agents token set`. For the console, operators and background work use `/agents server token set`.
3. Install a plugin that uses it, such as MCAgentsChat for `/ask` and `/chat`.
4. Change the server default model or another setting by asking the AI: `/agents chat`. See
   [Configuration](wiki/configuration.md) for the other ways.

Build from source with `./gradlew build`; see
[Installation](wiki/installation.md#build) for the GitHub login it needs.

## Documentation

Everything else lives in the [`wiki/`](wiki/) folder:

| Page | Covers |
|---|---|
| [Installation](wiki/installation.md) | The module map, which jar to install, and building from source. |
| [Configuration](wiki/configuration.md) | Every setting: models, the server API key, key encryption, and every database backend. |
| [API key resolution](wiki/keys.md) | Which key a request spends, and how to store a key for an owner of your own. |
| [Commands](wiki/commands.md) | The `/agents` subcommands, the permission node that guards each, and the admin nodes for the AI tools. |
| [Tools](wiki/tools.md) | The built-in AI tools, the staged tool workflow, and prompt caching. |
| [Prompts](wiki/prompts.md) | The data files in `plugins/MCAgents/`, server prompts, account prompts, and tool suggestions. |
| [Architecture](wiki/architecture.md) | The modules, `MCAgentsProvider`, and the test that enforces the boundary. |
| [Extensions](wiki/extensions.md) | How another plugin adds its own tools and sends its own prompts through `AgentService`, plus the migration notes. |

## Skills

[`skills/`](skills/) holds one file for each job another plugin has with MCAgents.
Give the file to your AI agent, or follow it yourself; it needs nothing else.

- [`mcagents-add-tool`](skills/mcagents-add-tool/SKILL.md): give the AI agents a tool, with its permission node
- [`mcagents-ask-agent`](skills/mcagents-ask-agent/SKILL.md): send a prompt or a conversation and show the answer
- [`mcagents-ask-central-agent`](skills/mcagents-ask-central-agent/SKILL.md): ask the agent of the central server
- [`mcagents-choose-model`](skills/mcagents-choose-model/SKILL.md): list, register and choose models
- [`mcagents-guard-key-tools`](skills/mcagents-guard-key-tools/SKILL.md): watch or stop the key and model tools with events
- [`mcagents-read-prompts`](skills/mcagents-read-prompts/SKILL.md): read the saved prompts
- [`mcagents-read-settings`](skills/mcagents-read-settings/SKILL.md): use the models, address and key of the server
- [`mcagents-resolve-credential`](skills/mcagents-resolve-credential/SKILL.md): check the model and key of a player
- [`mcagents-save-prompt`](skills/mcagents-save-prompt/SKILL.md): save a prompt and limit its tools
- [`mcagents-store-key`](skills/mcagents-store-key/SKILL.md): store, remove and check a key

## Contributing

Read [`AGENTS.md`](AGENTS.md)
and the [`.agents/`](.agents) folder for the
contributor and agent instructions. [`TOOL_CREATOR.md`](TOOL_CREATOR.md) holds
the rules and template for a new tool.

## License

MCAgents is open core. You may use, change and sell it under the
[MCPaimon Open Core License](LICENSE), which is the MIT License with one added condition: if
you build on it, fork it, distribute it or sell it, say where the original comes from and
link to <https://github.com/MCPaimon/mcagents>.
[Read what this means](https://mcengine.github.io/license/).
