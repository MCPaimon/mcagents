# Architecture

## The provider

`MCAgentsProvider` in `mcagents-common` is the API of the plugin, and the only
place it is declared. It holds no logic: each function calls the class that does
the work.

| Functions | Do |
|---|---|
| `send`, `resolveCredential`, `log` | Ask an agent on the caller's key and model, and save the conversation. |
| `registerTool`, `registerCategory`, `tool` | Add and find AI tools. |
| `prompts`, `savedPrompt`, `createPrompt`, `updatePromptTools`, `suggestTools` | The saved prompts of the server and of each account. |
| `saveKey`, `hasKey` | The API key an account stored for a provider. It is never handed out. |
| `providers`, `addProvider` | The AI providers. |
| `mode`, `selectMode` | How often a player is asked before the AI uses a tool. |
| `models`, `addModel`, `selectModel` | The model that answers an account, and the models to suggest. |
| `confirmTool`, `refuseTool` | A tool call that waits for a person. |
| `hasGlobalAgent`, `askGlobalAgent` | The central server's own agent, with `database.type: central` only. |
| `model`, `token`, `url` | What the settings say. |

`MCAgentsProviderFactory` opens the storage named by `database.type` and connects
the classes behind the provider. SQLite, MySQL and PostgreSQL share one JDBC
backend; a dialect holds what differs between them. MongoDB and the central
server have one each.

## The service

`MCAgentsLifecycle` registers the provider with Bukkit's services manager once it is
enabled: as the `AgentService` of MCLibs, which is all most plugins need, and as
`MCAgentsProvider`. The `/agents` command and the built-in tools call the same
functions. See [Extensions](extensions.md).

## What MCAgents is, and is not

MCAgents is the ecosystem's **core provider**: AI connectivity, tool
registration, and prompt caching. It never talks to a player. A feature that
sends a prompt belongs to the plugin that owns that feature, which reaches the
same registered tools and the same prompt cache through the service. `/agents ask` and `/agents chat` are no exception: MCLibs
adds them to every plugin, and MCAgentsChat runs them.

## The enforced boundary

`ArchitectureBoundaryTest` in `common/src/test/java` reads the bukkit sources and
fails the build when one of them names the storage, the stored accounts, the
AI client or the workflow instead of going through `MCAgentsProvider`.
`ProviderApiFileTest` keeps logic out of the provider.
Those sources are declared as inputs of `:common:test`, so a new violation always
re-runs the check.

## Layering

| Layer | Modules | May depend on |
|---|---|---|
| Contracts | `api`, `tools` | The pure Java parts of MCLibs. |
| Core | `common` | `api`, `tools`. Owns every backend and the AI client. |
| Plugin | `bukkit` | `tools`, `common` — through `MCAgentsProvider` only |

MCAgents schedules nothing on the server's own threads, so the same `MCAgents.jar` runs
unchanged on SpigotMC, PaperMC and Folia.

## Core features built into the plugin

- **`/agents` command** — key, model, providers, mode, limits and confirmations. See [Commands](commands.md).
- **Caller-type API key resolution** — one rule deciding whose key a request spends. See [API key resolution](keys.md).
- **Account management tools** — setting, changing, getting, and deleting API keys per caller type and provider.
- **System configuration tools** — adding providers.
- **Master and slaves** — a master per message that works alone or hands the work to slaves, each in a scope of its own. See [Tools](tools.md#master-and-slaves).
- **The staged tool workflow** — category selection, tool selection, execution, and prompt caching, run by every agent and shared by every plugin that uses MCAgents.
- **Guard** — rules in front of the system prompt when a normal player talks to the AI. See [Configuration](configuration.md#the-guard-for-normal-players).
- **File access** — every plugin can open its own folder, and no other. See [Extending MCAgents](extensions.md#files-of-your-plugin).
- **Reusable prompts and categories** — those of the server in the settings, those of an account in the database.
