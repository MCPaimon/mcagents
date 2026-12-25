# Commands and permissions

`/agents` (alias `/mcagents`) is the plugin's only command, and it has
four subcommands: two for your own requests, one that confirms a tool call, and one for the version check.

MCAgents is the provider the ecosystem is built on — AI connectivity, tool
registration, and prompt caching — so the only things a caller sets here are the
two that decide how their requests reach OpenRouter. **There is no way to talk
to the AI from MCAgents itself.** Sending a prompt belongs to the plugin that
owns the feature asking for it; see [Extensions](extensions.md) for the service
it calls.

## Subcommands

- `/agents token set`: Store your own OpenRouter API key. MCAgents asks for it, and your next chat message is taken as the key: it reaches no other player and no log. Type `cancel` to stop. The key is encrypted before it reaches the database, and every request you make spends it. Get one at <https://openrouter.ai/keys>. A key typed behind the command is refused, because the server writes every command to its log: delete such a key and make a new one.
- `/agents model set <openrouter model>`: Choose which of the server's registered OpenRouter models answers you. Run it with no model to list what is on offer. Without a selection you run on the server default, `agents.text`.
- `/agents confirm <code>`: Run a tool call the AI made for you, see [Tools that wait for you](tools.md#tools-that-wait-for-you).
- `/agents version check`: Check for a newer version, see [Version check](#version-check).

The server does not store a key with this command. Anything running as the
server spends `agents.token` from `config.yml` — see
[API key resolution](keys.md).

## Permissions

Every node is declared in `plugin.yml` and named once in the `Permissions`
class, so a server can hand out or withhold each subcommand individually. The
first four default to `true`: setting a key and choosing a model only ever affect the
caller's own account, and a confirmed tool call still needs the permission of the tool.

| Node | Grants | Default |
|---|---|---|
| `mcpaimon.mcagents.command` | Use `/agents` at all; required alongside each node below. | `true` |
| `mcpaimon.mcagents.command.token` | `/agents token set` | `true` |
| `mcpaimon.mcagents.command.model` | `/agents model set` | `true` |
| `mcpaimon.mcagents.command.confirm` | `/agents confirm` | `true` |
| `mcpaimon.mcagents.command.version` | `/agents version check` | `op` |

### Admin nodes

MCAgents has no admin command, but two of its built-in AI tools reach past the
caller's own account. Any plugin that runs the AI for a player — MCAgentsChat,
for example — can call them, so they are guarded by nodes that default to `op`.
An operator passes without the node; granting it opens the action to a player
who is not one. Anything running as the server is always allowed.

| Node | Grants | Default |
|---|---|---|
| `mcpaimon.mcagents.admin.model` | The `create_model` tool: register a model every account on the server can then select. | `op` |
| `mcpaimon.mcagents.admin.token` | The `get_token`, `set_token`, `change_token`, and `delete_token` tools on another account's key. A player's own key needs no node. | `op` |
| `mcpaimon.mcagents.admin` | Both admin nodes above. | `op` |
| `mcpaimon.mcagents.*` | Every node on this page. | `op` |

The usage listing and tab completion show only the subcommands the sender holds
a node for, so revoking one hides it as well as blocking it.

## Migrating from `/ai`

The two settings MCAgents still owns were renamed:

| Before | Now |
|---|---|
| `/ai token set <token>` | `/agents token set` |
| `/ai active set <model>` | `/agents model set <openrouter model>` |
| `/ai help` | `/agents` with no arguments, which lists what you may run |

Every other `/ai` subcommand sent a prompt — ask mode, chat mode, running a
saved prompt, and the automated tester — and none of them is part of MCAgents
any more. What backed them is still here and reachable through the
`AgentService`: the tools, the categories, the prompt registry, and the
staged workflow. A server that wants those features in game installs a plugin
that provides them.

## Version check

`/agents version check` compares the running version with the newest `v{version}` tag of
[MCPaimon/mcagents](https://github.com/MCPaimon/mcagents) and tells you the result. The plugin does the same
once after every server start, and writes the result to the server log. A `/reload` does not
repeat it. The command needs `mcpaimon.mcagents.command.version`, which operators have by default.
