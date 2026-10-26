# Tools

## Built-in AI tools

- `set_token`: Sets an AI token for an account.
- `change_token`: Changes an existing AI token.
- `get_token`: Retrieves the token status for an account.
- `delete_token`: Removes a token from an account.
- `create_model`: Registers a new OpenRouter model (Requires OP).
- `create_prompt`: Saves a new reusable prompt, optionally limited to specific tools. The server saves server prompts into `prompts.json`; players save personal prompts into the database. After saving, fitting tools may be suggested (see [Prompts](prompts.md)) but are never added automatically.
- `add_prompt_tools`: Adds owner-confirmed tools to an existing prompt — `prompts.json` for the server, the account's database prompt for players. Tools are only added, never removed.

See [`TOOL_CREATOR.md`](../TOOL_CREATOR.md) for the rules and template for
creating new tools.

## Custom external tools

Beyond the built-in set, the plugin dynamically loads and executes external
scripts (`.py`, `.sh`, `.bat`) mapped through Markdown definitions, so a server
can add its own tools without writing Java.

## Managers and agents

Every prompt runs in a session of its own, with a **manager** agent that never
does the work itself, even when the prompt is a single step. The manager is
offered only two tools:

- `spawn_agent` — hands one task to a new agent. It takes `agent-id` (unique
  within the session, so a problem can always be traced to one agent), `type`,
  `modality` and `task`. Several calls in one turn run their agents in
  parallel.
- `finish_task` — ends the session once the agents' reports answer the prompt.

Each agent runs the tool workflow below on its own task, and answers only the
manager. An agent that passes `worker_timeout` (see
[Configuration](configuration.md#the-workflow)) answers with a timeout message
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

The nine modalities are listed in `MODALITY`. MCAgents is chat based, so only
`text`, `decisions`, `embeddings` and `rerank` are available. Asking for any
other modality answers `This {modality} service is not available.` without
spawning an agent.

## The tool workflow

To keep token usage low, a prompt is resolved through a staged funnel instead
of sending every tool definition on every call:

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
