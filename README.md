# MCAgents

The MCPaimon Minecraft AI framework, assembled as a single Gradle multi project
build. Every module shares one semantic version (`project-version`, currently
`5.0.0`) and the group `io.github.mcpaimon`. Java sources live under the base
package `io.github.mcpaimon.mcagents`; the group id is deliberately shorter, so
the published coordinates below are unaffected by the package name.

## Modules

| Module | Path | Artifact | Description |
|---|---|---|---|
| api | `api/` | `io.github.mcpaimon:mcagents-api` | Pure Java interfaces and immutable data models. |
| tools | `tools/` | `io.github.mcpaimon:mcagents-tools` | Pure Java tool creation contracts (the `AITool` interface). |
| common | `common/` | `io.github.mcpaimon:mcagents-common` | Cross platform data layer, AI workflow, and the `MCAgentsProvider` entry point. |
| bukkit | `bukkit/` | `io.github.mcpaimon:mcagents-bukkit` | Shared Bukkit platform core: the `/ai` command, chat listener, and built-in AI tools. |
| spigotmc | `platforms/spigotmc/` | not published | SpigotMC plugin (`MCAgentsSpigotMC`). |
| papermc | `platforms/papermc/` | not published | PaperMC plugin (`MCAgentsPaperMC`). |
| foliamc | `platforms/foliamc/` | not published | FoliaMC plugin (`MCAgentsFoliaMC`). |
| engine | `platforms/engine/` | not published | Universal plugin (`MCAgents`) — one jar for all three servers. |

## Which jar to install

`MCAgents.jar` from the `engine` module is the one to reach for: it detects
whether it is running on SpigotMC, PaperMC, or Folia at startup and installs the
matching scheduling support, so the same file works on any of them. The three
per-platform jars are still built for anyone who wants a smaller artifact
targeted at one server.

## The AI platform

MCAgents talks to exactly one AI provider: **OpenRouter**. Its endpoint is built
in, so nothing has to be registered and no command takes a platform argument.
Models remain configurable, because OpenRouter serves many of them behind that
single endpoint:

```yaml
openrouter:
  # The models offered by '/ai active set <model>', registered on startup.
  # The first entry is the server default, used by an account that has not
  # selected a model of its own.
  models:
    - deepseek/deepseek-v4-flash
```

