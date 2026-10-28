# Repository Index

This file is the entry point for any agent working in this repository. Read it first, then AGENTS.md and SKILLS.md.

`mcagents` is a Gradle multi project build that assembles the MCPaimon core AI provider from eight modules, all under the `io.github.mcpaimon.mcagents` base package. It supplies AI connectivity, tool registration, and prompt caching to the plugins built on it; talking to players belongs to those plugins. Keep this index accurate whenever files or directories are added, removed, or restructured.

## Root Files

| Path | Purpose |
|---|---|
| AGENTS.md | Primary agent instruction set; routes to `.agents/`. |
| SKILLS.md | Platform operating skills (bukkit, spigotmc, papermc, foliamc). |
| TOOL_CREATOR.md | Rules and universal template for creating new AITool classes. |
| README.md | Project overview; routes to `wiki/` for every detail. |
| LICENSE | License. |
| settings.gradle | Multi project definition and module includes. |
| gradle.properties | Shared build configuration, project identity, and `project-version`. |
| gradlew / gradlew.bat / gradle/ | Gradle wrapper and version catalog. |

## wiki/

User and integrator documentation, one page per topic. `README.md` links here
rather than carrying the detail itself.

| Path | Purpose |
|---|---|
| wiki/README.md | Wiki index. |
| wiki/installation.md | Module map, which jar to install, build, and publishing. |
| wiki/configuration.md | `config.yml`: the `agents` block (server default model and key), extra OpenRouter models, key encryption, database backends, and the central API server. |
| wiki/keys.md | How the API key of a request is resolved from its caller type, and how to extend that with a new type. |
| wiki/commands.md | Both `/agents` subcommands, their permission nodes, the admin nodes guarding the AI tools, and the `/ai` migration table. |
| wiki/tools.md | Built-in AI tools, custom external tools, the staged tool workflow, and prompt caching. |
| wiki/prompts.md | `categories.json` and `prompts.json`, account prompts, and tool suggestions on save. |
| wiki/architecture.md | `MCAgentsProvider`, the enforced module boundary, layering, and the built-in core features. |
| wiki/extensions.md | How another plugin registers tools and sends prompts through the provider, plus the migration notes. |
| wiki/logs/6/2/0/CHANGELOG.md | Release notes for 6.2.0. |
| wiki/logs/6/1/0/CHANGELOG.md | Release notes for 6.1.0; the Release workflow attaches the file for each version as its GitHub release notes. |

## Modules

| Path | Module | Purpose |
|---|---|---|
| api/ | `api` | Pure Java interfaces and immutable data models, published as `mcagents-api`. Packages: `mcagents.api.database` (the `IAIDatabase` contract), `mcagents.api.model` (the `AI*` records), `mcagents.api.provider` (the `IAIAccountProvider` extension point). |
| tools/ | `tools` | Pure Java tool creation contracts (the `AITool` interface), published as `mcagents-tools`. |
| common/ | `common` | Cross platform data layer (SQLite, MySQL, PostgreSQL, MongoDB, and the central server client in `common.central`) and AI workflow, published as `mcagents-common`. `MCAgentsProvider` is the whole public surface: it owns the backend and the workflow client, keeps both private, and is built with `MCAgentsProvider.create`. It registers OpenRouter, the only supported AI platform, on first use, and delegates all of its work to `common.utils` (token cipher, platform resolver, account manager, API key resolver, `PromptDispatcher` for every prompt path's credential, workflow engine, `ModelCatalog`, `AccountPromptStore`, `GlobalAgent` for `ask_global`, tool/category/prompt registries, and the tool-list and conversation helpers). The package-private `DatabaseFactory` is the only place naming a concrete backend. `common.client.MCAgentsAPIClient` states each workflow stage and delegates to package-private `ChatRequests` (request bodies, prompt caching), `OpenRouterTransport` (sending, retries, error messages), and `ChatResponses` (usage, content, tool calls). In `common.utils`, `AIWorkflowEngine` holds the workflow configuration and starts an `AgentManager` per session, and the package-private `AgentWorkflow` runs each agent's category, tool, and summary loop. The central backend `common.central.MCAgentsAPI` names each route and delegates to package-private `CentralHttp` (requests, status checks) and `CentralRows` (JSON row mapping); `MCAgentsMongoDB` delegates to package-private `MongoDocuments` (document mapping) and `MongoFilters` (owner filters). |
| bukkit/ | `bukkit` | Shared Bukkit platform core, published as `mcagents-bukkit`: `AbstractMCAgentsPlugin` (the shared enable and disable lifecycle, and the `getAgentsModel`/`getAgentsToken` getters other plugins read by reflection), the package-private `ProviderSetup` (builds the provider, installs the server key, registers the configured models), `bukkit.config.DatabaseOptions` (the backend's connection settings), `bukkit.config.AgentsConfig` (the `agents` block of `config.yml`) and the `bukkit.platform.PlatformSupport` seam it takes, the `Permissions` node registry, `bukkit.account.CallerIdentity` (a player runs as itself, everything else as the server), the `/agents` command with its `token` and `model` handlers, the tab completer, the file storage backend, events, and the built-in AI tools. |
| platforms/spigotmc/ | `spigotmc` | SpigotMC entry point extending `AbstractMCAgentsPlugin`, plus its `SpigotPlatformSupport`; builds `MCAgentsSpigotMC`. Not published. |
| platforms/papermc/ | `papermc` | PaperMC entry point extending `AbstractMCAgentsPlugin`, plus its `PaperPlatformSupport`; builds `MCAgentsPaperMC`. Not published. |
| platforms/foliamc/ | `foliamc` | FoliaMC entry point extending `AbstractMCAgentsPlugin`, plus its `FoliaPlatformSupport`; builds `MCAgentsFoliaMC`. Not published. |
| platforms/engine/ | `engine` | Universal entry point (`engine` package). `MCAgentsEnginePlugin` detects the running server at enable time and installs the matching `PlatformSupport`, so a single shaded `MCAgents` jar supports SpigotMC, PaperMC, and FoliaMC. Bundles the other three platform modules and carries only its own `plugin.yml` and `config.yml`. Not published. |

## Tests

`common/src/test/java` holds two tests:

- `ArchitectureBoundaryTest` reads the bukkit and platform sources and fails the
  build when one of them names a storage backend, `IAIDatabase`, the workflow
  client, or another `common.utils` internal instead of going through
  `MCAgentsProvider`. Those sources are declared as inputs of `:common:test`, so
  a new violation always re-runs the check.
- `ApiKeyResolverTest` pins the caller-type key rule: a player spends its own
  key, the server type falls back to the configured one, an unregistered type
  reads its own stored key, and a failing source resolves to blank rather than
  breaking the request.

## .agents/

Agent instruction directory. See `.agents/README.md` for its full index (architecture, credentials, git, gradle, rule, per platform concurrency rules, and task memory).
