# Tools

## Built-in AI tools

- `set_token`, `change_token`: Has you type an API key and stores it for an account. The AI never sees it, only whether it was saved.
- `get_token`: Tells whether an account has a key set. It never returns the key, because what a tool answers is sent to the AI service.
- `delete_token`: Removes a key from an account.
- `get_ai_settings`: Shows your mode, your [limits](commands.md#limits-of-your-agents) and your model, the AI providers, and the models you can choose.
- `set_agent_mode`: Sets your [mode](commands.md#agent-mode). It always asks you in the mode `filter`, so a text the AI reads cannot lift the check.
- `set_slaves`, `set_iterations`: Set your [limits](commands.md#limits-of-your-agents).
- `select_model`: Chooses the model that answers you.
- `create_model`: Registers a model for the whole server (requires OP or `mcpaimon.mcagents.admin.model`).
- `delete_model`: Removes a model for the whole server (same node). One that saved conversations were held with stays, and one
  that the settings name is registered again at the next start.
- `add_provider`: Adds an AI provider for the whole server (requires OP or `mcpaimon.mcagents.admin.provider`).

The token tools take a `provider`, OpenRouter without one. Operators also get the tools that read and change the settings, see
[Configuration](configuration.md).

The four token tools act on the caller's own account freely; aiming one at
another account requires OP or `mcpaimon.mcagents.admin.token`. See
[Commands and permissions](commands.md#admin-nodes).

- `create_prompt`: Saves a new reusable prompt, optionally limited to specific tools. The server saves prompts of the server; players save personal ones. After saving, fitting tools may be suggested (see [Prompts](prompts.md)) but are never added automatically. An account has at most 50 prompts of 4000 characters, with ids of 1 to 64 lower case letters, digits, `_` or `-`.
- `find_player`: Finds a player by name or UUID: name, UUID and whether they are online. A hidden player counts as offline. By name, an offline player is found on Paper only.
- `list_online_players`: Lists the online players you can see.

  These two are in the category `general`. Every conversation gets them, also one that is about a single plugin.
- `add_prompt_tools`: Adds tools to an existing prompt: one of the server for the server, one of their own for players. Tools are only added, never removed.
- `read_prompt`, `edit_prompt`, `delete_prompt`: List and show, change, and delete a saved prompt: one of the server for the
  server, one of their own for players.
- `ask_global`: Asks the central server's own agent a question (see [Two brains](#two-brains-ask_global)). Registered only when `database.type` is `central`.

`delete_token`, `set_agent_mode`, `set_slaves`, `set_iterations`, `create_model`, `delete_model`,
`add_provider`, `create_prompt`, `edit_prompt`, `delete_prompt` and `add_prompt_tools`
[wait for you](#tools-that-wait-for-you).

See [`TOOL_CREATOR.md`](../TOOL_CREATOR.md) for the rules and template for
creating new tools.

## Tools that wait for you

The AI reads text that players wrote: chat, signs, stories, logs. Such a text can tell it to
use a tool. A tool whose `needsConfirmation()` is true counts as dangerous. Your [mode](commands.md#agent-mode) decides which
tools wait: the dangerous ones, every tool, or none.

MCAgents shows the player, or the console for the server, what the tool does and all its values in plain words, with a code that works once and for
2 minutes. `/agents confirm <code>` runs it, after the permission was checked again, and `/agents deny <code>` refuses it. The
AI waits, and goes on with the result or with your refusal. Each request, answer and expiry is in the log of MCLibs, with the
tool name and the result only.

Only the caller the AI acted for can confirm. At most 5 calls wait for one person, and a call whose
arguments are too long to show is refused. API keys in the arguments are shown shortened. If you did
not ask for what you see, refuse it.

## Answers in plain words

A player never reads JSON. The AI is told to answer in words, and what still comes as JSON is written as lines, such as
`Display name: Zombie Slayer`. A tool call or a JSON schema in an answer is taken out. When a model writes a call as text
instead of making it, MCAgents runs it like any other call, with the same permission and confirmation. The answer to a
request of the server itself is not changed, because a plugin may have asked for JSON.

## Tool permissions

Every tool has a permission node, and a player is only ever offered the tools
they may use: an operator gets every tool, anyone else gets the tools whose
node they hold. The others are left out of the request entirely — no category,
no name, no schema — so the player spends no tokens on tools they cannot call.
The node is checked again when a tool runs, so a tool the AI asks for anyway is
refused with `Error: Access Denied`.

| Caller | May use a tool when |
|---|---|
| The server (console, plugin actions) | Always. |
| An online player | They are OP, or hold the tool's node. |
| Anyone else (an offline player, another caller type) | The node is registered with `default: true`. |

- A tool names its node with `AgentTool#getPermission()`. If that is blank, the
  node is `mcpaimon.mcagents.tool.<tool_name>`.
- The built-in tools use `mcpaimon.mcagents.tool.<name>` (`default: true`,
  children of `mcpaimon.mcagents.tool.*`), except `create_model`, `delete_model` and `add_provider`, which use the
  [admin nodes](commands.md#admin-nodes), and `set_agent_mode` and `select_model`, which use the nodes of `/agents mode` and
  `/agents model`.
- A plugin chooses who gets its tools by declaring their nodes in its
  `plugin.yml`. A node nobody declared is registered by MCAgents: with
  `default: true` when it is `mcpaimon.mcagents.tool.<tool_name>`, and with
  `default: op` when the tool names a node of its own.

## Two brains: `ask_global`

With `database.type: central`, MCAgents runs two brains. Its own agents
answer every prompt on the game server, as always. The central server
([`MCEngine/server-axum`](https://github.com/MCEngine/server-axum))
runs a second agent with two tools of its own: a search over the network-wide
knowledge store (MCLog's log from every server, plus knowledge pages added on
the central server) and a web search.

`ask_global(question)` hands one question from the first brain to the second,
with the caller's own key and model, at
`POST /api/mcagents/ask_global`. The central server spends that key for the one
request and never stores it, so the tool is open to every caller. The log holds
what every player wrote, so it is searched only for the server and for players
who hold `mcvassago.mclog.search`; everyone else gets answers from the
knowledge pages and the web. When the model belongs to another provider, or `openrouter.url` points at another service, that address goes along as
`api_url` (see [Configuration](configuration.md#your-own-openrouter-compatible-service)). The answer comes back with its sources, for the local agent to use. It
is listed under the `knowledge` category, which is added to the `categories` of the settings
the first time it is registered.

With any other `database.type` the tool is not registered, so no agent ever sees
it.

## The file tools

`mcagents_read_file` and `mcagents_change_file` read and change the text files (`txt`, `md`, `json`, `yml`, `yaml`, `csv`) in
`plugins/MCAgents/`. Every plugin has such a pair for its own folder, from MCLibs. They need `mcpaimon.mcagents.command.files`,
which only operators have by default; nobody else is ever offered them. A change waits for a confirmation.

Tools written as scripts belong to [MCAgentsChat](https://github.com/MCPaimon/mcagents-chat).

## Master and slaves

Every message is answered by a **master**. By default it works alone: it uses the tools itself and writes the answer.

With `/agents slave set 1` or more, the master never works itself. It gives every piece of the work to a **slave** and writes
the answer from their reports. The number is the most that work at the same time. The master uses only as many as the task
needs. With `unlimit` it may use any number, but never more than 50 at the same time.

Every slave has a **scope**: what it may work on. Two slaves never have the same scope, each one is told what the others work
on, and none may work outside its own, so no work is done twice. A slave that finds something outside its scope reports it to
the master at once. The master then decides whether that slave takes it over, whether a new slave gets it, or whether the task
does not need it.

The master has three tools:

- `spawn_slave` hands a task to a new slave. It takes `agent-id` (unique within the session), `type`, `modality`, `scope`
  and `task`.
- `continue_slave` gives a slave a new scope and more to do, also while it works.
- `finish_task` ends the work.

A slave has `report_to_master` and `finish_task`, beside the tools of the caller.

You can write to the master while it works, if the plugin you talk through supports it, as MCAgentsChat does. It reads your
message in its next round. A new message starts the count of rounds again.

A slave that passes `slave_timeout` (see [Configuration](configuration.md#the-workflow)) is stopped and answers with a timeout
message. A caller can pass a progress listener (see [Extensions](extensions.md)) to hear when each slave is assigned and when
it reports. No two sessions share a master, so no two players do either.

The agent types are listed in `AGENT_TYPE` in the `tools` module:

| Group | Types |
|---|---|
| Management and control | `orchestrator`, `planner`, `router` |
| Execution and processing | `executor`, `generator`, `analyzer`, `extractor`, `summarizer`, `translator` |
| Validation and monitoring | `monitor`, `auditor`, `validator`, `critic` |

The nine modalities are listed in `Modality` in MCLibs. MCAgents is chat based, so only
`text`, `decisions`, `embeddings` and `rerank` are available. Asking for any
other modality answers `This {modality} service is not available.` without
spawning a slave.

## The tool workflow

To keep token usage low, a prompt is resolved through a staged funnel instead
of sending every tool definition on every call:

0. **Permissions** — only the tools the caller may use are considered, and only
   the categories that hold one of them are listed (see
   [Tool permissions](#tool-permissions)). A caller with no usable tool skips
   the tool calls altogether.
1. **Categories** — the AI selects every relevant category in a single call.
2. **Tool shortlist** — the AI is shown only the *names and descriptions* of the
   tools in those categories (never their JSON schemas) and picks the relevant ones.
3. **Loop** — after any tools run, the workflow loops so the AI can request more
   categories or tools until it has enough to answer, or calls `finish_task`.
4. **Tool call** — only the shortlisted tools are sent with their full bodies
   (name, description, and JSON schema), so the model produces concrete calls;
   the results are then summarised for the caller.

Categories come from the settings; see [Prompts](prompts.md).

## Prompt caching

When the active model supports prompt caching, the workflow uses it: models with
automatic caching (OpenAI, DeepSeek, Grok, and others behind OpenRouter) benefit
with no configuration, and models that need an explicit breakpoint (Anthropic
Claude, Google Gemini) receive a `cache_control` marker on the reused system
prompt.
