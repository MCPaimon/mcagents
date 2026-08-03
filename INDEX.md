# Repository Index

This file is the entry point for any agent working in this repository. Read it first, then AGENTS.md and SKILLS.md.

`mcagents` is a Gradle multi project build that assembles the MCPaimon Minecraft AI framework from seven modules. Keep this index accurate whenever files or directories are added, removed, or restructured.

## Root Files

| Path | Purpose |
|---|---|
| AGENTS.md | Primary agent instruction set; routes to `.agents/`. |
| SKILLS.md | Platform operating skills (bukkit, spigotmc, papermc, foliamc). |
| TOOL_CREATOR.md | Rules and universal template for creating new AITool classes. |
| TESTER_CREATOR.md | Rules and template for registering automated tests (`tester.json`) for a plugin. |
| README.md | Project overview. |
| LICENSE | License. |
| settings.gradle | Multi project definition and module includes. |
| gradle.properties | Shared build configuration, project identity, and `project-version`. |
| gradlew / gradlew.bat / gradle/ | Gradle wrapper and version catalog. |

## Modules

| Path | Module | Purpose |
|---|---|---|
| api/ | `api` | Pure Java interfaces and immutable data models, published as `mcagents-api`. Packages: `api.database` (the `IAIDatabase` contract), `api.model` (the `AI*` records), `api.provider` (the `IAIAccountProvider` extension point). |
| tools/ | `tools` | Pure Java tool creation contracts (the `AITool` interface), published as `mcagents-tools`. |
| common/ | `common` | Cross platform data layer (SQLite, MySQL, PostgreSQL, MongoDB, central API) and AI workflow, published as `mcagents-common`. `MCAgentsProvider` is the whole public surface: it owns the backend and the workflow client, keeps both private, and is built with `MCAgentsProvider.create`. The package-private `DatabaseFactory` is the only place naming a concrete backend. |
| bukkit/ | `bukkit` | Shared Bukkit platform core, published as `mcagents-bukkit`: `MCAgentsPlugin` (the plugin entry point and the whole enable and disable lifecycle, shared by every platform), the `/ai` command (including `/ai tester`), chat listener, events, prompt manager, tester manager, and built-in AI tools. |
| platforms/spigotmc/ | `spigotmc` | SpigotMC packaging: `plugin.yml` and `config.yml` only, shading the modules into `MCAgentsSpigotMC`. No source of its own. Not published. |
| platforms/papermc/ | `papermc` | PaperMC packaging: `plugin.yml` and `config.yml` only, shading the modules into `MCAgentsPaperMC`. No source of its own. Not published. |
| platforms/foliamc/ | `foliamc` | FoliaMC packaging: `plugin.yml` and `config.yml` only, shading the modules into `MCAgentsFoliaMC`. No source of its own. Not published. |
| platforms/engine/ | `engine` | Universal packaging: one shaded `MCAgents` jar that runs on SpigotMC, PaperMC, and FoliaMC. Nothing in the plugin is platform specific, so it needs no detection — it declares `folia-supported` and shares the same plugin class. No source of its own. Not published. |

## Tests

`common/src/test/java` holds `ArchitectureBoundaryTest`, which reads the bukkit
and platform sources and fails the build when one of them names a storage
backend, `IAIDatabase`, or the workflow client instead of going through
`MCAgentsProvider`. Those sources are declared as inputs of `:common:test`, so
a new violation always re-runs the check.

## .agents/

Agent instruction directory. See `.agents/README.md` for its full index (architecture, credentials, git, gradle, rule, and per platform concurrency rules).
