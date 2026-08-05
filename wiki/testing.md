# Automated testing (`tester.json`)

The `/ai tester` command runs the AI against a suite of saved test prompts so
commands, workflow logic, and tools can be exercised without manual play. Tests
live in `plugins/MCAgents/tester.json`, grouped by plugin name so this plugin
and any other plugin can register their own regression prompts in one file.
A default file with a working `mcagents` example is generated on first run:

```json
{
  "mcagents": {
    "token_status": {
      "prompt": "What is my current AI token status?",
      "tools": ["get_token"]
    },
    "create_model": {
      "prompt": "Register the OpenRouter model deepseek/deepseek-v4-flash.",
      "tools": ["create_model"]
    }
  }
}
```

Each test's `tools` array limits the AI to exactly those tools (an empty array
runs the full workflow), matching the `prompts.json` format described in
[Prompts](prompts.md).

## The tester account

Tests always run against the dedicated **tester account** configured in
`config.yml`, independent of any player or the console:

```yaml
tester:
  model: deepseek/deepseek-v4-flash
  token: "your-tester-token"
```

Both values are read on every run, so editing `config.yml` and reloading is all
it takes to switch the tester's model or key. The command is restricted to
`mcpaimon.mcagents.command.tester` (operators by default) because it spends the
tester token and writes files.

## Running tests

- `/ai tester <plugin>` runs every test registered for the plugin.
- `/ai tester <plugin> <id>` runs a single test.

## Reports

Each test produces a Markdown report at
`plugins/MCAgents/tester/<plugin>/<yyyy-MM-dd_HH-mm-ss>/<id>.md`, where all tests
from one command share a timestamped folder. The report records the prompt, the
AI's result, and an AI-generated evaluation summary:

```md
prompt:
{prompt message}

result:
{result message}

summary:
{summary message}
```

See [`TESTER_CREATOR.md`](../TESTER_CREATOR.md) for the rules and template
another plugin follows to register its own tests in `tester.json`.
