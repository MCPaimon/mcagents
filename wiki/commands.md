# Commands and permissions

`/agents` (alias `/mcagents`) is the plugin's only command. It sets how the AI works for you.

MCAgents connects other plugins to the AI. It has no conversation of its own: `/agents ask` and `/agents chat` are run by
[MCAgentsChat](https://github.com/MCPaimon/mcagents-chat) and only cover MCAgents itself.

## Subcommands

| Command | What it does |
|---|---|
| `/agents token set [provider]` | Stores your API key for a provider, OpenRouter without a name. |
| `/agents model set <model>` | Chooses the model that answers you: any text model, see [Your model](#your-model). |
| `/agents server token set [provider]` | Stores the API key of the server, which every operator uses. |
| `/agents server model set <model>` | Chooses the model of the server and its operators. |
| `/agents provider list` | Lists the AI providers. |
| `/agents provider add <name> <url>` | Adds an AI provider for the whole server. |
| `/agents mode [agentic\|filter\|manual]` | Shows or sets how often the AI asks you, see [Agent mode](#agent-mode). |
| `/agents slave set <0-10\|unlimit>` | Sets how many slaves your master may use at once, see [Limits](#limits-of-your-agents). |
| `/agents set unlimit` | The same as `/agents slave set unlimit`. |
| `/agents iterations set <1-100\|unlimit>` | Sets how many rounds an agent may take for a message. |
| `/agents confirm <code>` | Runs a tool call that waits for you. |
| `/agents deny <code>` | Refuses it. |
| `/agents ask <text>` | Asks the AI one question or gives it one task. |
| `/agents chat [text]` | Starts a conversation. Write in the chat, and type `exit` to end it. |
| `/agents version check` | Checks for a newer version, see [Version check](#version-check). |

After `/agents token set` your next chat message is taken as the key: it reaches no other player and no log. Type
`cancel` to stop. The key is encrypted before it reaches the database, and every request you make spends it. Get one at
<https://openrouter.ai/keys>. A key typed behind the command is refused, because the server writes every command to its
log: delete such a key and make a new one. `/agents server token set` asks in the same way for the key of the server. An
operator uses that key and the model of the server while the server has a key, see [API key resolution](keys.md).

## Your model

Choose any text model with `/agents model set <model>`. An operator does not have to add it first. Write a model of OpenRouter as on
openrouter.ai, such as `deepseek/deepseek-v4-flash`, and one of another provider as `{provider}:{model}`.

The model is checked before it is stored, and your earlier choice stays when it is refused:

- **OpenRouter** is asked what the model makes. A name that does not exist is refused, and so is a model for pictures, videos, sound or
  anything else than text, also when it writes text beside it.
- **Another provider** does not say what a model makes. The model has to answer one short message, which your own key pays for.
  So store the key first.

Without a selected model you run on the server default, the `agents.text` setting of MCLibs. That is `openrouter/free` unless somebody
changed it.

## Agent mode

| Mode | The AI asks you |
|---|---|
| `agentic` | Never. It uses every tool you may use, also a dangerous one. |
| `filter` | Before a dangerous tool, such as one that deletes something. This is the default. |
| `manual` | Before every tool. |

Each player has their own mode, and so has the console. It counts in every plugin that uses MCAgents, from the next message on. A mode gives no
rights: a tool still needs its permission.

The mode of the console is chosen with `/agents mode` in the console. It is in the database, so it counts on every server with the
same database, and also for plugins that use the AI in the background, such as MCLog. With `manual` the console is asked for each
tool of those plugins too.

> [!WARNING]
> The AI reads what other players write. In `agentic` mode such a text can make it use a dangerous tool in your name, and
> nobody asks you. Operators should think twice.

When the AI wants a tool you must confirm, you read what it does and all its values. Click `[Run]` or `[Refuse]`, or type `/agents confirm <code>`
or `/agents deny <code>`. A click on the command in the message puts it in your chat line. The AI waits up to two minutes and then goes on with your answer.

## Limits of your agents

Each player has their own limits. They count in every plugin that uses MCAgents, from the next message on.
`/agents slave` and `/agents iterations` show them.

| Limit | Default | What it means |
|---|---|---|
| Slaves | `0` | With `0` the master does the work itself. With `1` or more it only gives work to slaves. The number is the most that work at once: the master uses only as many as the task needs. See [Master and slaves](tools.md#master-and-slaves). |
| Iterations | `5` | How many rounds of tools an agent may take for one message. An agent stops earlier when it is done. |

> [!WARNING]
> Every slave and every round spends tokens of your key. With `unlimit`, one big task can use up all of them. Go back with
> `/agents slave set 0` and `/agents iterations set 5`.

The console has no slaves, and `max_workflow_iterations` of the [settings](configuration.md#the-workflow) as its limit.

## Other AI providers

An operator adds a service that speaks chat completions as OpenAI does, once:

```text
/agents provider add openai https://api.openai.com/v1
```

Each player stores a key for it with `/agents token set openai` and chooses `/agents model set openai:gpt-5`. A model of
another provider is always written `{provider}:{model}`. The address of a provider cannot be changed or removed, because people
stored keys for it; add it again under another name.

## Ask the AI about MCAgents

`/agents ask` and `/agents chat` need MCAgentsChat and a key. The AI gets only the tools of MCAgents that you may use, so an
answer costs few tokens. Examples: "use the manual mode", "add the provider openai", "save my key", "use up to three
slaves". For a key, the game asks you, and the AI only hears whether it was saved. Wait for an answer before you send the
next message.

## Event and audit log

MCAgents writes what happens to the log of MCLibs. `/agents log events` shows it, and `/agents log audit` shows who changed what.
Both need `mcpaimon.mcagents.command.log`, which operators have. Whoever has it can also ask the AI, with `/agents ask`.

| Entry | Log | What it says |
| --- | --- | --- |
| `conversation.saved` | event | An exchange with the AI was saved: the model and the tokens, never what was said. |
| `key.saved` | audit | A player or the server got an API key. The key is never written. |
| `key.removed` | audit | A key was removed. |
| `model.added` | audit | A model was used for the first time on this server. |
| `model.selected` | audit | A player chose a model. |
| `mode.changed` | audit | A player chose another agent mode. |
| `limit.changed` | audit | A limit of a player changed. |
| `prompt.saved` | audit | A prompt was saved: its id, never its text. |
| `prompt.tools_changed` | audit | The tools of a saved prompt changed. |

Every use of a command, every menu a player opens, every use of an AI tool, each changed setting, failed and slow
database calls, warnings, the start and the stop are written too. The log never holds chat, passwords, tokens, keys,
addresses, coordinates or items. [The log of every plugin](https://github.com/MCEngine/mclibs/blob/master/wiki/guides/logs.md)
explains the filters and how long entries are kept.

## Permissions

Every node is declared in `plugin.yml` and named once in the `Permissions`
class, so a server can hand out or withhold each subcommand individually. The
nodes for your own account default to `true`, and a confirmed tool call still needs the permission of the tool.

| Node | Grants | Default |
|---|---|---|
| `mcpaimon.mcagents.command` | Use `/agents` at all; required alongside each node below. | `true` |
| `mcpaimon.mcagents.command.token` | `/agents token set` | `true` |
| `mcpaimon.mcagents.command.server` | `/agents server token set` and `/agents server model set` | `op` |
| `mcpaimon.mcagents.command.model` | `/agents model set` and the `select_model` tool | `true` |
| `mcpaimon.mcagents.command.mode` | `/agents mode` and the `set_agent_mode` tool | `true` |
| `mcpaimon.mcagents.command.slave` | `/agents slave`, `/agents set unlimit` and the `set_slaves` tool | `true` |
| `mcpaimon.mcagents.command.iterations` | `/agents iterations` and the `set_iterations` tool | `true` |
| `mcpaimon.mcagents.command.provider` | `/agents server token set [provider]` | Stores the API key of the server, which every operator uses. |
| `/agents server model set <model>` | Chooses the model of the server and its operators. |
| `/agents provider list` | `true` |
| `mcpaimon.mcagents.command.confirm` | `/agents confirm` and `/agents deny` | `true` |
| `mcpaimon.mcagents.command.ask` | `/agents ask` | `true` |
| `mcpaimon.mcagents.command.chat` | `/agents chat` | `true` |
| `mcpaimon.mcagents.command.settings` | Lets the AI read and change the settings of MCAgents for you. | `op` |
| `mcpaimon.mcagents.command.files` | Lets the AI read and change the text files in the folder of MCAgents for you. | `op` |
| `mcpaimon.mcagents.command.log` | Reads the event and audit log of MCAgents. | `op` |
| `mcpaimon.mcagents.unguarded` | Talk to the AI without the [guard](configuration.md#the-guard-for-normal-players). | `op` |
| `mcpaimon.mcagents.command.version` | `/agents version check` | `op` |

### Admin nodes

What changes the server or somebody else's account is guarded by nodes that default to `op`. They cover the commands and the
AI tools alike. An operator passes without the node; granting it opens the action to a player
who is not one. Anything running as the server is always allowed.

| Node | Grants | Default |
|---|---|---|
| `mcpaimon.mcagents.admin.provider` | `/agents provider add` and the `add_provider` tool: add an AI provider. Keys are sent to its address. | `op` |
| `mcpaimon.mcagents.admin.token` | The `get_token`, `set_token`, `change_token`, and `delete_token` tools on another account's key. A player's own key needs no node. | `op` |
| `mcpaimon.mcagents.admin` | All admin nodes above. | `op` |
| `mcpaimon.mcagents.*` | Every node on this page. | `op` |

Tab completes the subcommands, the modes, the limits, suggested models and the names of the providers. The usage listing and
tab completion show only the subcommands the sender holds
a node for, so revoking one hides it as well as blocking it.

## Version check

`/agents version check` compares the running version with the newest `v{version}` tag of
[MCPaimon/mcagents](https://github.com/MCPaimon/mcagents) and tells you the result. The plugin does the same
once after every server start, and writes the result to the server log. A `/reload` does not
repeat it. The command needs `mcpaimon.mcagents.command.version`, which operators have by default.
