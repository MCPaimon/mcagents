# Tools

## Built-in AI tools

- `set_token`: Sets an AI token for an account.
- `change_token`: Changes an existing AI token.
- `get_token`: Retrieves the token status for an account.
- `delete_token`: Removes a token from an account.
- `create_model`: Registers a new OpenRouter model (Requires OP).
- `create_prompt`: Saves a new reusable prompt, optionally limited to specific tools. The console saves server prompts into `prompts.json`; players save personal prompts into the database. After saving, fitting tools may be suggested (see [Prompts](prompts.md)) but are never added automatically.
- `add_prompt_tools`: Adds owner-confirmed tools to an existing prompt — `prompts.json` for the console, the account's database prompt for players. Tools are only added, never removed.

See [`TOOL_CREATOR.md`](../TOOL_CREATOR.md) for the rules and template for
creating new tools.

## Custom external tools

Beyond the built-in set, the plugin dynamically loads and executes external
scripts (`.py`, `.sh`, `.bat`) mapped through Markdown definitions, so a server
can add its own tools without writing Java.

## The tool workflow

To keep token usage low, a prompt is resolved through a staged funnel instead
of sending every tool definition on every call:

1. **Categories** — the AI selects every relevant category in a single call.
2. **Tool shortlist** — the AI is shown only the *names and descriptions* of the
   tools in those categories (never their JSON schemas) and picks the relevant ones.
3. **Loop** — after any tools run, the workflow loops so the AI can request more
   categories or tools until it has enough to answer.
4. **Tool call** — only the shortlisted tools are sent with their full bodies
   (name, description, and JSON schema), so the model produces concrete calls;
   the results are then summarised for the player.

Categories come from `categories.json`; see [Prompts](prompts.md).

## Prompt caching

When the active model supports prompt caching, the workflow uses it: models with
automatic caching (OpenAI, DeepSeek, Grok, and others behind OpenRouter) benefit
with no configuration, and models that need an explicit breakpoint (Anthropic
Claude, Google Gemini) receive a `cache_control` marker on the reused system
prompt.
