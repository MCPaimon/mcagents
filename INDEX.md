# Repository Index

This file is the entry point for any agent working in this repository. Read it first, then AGENTS.md and SKILLS.md.

`mcagents` is a Gradle multi project build that assembles the MCPaimon Minecraft AI framework from eight modules, all under the `io.github.mcpaimon.mcagents` base package. Keep this index accurate whenever files or directories are added, removed, or restructured.

## Root Files

| Path | Purpose |
|---|---|
| AGENTS.md | Primary agent instruction set; routes to `.agents/`. |
| SKILLS.md | Platform operating skills (bukkit, spigotmc, papermc, foliamc). |
| TOOL_CREATOR.md | Rules and universal template for creating new AITool classes. |
| TESTER_CREATOR.md | Rules and template for registering automated tests (`tester.json`) for a plugin. |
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
| wiki/configuration.md | `config.yml`: OpenRouter models, console and tester credentials, database backends, and the central API server. |
| wiki/commands.md | Every `/ai` subcommand, the chat modes, and the permission nodes. |
| wiki/tools.md | Built-in AI tools, custom external tools, the staged tool workflow, and prompt caching. |
| wiki/prompts.md | `categories.json` and `prompts.json`, player prompts, and tool suggestions on save. |
| wiki/testing.md | `/ai tester`, the `tester.json` registry, the tester account, and the Markdown reports. |
| wiki/architecture.md | `MCAgentsProvider`, the enforced module boundary, layering, and the built-in core features. |
| wiki/extensions.md | How another plugin registers tools through the provider, plus the 4.0.0 and 5.0.0 migration notes. |

## Modules

| Path | Module | Purpose |
|---|---|---|
| api/ | `api` | Pure Java interfaces and immutable data models, published as `mcagents-api`. Packages: `mcagents.api.database` (the `IAIDatabase` contract), `mcagents.api.model` (the `AI*` records), `mcagents.api.provider` (the `IAIAccountProvider` extension point). |
| tools/ | `tools` | Pure Java tool creation contracts (the `AITool` interface), published as `mcagents-tools`. |
| common/ | `common` | Cross platform data layer (SQLite, MySQL, PostgreSQL, MongoDB, central API) and AI workflow, published as `mcagents-common`. `MCAgentsProvider` is the whole public surface: it owns the backend and the workflow client, keeps both private, and is built with `MCAgentsProvider.create`. It registers OpenRouter, the only supported AI platform, on first use, and delegates all of its work to `common.utils` (token cipher, platform resolver, account manager, workflow engine, tool/category/prompt registries, and the tool-list and conversation helpers). The package-private `DatabaseFactory` is the only place naming a concrete backend. |
| bukkit/ | `bukkit` | Shared Bukkit platform core, published as `mcagents-bukkit`: `AbstractMCAgentsPlugin` (the shared enable and disable lifecycle) and the `bukkit.platform.PlatformSupport` seam it takes, the `Permissions` node registry, the `bukkit.account` credential resolution (console and tester read theirs from `config.yml`), the `/ai` command (including `/ai tester`), chat listener, events, prompt manager, tester manager, and built-in AI tools. |
| platforms/spigotmc/ | `spigotmc` | SpigotMC entry point extending `AbstractMCAgentsPlugin`, plus its `SpigotPlatformSupport`; builds `MCAgentsSpigotMC`. Not published. |
| platforms/papermc/ | `papermc` | PaperMC entry point extending `AbstractMCAgentsPlugin`, plus its `PaperPlatformSupport`; builds `MCAgentsPaperMC`. Not published. |
| platforms/foliamc/ | `foliamc` | FoliaMC entry point extending `AbstractMCAgentsPlugin`, plus its `FoliaPlatformSupport`; builds `MCAgentsFoliaMC`. Not published. |
| platforms/engine/ | `engine` | Universal entry point (`engine` package). `MCAgentsEnginePlugin` detects the running server at enable time and installs the matching `PlatformSupport`, so a single shaded `MCAgents` jar supports SpigotMC, PaperMC, and FoliaMC. Bundles the other three platform modules and carries only its own `plugin.yml` and `config.yml`. Not published. |

## Tests

`common/src/test/java` holds `ArchitectureBoundaryTest`, which reads the bukkit
and platform sources and fails the build when one of them names a storage
backend, `IAIDatabase`, or the workflow client instead of going through
`MCAgentsProvider`. Those sources are declared as inputs of `:common:test`, so
a new violation always re-runs the check.

## .agents/

Agent instruction directory. See `.agents/README.md` for its full index (architecture, credentials, git, gradle, rule, and per platform concurrency rules).
