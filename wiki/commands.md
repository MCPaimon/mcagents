# Commands and permissions

`/ai` (alias `/mcagents`) is the plugin's only command, for players and the
console alike.

## Subcommands

- `/ai ask`: Toggle stateless AI Ask Mode (players and console). Every following message is answered on its own — tools are available, but no conversation memory is kept — until you type `quit` or `exit`. While the console session is active, every console line is sent to the AI, so other console commands are paused until you quit.
- `/ai chat`: Toggle continued AI Chat Mode (players and console). Like ask mode it can call tools, but it also remembers the session's conversation so each message continues the previous ones; type `quit` or `exit` to end it. While the console session is active, every console line is sent to the AI, so other console commands are paused until you quit.
- `/ai active set <model>`: Set the active OpenRouter model for your session. Without one, your prompts run on the first model listed under `openrouter.models`.
- `/ai token set <token>`: Store your own OpenRouter API token.
- `/ai prompt [id]`: Console: run a server prompt from `prompts.json` (console only; defaults to the `example` id). Players: run one of your personal prompts saved in the database, or list them when no id is given. When the entry names tools, only those tools are sent to the AI.
- `/ai reload prompts`: Reload the prompt registry from disk (OP/Console only).
- `/ai tester <plugin> [id]`: Run the automated AI tests registered for a plugin in `tester.json` — all of them, or a single one by id — and write a Markdown report per test (OP/Console only). See [Testing](testing.md).
- `/ai help`: Display the help menu.

## Chat modes

Ask mode and chat mode both run the full tool workflow (category selection,
tool selection, execution) so the AI can call tools while it answers. The
difference is memory: chat mode carries the prior turns along as conversation
context, ask mode does not. Player messages are captured by a high-priority
chat listener; console lines are captured by a command listener while the
console session is active.

## Permissions

Every node is declared in `plugin.yml` and named once in the `Permissions`
class, so a server can hand out or withhold each subcommand individually.
Player commands default to `true` because a prompt spends the player's own
token; the two that touch shared state default to `op`.

| Node | Grants | Default |
|---|---|---|
| `mcpaimon.mcagents.command` | Use `/ai` at all; required alongside every node below. | `true` |
| `mcpaimon.mcagents.command.help` | `/ai help` | `true` |
| `mcpaimon.mcagents.command.ask` | `/ai ask` | `true` |
| `mcpaimon.mcagents.command.chat` | `/ai chat` | `true` |
| `mcpaimon.mcagents.command.prompt` | `/ai prompt` | `true` |
| `mcpaimon.mcagents.command.active` | `/ai active set` | `true` |
| `mcpaimon.mcagents.command.token` | `/ai token set` | `true` |
| `mcpaimon.mcagents.command.reload` | `/ai reload` | `op` |
| `mcpaimon.mcagents.command.tester` | `/ai tester` | `op` |

The help menu and tab completion list only the subcommands the sender holds a
node for, so revoking one hides it as well as blocking it.
