# Commands and permissions

`/agents` (alias `/mcagents`) is the plugin's only command, and it has exactly
two subcommands.

MCAgents is the provider the ecosystem is built on — AI connectivity, tool
registration, and prompt caching — so the only things a caller sets here are the
two that decide how their requests reach OpenRouter. **There is no way to talk
to the AI from MCAgents itself.** Sending a prompt belongs to the plugin that
owns the feature asking for it; see [Extensions](extensions.md) for the provider
methods it calls.

## Subcommands

- `/agents token set <openrouter api key>`: Store your own OpenRouter API key. It is encrypted before it reaches the database, and every request you make spends it. Get one at <https://openrouter.ai/keys>.
- `/agents model set <openrouter model>`: Choose which of the server's registered OpenRouter models answers you. Run it with no model to list what is on offer. Without a selection you run on the first entry under `openrouter.models`.

The server does not store a key with this command. Anything running as the
server spends `server_openrouter_api_key` from `config.yml` — see
[API key resolution](keys.md).

## Permissions

Both nodes are declared in `plugin.yml` and named once in the `Permissions`
class, so a server can hand out or withhold each subcommand individually. Both
default to `true`: setting a key and choosing a model only ever affect the
caller's own account, and a request costs the caller's own key.

| Node | Grants | Default |
|---|---|---|
| `mcpaimon.mcagents.command` | Use `/agents` at all; required alongside both nodes below. | `true` |
| `mcpaimon.mcagents.command.token` | `/agents token set` | `true` |
| `mcpaimon.mcagents.command.model` | `/agents model set` | `true` |

The usage listing and tab completion show only the subcommands the sender holds
a node for, so revoking one hides it as well as blocking it.

## Migrating from `/ai`

The two settings MCAgents still owns were renamed:

| Before | Now |
|---|---|
| `/ai token set <token>` | `/agents token set <openrouter api key>` |
| `/ai active set <model>` | `/agents model set <openrouter model>` |
| `/ai help` | `/agents` with no arguments, which lists what you may run |

Every other `/ai` subcommand sent a prompt — ask mode, chat mode, running a
saved prompt, and the automated tester — and none of them is part of MCAgents
any more. What backed them is still here and still reachable through
`MCAgentsProvider`: the tools, the categories, the prompt registry, and the
staged workflow. A server that wants those features in game installs a plugin
that provides them.
