# Architecture

## The provider

`MCAgentsProvider` is the single source of truth: it owns the storage backend
and the AI workflow client, keeps both private, and is the only type the bukkit
and platform layers talk to. Build one with `MCAgentsProvider.create(...)`,
which selects the backend named by `database.type` — a concrete backend is
never constructed by a caller.

Internally the provider delegates its work to `common.utils`: the token cipher,
the platform resolver, the account manager, the API key resolver, the prompt
dispatcher (a caller's credential, then the workflow), the workflow engine, the
model catalog, the account prompt store, the central agent gateway, the tool,
category, and prompt registries, and the tool-list and conversation helpers. The package-private `DatabaseFactory` is the only place
that names a concrete backend.

## What MCAgents is, and is not

MCAgents is the ecosystem's **core provider**: AI connectivity, tool
registration, and prompt caching. It never talks to a player. A feature that
sends a prompt belongs to the plugin that owns that feature, which reaches the
same provider, the same registered tools, and the same prompt cache from
outside. The command surface is two subcommands wide for that reason; see
[Commands](commands.md).

## The enforced boundary

The rule above is not a convention — it is a build failure. `ArchitectureBoundaryTest`
in `common/src/test/java` reads the bukkit and platform sources and fails the
build when one of them names a storage backend, `IAIDatabase`, or the workflow
client instead of going through `MCAgentsProvider`. Those sources are declared
as inputs of `:common:test`, so a new violation always re-runs the check.

## Layering

| Layer | Modules | May depend on |
|---|---|---|
| Contracts | `api`, `tools` | Nothing but the JDK. |
| Core | `common` | `api`, `tools`. Owns every backend and the workflow client. |
| Platform core | `bukkit` | `api`, `tools`, `common` — through `MCAgentsProvider` only. |
| Entry points | `platforms/*` | `bukkit`, via `AbstractMCAgentsPlugin` and a `PlatformSupport`. |

The three server entry points each extend `AbstractMCAgentsPlugin` and supply
their own `PlatformSupport`; `platforms/engine` detects the running server at
enable time and installs the matching one, which is why a single shaded
`MCAgents.jar` supports SpigotMC, PaperMC, and FoliaMC.

## Core features built into the plugin

- **`/agents` command** — `token` and `model`, nothing else. See [Commands](commands.md).
- **Caller-type API key resolution** — one rule deciding whose key a request spends, extensible to new kinds of owner. See [API key resolution](keys.md).
- **Account management tools** — setting, changing, getting, and deleting OpenRouter API keys per caller type.
- **System configuration tools** — registering new OpenRouter models dynamically.
- **Managers and agents** — a manager per prompt that hands the work to agents through `spawn_agent` and ends with `finish_task`. See [Tools](tools.md#managers-and-agents).
- **The staged tool workflow** — category selection, tool selection, execution, and prompt caching, run by every agent and shared by every plugin built on the provider.
- **Dynamic categories** — management categories created automatically from `categories.json`.
- **Custom external tools** — external scripts (`.py`, `.sh`, `.bat`) mapped via Markdown definitions.
- **Reusable prompt registry** — JSON-backed server prompts and per-account prompts, optionally limited to specific tools.
