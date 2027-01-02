# Prompts and categories

MCAgents writes no file for its prompts and categories. Those of the server are in the settings, see
[Configuration](configuration.md); those of a player are in the database.

## Prompts of the server

`prompts` in the settings holds each prompt below its id. A non-empty `tools` list limits the AI to exactly those tools, while
an empty list runs the full workflow:

```yaml
prompts:
  example:
    prompt: "What is the weather like in Bangkok right now, and what time is it on the server?"
    tools: []
  example_two_tools:
    prompt: "Register the OpenRouter model deepseek/deepseek-v4-flash, then tell me my current AI token status."
    tools: [create_model, get_token]
```

Anything running as the server can ask the AI to save one with the built-in `create_prompt` tool. A prompt that was changed by
command counts after a restart, or when a plugin calls `prompts().reload()` on the `AgentService`. When the settings cannot be
read, the prompts in memory stay.

## Tool categories

`categories` in the settings holds each category id with its description. The AI picks categories by their description, so change
one when the AI picks the wrong ones. Another plugin adds a category with `registerCategory(id, description)` on the
[`AgentService`](extensions.md). It is saved in the settings, and an id that already exists keeps its description.

## Prompts of a player

Players create their own prompts by
asking the AI to save one with the `create_prompt` tool, and read, change and
delete them with `read_prompt`, `edit_prompt` and `delete_prompt`. Player prompts use
the same structure — a prompt text plus an optional comma-separated `tools`
list — but are stored per account in the `ai_prompts` table of the configured
database backend (SQLite, MySQL, PostgreSQL, MongoDB, or the central API
server).

MCAgents has no command that runs a saved prompt. Another plugin does it: it reads
the prompt from `prompts()` on the [`AgentService`](extensions.md) and sends its
text, limited to the tools the prompt names.

## Tool suggestions on save

Whenever a prompt is saved with `create_prompt`, the plugin looks for
registered tools that might fit it using a single AI call that sends only the
candidate tool names and descriptions — one cheap request regardless of how
many tools match. Every match is returned to the owner in one batched
suggestion. Nothing is added automatically: the owner asks the AI to add the
ones they want, and confirms the `add_prompt_tools` call.
