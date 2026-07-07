**Global Instructions for AI Agents regarding Tester Creation**

This document outlines the strict rules and universal template for registering automated tests in the MCAgents ecosystem, so any plugin (this plugin or an extension) can have its commands, workflow logic, and tools exercised by the AI without manual play. All AI agents must read and understand this workflow before generating any test entries.

Tests are data, not code: they live in a single JSON registry, grouped by plugin name. You do not compile anything to add tests — you add a section to `tester.json` and run `/ai tester`.

## 1. The Test Registry (`tester.json`)

The plugin manages one registry file in its data folder, created with a working `mcagents` example on first run:

```
plugins/MCAgents/tester.json
```

It is a map of **plugin name → test id → test entry**. Each plugin owns a top-level section so several plugins can register their own regression tests in one file without colliding:

```json
{
  "mcagents": {
    "token_status": {
      "prompt": "What is my current AI token status?",
      "tools": ["get_token"]
    },
    "create_platform_and_model": {
      "prompt": "Create a new AI platform named OpenAI with the URL https://api.openai.com/v1, then register the model gpt-4o under it.",
      "tools": ["create_platform", "create_model"]
    }
  }
}
```

To register your own plugin's tests, add a section keyed by **your plugin's name** (choose a stable, lowercase id — this is the `<plugin>` argument of `/ai tester`). Never edit or remove another plugin's section.

## 2. Test Entry Contract

Each test entry has exactly two fields:

- **`prompt`** (string, required): the message sent to the AI, written exactly as a player or the console would type it. This is the behaviour under test.
- **`tools`** (array of strings, required): the tool names the AI is allowed to use for this test.
  - A **non-empty** array limits the AI to exactly those tools (the category/selection funnel is skipped) — use this to test a specific tool or a specific multi-tool flow.
  - An **empty** array (`[]`) runs the full workflow, letting the AI pick categories and tools on its own — use this to test end-to-end reasoning.
  - The legacy comma-separated string form (`"tools": "tool_a, tool_b"`) is still accepted for backward compatibility, but new entries must use the array form.

## 3. Tool Registration Rule (Mandatory)

The tools you name must be **registered with the provider** through `MCAgentsProvider#registerTool` (see [`TOOL_CREATOR.md`](TOOL_CREATOR.md)). Registration is what makes a tool name resolvable at test time.

- Names that resolve to registered tools are sent to the AI as that test's tool set.
- If **none** of the named tools resolve (e.g. a typo, or the extension that owns them is not installed), the test falls back to the full workflow instead of failing — so a green run does not by itself prove your tool was exercised. Always spell tool names exactly as their `getName()` returns, and make sure the owning plugin/extension is loaded.

## 4. The Tester Account (`config.yml`)

Tests never touch a player's or the console's account. They run against a dedicated **tester account** configured once in `config.yml`:

```yaml
tester:
  platform: openrouter
  model: deepseek/deepseek-v4-flash
  token: "your-tester-token"
```

- `tester.platform` must be one of the entries defined under `platforms` in `config.yml` (that is where its URL comes from).
- `tester.model` is passed straight through to the provider, so it does not need to be pre-registered.
- `tester.token` is the API token spent by the tests.

## 5. Running Tests and Reading Reports

The command is restricted to **operators and the console** because it spends the tester token and writes files. Tab completion suggests the registered plugin names, then that plugin's test ids.

- `/ai tester <plugin>` — run every test registered for the plugin.
- `/ai tester <plugin> <id>` — run a single test by id.

Each test writes one Markdown report; all tests from a single command share one timestamped folder:

```
plugins/MCAgents/tester/<plugin>/<yyyy-MM-dd_HH-mm-ss>/<id>.md
```

Every report follows this exact layout — the prompt, the AI's result, and an AI-generated evaluation summary:

```md
prompt:
{prompt message}

result:
{result message}

summary:
{summary message}
```

A failed test (for example a bad token or an API error) is captured into the report rather than aborting the run, so the whole suite always completes.

`tester.json` is loaded once on startup. After editing it, restart the server (or reload the plugin) to pick up the changes.

## 6. Universal Template

Use the following template when registering tests for a new plugin. Replace `your_plugin`, the ids, prompts, and tool names with your own. Keep ids short, stable, and unique within your section.

```json
{
  "your_plugin": {
    "single_tool_test": {
      "prompt": "A natural-language request that should trigger exactly one of your tools.",
      "tools": ["your_tool_name"]
    },
    "multi_tool_flow": {
      "prompt": "A request that should make the AI call several of your tools in order.",
      "tools": ["your_first_tool", "your_second_tool"]
    },
    "full_workflow_test": {
      "prompt": "An open-ended request that tests the AI's own category and tool selection.",
      "tools": []
    }
  }
}
```

## 7. Best Practices

- **One behaviour per test.** Keep each prompt focused so a report clearly points at what passed or failed.
- **Name the tools you mean to test.** Prefer an explicit `tools` array over `[]` when the point of the test is a specific tool or flow; reserve `[]` for exercising the selection workflow itself.
- **Write prompts as users would.** The prompt is the contract under test; phrase it the way a real player or console operator would.
- **Use stable ids.** Report folders and the `/ai tester <plugin> <id>` argument depend on the id; renaming an id orphans older reports.
- **Do not put secrets in prompts.** Reports are written to disk in plain text.
