# Architecture

## The provider

`MCAgentsProvider` connects the pure Java parts: `MCAgentsProvider.create(...)`
opens the storage named by `database.type`, then builds everything on top of it.
It has no logic of its own and hands the parts out:

| Part | Does |
|---|---|
| `platform()` | OpenRouter and its registered models. |
| `accounts()` | The stored key, selected model and log of each account. |
| `keys()` | Decides which key a caller spends. |
| `accountPrompts()` | The prompts each account saved. |
| `tools()`, `categories()` | What is registered, and who may use it. |
| `runner()` | Answers a request with a manager and its agents. |
| `globalAgent()` | The central server's own agent, with `database.type: central` only. |

SQLite, MySQL and PostgreSQL share one JDBC backend; a dialect holds what differs
between them. MongoDB and the central server have one each.

## The service

Other plugins see none of the above. `MCAgentsPlugin` registers an `AgentService`
of MCLibs with Bukkit's services manager once it is enabled, and that is the only
way in. See [Extensions](extensions.md).

## What MCAgents is, and is not

MCAgents is the ecosystem's **core provider**: AI connectivity, tool
registration, and prompt caching. It never talks to a player. A feature that
sends a prompt belongs to the plugin that owns that feature, which reaches the
same registered tools and the same prompt cache through the service. The command surface is two subcommands wide for that reason; see
[Commands](commands.md).

## The enforced boundary

`ArchitectureBoundaryTest` in `common/src/test/java` reads the bukkit sources and
fails the build when one of them names the storage contract, a storage backend,
the token cipher, or the AI client instead of going through `MCAgentsProvider`.
Those sources are declared as inputs of `:common:test`, so a new violation always
re-runs the check.

## Layering

| Layer | Modules | May depend on |
|---|---|---|
| Contracts | `api`, `tools` | The pure Java parts of MCLibs. |
| Core | `common` | `api`, `tools`. Owns every backend and the AI client. |
| Plugin | `bukkit` | `tools`, `common` — through `MCAgentsProvider` only. |
| Jar | `platforms/engine` | Everything above. Holds `plugin.yml` and `config.yml`, no code. |

MCAgents schedules nothing on the server's own threads, so the same `MCAgents.jar` runs
unchanged on SpigotMC, PaperMC and Folia.

## Core features built into the plugin

- **`/agents` command** — `token` and `model`, nothing else. See [Commands](commands.md).
- **Caller-type API key resolution** — one rule deciding whose key a request spends. See [API key resolution](keys.md).
- **Account management tools** — setting, changing, getting, and deleting OpenRouter API keys per caller type.
- **System configuration tools** — registering new OpenRouter models dynamically.
- **Managers and agents** — a manager per prompt that hands the work to agents through `spawn_agent` and ends with `finish_task`. See [Tools](tools.md#managers-and-agents).
- **The staged tool workflow** — category selection, tool selection, execution, and prompt caching, run by every agent and shared by every plugin that uses MCAgents.
- **Dynamic categories** — management categories created automatically from `categories.json`.
- **Custom external tools** — external scripts (`.py`, `.sh`, `.bat`) mapped via Markdown definitions.
- **Reusable prompt registry** — JSON-backed server prompts and per-account prompts, optionally limited to specific tools.
