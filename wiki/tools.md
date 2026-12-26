# Tools

## Built-in AI tools

- `set_token`, `change_token`: Has you type an API key and stores it for an account. The AI never sees it, only whether it was saved.
- `get_token`: Tells whether an account has a key set. It never returns the key, because what a tool answers is sent to the AI service.
- `delete_token`: Removes a key from an account.
- `get_ai_settings`: Shows your mode and model, the AI providers, and the models you can choose.
- `set_agent_mode`: Sets your [mode](commands.md#agent-mode). It always asks you in the mode `filter`, so a text the AI reads cannot lift the check.
- `select_model`: Chooses the model that answers you.
- `create_model`: Registers a model for the whole server (requires OP or `mcpaimon.mcagents.admin.model`).
- `add_provider`: Adds an AI provider for the whole server (requires OP or `mcpaimon.mcagents.admin.provider`).

The token tools take a `provider`, OpenRouter without one. Operators also get the tools that read and change the settings, see
[Configuration](configuration.md).

The four token tools act on the caller's own account freely; aiming one at
another account requires OP or `mcpaimon.mcagents.admin.token`. See
[Commands and permissions](commands.md#admin-nodes).

- `create_prompt`: Saves a new reusable prompt, optionally limited to specific tools. The server saves server prompts into `prompts.json`; players save personal prompts into the database. After saving, fitting tools may be suggested (see [Prompts](prompts.md)) but are never added automatically. An account has at most 50 prompts of 4000 characters, with ids of 1 to 64 lower case letters, digits, `_` or `-`.
- `add_prompt_tools`: Adds tools to an existing prompt: `prompts.json` for the server, the account's database prompt for players. Tools are only added, never removed.
- `ask_global`: Asks the central server's own agent a question (see [Two brains](#two-brains-ask_global)). Registered only when `database.type` is `central`.

`delete_token`, `set_agent_mode`, `create_model`, `add_provider`, `create_prompt` and `add_prompt_tools`
[wait for you](#tools-that-wait-for-you).

See [`TOOL_CREATOR.md`](../TOOL_CREATOR.md) for the rules and template for
creating new tools.

## Tools that wait for you

The AI reads text that players wrote: chat, signs, stories, logs. Such a text can tell it to
use a tool. A tool whose `needsConfirmation()` is true counts as dangerous. Your [mode](commands.md#agent-mode) decides which
tools wait: the dangerous ones, every tool, or none.

MCAgents shows the player, or the console for the server, the tool and all its arguments, with a code that works once and for
2 minutes. `/agents confirm <code>` runs it, after the permission was checked again, and `/agents deny <code>` refuses it. The
AI waits, and goes on with the result or with your refusal.

Only the caller the AI acted for can confirm. At most 5 calls wait for one person, and a call whose
arguments are too long to show is refused. API keys in the arguments are shown shortened. If you did
not ask for what you see, refuse it.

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
  children of `mcpaimon.mcagents.tool.*`), except `create_model` and `add_provider`, which use the
  [admin nodes](commands.md#admin-nodes), and `set_agent_mode` and `select_model`, which use the nodes of `/agents mode` and
  `/agents model`.
- A plugin chooses who gets its tools by declaring their nodes in its
  `plugin.yml`. A node nobody declared is registered by MCAgents: with
  `default: true` when it is `mcpaimon.mcagents.tool.<tool_name>`, and with
  `default: op` when the tool names a node of its own.
- A script tool takes an optional `[PERMISSION]:` line in its Markdown
  definition, which keeps it for operators and players who hold that node;
  without one it uses `mcpaimon.mcagents.tool.<name>`, which everyone has.

## Two brains: `ask_global`

With `database.type: central`, MCAgents runs two brains. Its own manager and
workers answer every prompt on the game server, as always. The central server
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
is listed under the `knowledge` category, which is added to `categories.json`
the first time it is registered.

With any other `database.type` the tool is not registered, so no agent ever sees
it.

## Custom external tools

Beyond the built-in set, the plugin dynamically loads and executes external
scripts (`.py`, `.sh`, `.bat`) mapped through Markdown definitions, so a server
can add its own tools without writing Java.

A definition carries `[NAME]:`, `[DESCRIPTION]:`, `[CATEGORIES]:` and
`[SCHEMA]:`, and may carry `[PERMISSION]:` to gate the tool on a node of the
server's choosing.

The script reads the arguments the AI chose from its standard input, as one JSON
object, and what it prints is the answer. Read them with a JSON parser and never
put them into a shell command: a player can ask the AI for any text. A script is
stopped after 30 seconds, and the AI gets at most 64 KB of its output.

## Managers and agents

Every prompt runs in a session of its own, with a **manager** agent that never
does the work itself, even when the prompt is a single step. The manager is
offered only two tools:

- `spawn_agent` — hands one task to a new agent. It takes `agent-id` (unique
  within the session, so a problem can always be traced to one agent), `type`,
  `modality` and `task`. Several calls in one turn run their agents in
  parallel: at most 5 a turn, and 10 in a session.
- `finish_task` — ends the session once the agents' reports answer the prompt.

Each agent runs the tool workflow below on its own task, and answers only the
manager. An agent that passes `worker_timeout` (see
[Configuration](configuration.md#the-workflow)) is stopped and answers with a timeout message
instead, so the final answer can mix answers and timeouts. The manager reads the reports, assigns more work if anything is
missing, and writes the final answer. If its first round assigns nothing, the
whole prompt goes to one `executor` agent. A caller can pass a progress
listener (see [Extensions](extensions.md)) to hear when each agent is assigned
and when it reports back. No two sessions share a manager, so no two players or
operations do either.

The agent types are listed in `AGENT_TYPE` in the `tools` module:

| Group | Types |
|---|---|
| Management and control | `orchestrator`, `planner`, `router` |
| Execution and processing | `executor`, `generator`, `analyzer`, `extractor`, `summarizer`, `translator` |
| Validation and monitoring | `monitor`, `auditor`, `validator`, `critic` |

The nine modalities are listed in `Modality` in MCLibs. MCAgents is chat based, so only
`text`, `decisions`, `embeddings` and `rerank` are available. Asking for any
other modality answers `This {modality} service is not available.` without
spawning an agent.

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

Categories come from `categories.json`; see [Prompts](prompts.md).

## Prompt caching

When the active model supports prompt caching, the workflow uses it: models with
automatic caching (OpenAI, DeepSeek, Grok, and others behind OpenRouter) benefit
with no configuration, and models that need an explicit breakpoint (Anthropic
Claude, Google Gemini) receive a `cache_control` marker on the reused system
prompt.
