# Prompts and data files

## Data files (`plugins/MCAgents/`)

The plugin manages its registry files in the data folder, creating each with
sensible defaults on first run:

| File | Contents |
|---|---|
| `categories.json` | Tool category ids mapped to descriptions. |
| `prompts.json` | The server prompts, free-form and tool-limited, as `"id": { "prompt", "tools": [ ... ] }`. |

## Server prompts (`prompts.json`)

A non-empty `tools` array limits the AI to exactly those tools, while an empty
array runs the full workflow. The default file ships examples for one, two, and
three tools (`mcai_token_get`, `example_two_tools`, and `example_three_tools`):

```json
{
  "example": {
    "prompt": "What is the weather like in Bangkok right now?",
    "tools": []
  },
  "mcai_token_get": {
    "prompt": "What is my current AI token status?",
    "tools": ["get_token"]
  },
  "example_two_tools": {
    "prompt": "Register the OpenRouter model deepseek/deepseek-v4-flash, then tell me my current AI token status.",
    "tools": ["create_model", "get_token"]
  }
}
```

The `tools` value must be a JSON array. Entries found in the legacy
`prompts.yml` and `test_tools.yml` files are migrated into `prompts.json`
automatically on first load.

The registry is read from disk when the plugin enables. MCAgentsChat rereads it
on demand with `/chat reload prompts`, which calls back into MCAgents.

## Registering entries from another plugin

Other plugins can extend these registries at runtime through the provider,
which persists new entries and skips ids that already exist:

- `provider.registerCategory(id, description)`
- `provider.registerPrompt(id, prompt, tools)`

Anything running as the server can also ask the AI to save a server prompt via
the built-in `create_prompt` tool.

## Player prompts (database)

`prompts.json` serves the server only. Players create their own prompts by
asking the AI to save one with the `create_prompt` tool. Player prompts use
the same structure — a prompt text plus an optional comma-separated `tools`
list — but are stored per account in the `ai_prompts` table of the configured
database backend (SQLite, MySQL, PostgreSQL, MongoDB, or the central API
server).

MCAgents no longer runs a saved prompt from a command of its own — that moved to
`/chat prompt [id]` in MCAgentsChat. A plugin built on the provider does the same
thing directly: read an account's prompts with `getAccountPrompts` and
`getAccountPrompt`, or the server registry with `getPromptIds` and `getPrompt`,
then send the text through `sendPrompt` or `sendPromptWithTools`.

## Tool suggestions on save

Whenever a prompt is saved with `create_prompt`, the plugin looks for
registered tools that might fit it using a single AI call that sends only the
candidate tool names and descriptions — one cheap request regardless of how
many tools match. Every match is returned to the owner in one batched
suggestion. Nothing is added automatically: the owner is asked first, and only
the tools they confirm are applied via `add_prompt_tools`.