Every account authenticates with its own OpenRouter API key. Players store
theirs with `/ai token set <token>`; the console and the automated tester read
theirs from `config.yml` (see [Console and tester credentials](#console-and-tester-credentials)).

## Console and tester credentials

The console is not a player, so it cannot run `/ai token set`. Its model and
token live in `config.yml` and are read **on every prompt**, which means an edit
plus a reload takes effect immediately and no console token is ever written to
the database:

```yaml
console:
  model: "deepseek/deepseek-v4-flash"
  token: "your-console-token"

tester:
  model: deepseek/deepseek-v4-flash
  token: "your-tester-token"
```

Players are unaffected and always spend their own token: the configured
credential is never used as a fallback for a player account.

## The provider

`MCAgentsProvider` is the single source of truth: it owns the storage backend
and the AI workflow client, keeps both private, and is the only type the bukkit
and platform layers talk to. Build one with `MCAgentsProvider.create(...)`,
which selects the backend named by `database.type` — a concrete backend is
never constructed by a caller. The rule is enforced by a test that fails the
build when platform code names a backend, `IAIDatabase`, or the workflow
client.

## Build

```sh
./gradlew build
```

Each `platforms/<target>` module produces a runnable plugin jar through the
Shadow plugin. Publishing covers the four library modules (`api`, `tools`,
`common`, `bukkit`) and targets the `MCPaimon/mcagents` GitHub Packages
repository, requiring `GITHUB_ACTOR` and `GITHUB_TOKEN`. The platform modules
are distributed as plugin jars, not as published artifacts.

## Databases

The plugin stores platforms, models, accounts, sessions, player prompts, and
logs in the backend selected by `database.type` in `config.yml`:

| Type | Backend |
|---|---|
| `sqlite` (default) | Local file database (`database.sqlite.file`). |
| `mysql` | MySQL or MariaDB server (`database.mysql.*`). |
| `postgresql` | PostgreSQL server (`database.postgresql.*`). |
| `mongodb` | MongoDB server (`database.mongodb.uri`, `database.mongodb.database`). |
| `api` | The central API server (see below). |

## Central API Server

MCAgents is the main plugin of the MCPaimon ecosystem and can store its data on
the central API server ([`MCEngine/server-expressjs`](https://github.com/MCEngine/server-expressjs))
so that multiple Minecraft servers share one platform, account, session, prompt,
and log store. Set the database type to `api` in the plugin's `config.yml`:

```yaml
database:
  type: "api"
  api:
    url: "http://localhost:3000"
    token: "your-api-token"
```

The backend behind that type talks to the server under the `/api/mcagents`
route using a Bearer token; like every backend it is internal to the `common`
module and reached only through `MCAgentsProvider`. Extensions
(PlayerTools, ServerTools, and others) only add tools to this plugin — they do
not need their own routes on the central server.

## Core Features

The essential commands, listeners, and tools formerly shipped as the separate
Core extension are built into the plugin:

- **`/ai` Command**: The main command (alias `/mcagents`) for players and console.
- **Account Management Tools**: Tools for setting, changing, getting, and deleting OpenRouter API tokens for different account types.
- **System Configuration Tools**: Tools for registering new OpenRouter models dynamically.
- **Continued AI Chat Mode**: A dedicated chat mode for players and the console where every message continues the same conversation. Like `/ai ask`, each message runs the full tool workflow (category selection, tool selection, execution) so the AI can call tools while it answers; the difference is that the prior turns are carried along as conversation context. Player messages are captured by a high-priority chat listener; console lines are captured by a command listener while the console session is active.
- **Response Countdown**: Normal players have one AI request in flight at a time — until the AI answers they cannot send another prompt or quit chat mode, and a countdown (`ai_response_timeout`, default 60s) unlocks them if the request hangs. Console and OPs are exempt.
- **Dynamic Categories**: Automatically creates management categories for tools from `categories.json`.
- **Custom External Tools**: Dynamically loads and executes external scripts (`.py`, `.sh`, `.bat`) mapped via Markdown definitions.
- **Reusable Prompt System**: Load, run, and reload JSON-based prompts, optionally limited to specific tools.

### Commands

- `/ai ask`: Toggle stateless AI Ask Mode (players and console). Every following message is answered on its own — tools are available, but no conversation memory is kept — until you type `quit` or `exit`. While the console session is active, every console line is sent to the AI, so other console commands are paused until you quit.
- `/ai chat`: Toggle continued AI Chat Mode (players and console). Like ask mode it can call tools, but it also remembers the session's conversation so each message continues the previous ones; type `quit` or `exit` to end it. While the console session is active, every console line is sent to the AI, so other console commands are paused until you quit.
- `/ai active set <model>`: Set the active OpenRouter model for your session. Without one, your prompts run on the first model listed under `openrouter.models`.
- `/ai token set <token>`: Store your own OpenRouter API token.
- `/ai prompt [id]`: Console: run a server prompt from `prompts.json` (console only; defaults to the `example` id). Players: run one of your personal prompts saved in the database, or list them when no id is given. When the entry names tools, only those tools are sent to the AI.
- `/ai reload prompts`: Reload the prompt registry from disk (OP/Console only).
- `/ai tester <plugin> [id]`: Run the automated AI tests registered for a plugin in `tester.json` — all of them, or a single one by id — and write a Markdown report per test (OP/Console only). See [Automated Testing](#automated-testing-testerjson).
- `/ai help`: Display the help menu.

### Permissions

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

### Built-in AI Tools

- `set_token`: Sets an AI token for an account.
- `change_token`: Changes an existing AI token.
- `get_token`: Retrieves the token status for an account.
- `delete_token`: Removes a token from an account.
- `create_model`: Registers a new OpenRouter model (Requires OP).
- `create_prompt`: Saves a new reusable prompt, optionally limited to specific tools. The console saves server prompts into `prompts.json`; players save personal prompts into the database. After saving, fitting tools may be suggested (see below) but are never added automatically.
- `add_prompt_tools`: Adds owner-confirmed tools to an existing prompt — `prompts.json` for the console, the account's database prompt for players. Tools are only added, never removed.

See [`TOOL_CREATOR.md`](TOOL_CREATOR.md) for the rules and template for
creating new tools.

### Tool Workflow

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

When the active model supports prompt caching, the workflow uses it: models with
automatic caching (OpenAI, DeepSeek, Grok, and others behind OpenRouter) benefit
with no configuration, and models that need an explicit breakpoint (Anthropic
Claude, Google Gemini) receive a `cache_control` marker on the reused system
prompt.

### Data Files (`plugins/MCAgents/`)

The plugin manages two registry files in its data folder, creating each with
sensible defaults on first run:

| File | Contents |
|---|---|
| `categories.json` | Tool category ids mapped to descriptions. |
| `prompts.json` | The server prompts (console only), free-form and tool-limited, as `"id": { "prompt", "tools": [ ... ] }`. |
| `tester.json` | Automated test prompts grouped by plugin, as `"plugin": { "id": { "prompt", "tools": [ ... ] } }`. |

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

Other plugins can extend these registries at runtime through the provider,
which persists new entries and skips ids that already exist:

- `provider.registerCategory(id, description)`
- `provider.registerPrompt(id, prompt, tools)`

The console can also ask the AI to save a server prompt via the built-in
`create_prompt` tool.

### Player Prompts (Database)

`prompts.json` serves the console only. Players create their own prompts by
asking the AI to save one with the `create_prompt` tool. Player prompts use
the same structure — a prompt text plus an optional comma-separated `tools`
list — but are stored per account in the `ai_prompts` table of the configured
database backend (SQLite, MySQL, PostgreSQL, or the central API server).
Players run a saved prompt with `/ai prompt <id>` and list their prompt ids
with `/ai prompt`.

### Tool Suggestions on Save

Whenever a prompt is saved with `create_prompt`, the plugin looks for
registered tools that might fit it using a single AI call that sends only the
candidate tool names and descriptions — one cheap request regardless of how
many tools match. Every match is returned to the owner in one batched
suggestion. Nothing is added automatically: the owner is asked first, and only
the tools they confirm are applied via `add_prompt_tools`.

## Automated Testing (`tester.json`)

The `/ai tester` command runs the AI against a suite of saved test prompts so
commands, workflow logic, and tools can be exercised without manual play. Tests
live in `plugins/MCAgents/tester.json`, grouped by plugin name so this plugin
and any extension can register their own regression prompts in one file.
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
runs the full workflow), matching the `prompts.json` format.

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

- `/ai tester <plugin>` runs every test registered for the plugin.
- `/ai tester <plugin> <id>` runs a single test.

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

See [`TESTER_CREATOR.md`](TESTER_CREATOR.md) for the rules and template another
plugin follows to register its own tests in `tester.json`.

## Extensions

Other plugins add their own AI tools through `MCAgentsProvider` — see
[`TOOL_CREATOR.md`](TOOL_CREATOR.md) for the contract and
[`TESTER_CREATOR.md`](TESTER_CREATOR.md) for registering their tests.

| Repository | Purpose |
|---|---|
| [`extension-playertools`](https://github.com/MCPaimon/extension-playertools) | Player information and administration tools. |
| [`extension-servertools`](https://github.com/MCPaimon/extension-servertools) | Server status and performance tools. |
| [`extension-template`](https://github.com/MCPaimon/extension-template) | Boilerplate for building new extensions. |

> **As of 5.0.0 extensions must import `io.github.mcpaimon.mcagents.*`** and use
> the platform-free provider API — `setupAccount`, `fetchAccount`,
> `setActiveSession`, `registerModel`, `insertLog`, `sendPrompt`,
> `sendPromptWithTools`, `continueChat`, and `continueChatWithTools` no longer
> take a platform id.

> **As of 4.0.0 the MCExtension loader is gone.** The plugin no longer bundles
> `MCEngine/mcextension`, so it does not load extension jars itself and the
> `/mcaiextension` command no longer exists. An extension that was loaded that
> way needs to run as an ordinary plugin and register its tools through the
> provider.

See [`AGENTS.md`](AGENTS.md), [`SKILLS.md`](SKILLS.md), and the [`.agents/`](.agents)
folder for contributor instructions.

## License

Copyright (c) 2026 MCPaimon. All rights reserved. See [`LICENSE`](LICENSE).
