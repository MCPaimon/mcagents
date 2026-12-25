# MCAgents

The core AI provider of the MCPaimon ecosystem: it gives every plugin that uses
it one way to reach OpenRouter, one registry of safe, permission-aware tools,
and one staged workflow that keeps token usage low.

MCAgents does not talk to players. Chatting is
[MCAgentsChat](https://github.com/MCPaimon/mcagents-chat); NPCs are
MCAgentsNPC; anything else is your own plugin. A plugin reaches MCAgents through
the `AgentService` of [MCLibs](https://github.com/MCEngine/plugin-libs), so it
needs no dependency on MCAgents itself.

## What it is

MCAgents is assembled as a single Gradle multi project build under the group
`io.github.mcpaimon` and the base package `io.github.mcpaimon.mcagents`. It runs
on **SpigotMC**, **PaperMC**, and **FoliaMC** with one
universal `MCAgents.jar`.

- **One command.** `/agents token set` and
  `/agents model set <openrouter model>`, each behind its own permission node, and
  `/agents confirm <code>` for a tool call that waits for you.
- **One AI provider.** OpenRouter, built in. Models stay configurable because
  OpenRouter serves many of them behind a single endpoint.
- **Keys resolved by caller type.** A player spends their own key, a guild the
  guild's, and anything running as the server spends `agents.token`. Any other kind
  of owner spends the key stored for it.
- **Tools, not just answers.** Built-in tools, external scripts, and tools
  registered by other plugins, resolved through a staged workflow with prompt
  caching.
- **A person decides.** An AI that wants to change a key, a model or a saved prompt has to wait
  until you confirm the call yourself.
- **Your choice of storage.** SQLite, MySQL, PostgreSQL, MongoDB, or a central
  API server shared by a whole network of Minecraft servers.

## Getting started

1. Install [MCLibs](https://github.com/MCEngine/plugin-libs/releases) and
   `MCAgents.jar` into `plugins/` and start the server once.
2. In `plugins/MCAgents/config.yml`, pick the server default
   model under `agents.text` (`openrouter/free` out of the box), and set
   `agents.token` if anything on the server side will use the AI.
3. Store your own key with `/agents token set`.
4. Install a plugin that uses it — MCAgentsChat for `/chat`.

Build from source with `./gradlew build`; see
[Installation](wiki/installation.md#build) for the GitHub login it needs.

## Documentation

Everything else lives in the [`wiki/`](wiki/) folder:

| Page | Covers |
|---|---|
| [Installation](wiki/installation.md) | The module map, which jar to install, and building from source. |
| [Configuration](wiki/configuration.md) | `config.yml` in full — models, the server API key, key encryption, and every database backend. |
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
