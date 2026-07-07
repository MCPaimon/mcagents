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
| api/ | `api` | Pure Java interfaces and immutable data models. |
| tools/ | `tools` | Pure Java tool creation contracts (the `AITool` interface), published as `mcagents-tools`. |
| common/ | `common` | Cross platform data layer (SQLite, MySQL, PostgreSQL, MongoDB) and remote client. |
| bukkit/ | `bukkit` | Shared Bukkit platform core: the `/ai` command (including `/ai tester`), chat listener, events, prompt manager, tester manager, and built-in AI tools. |
| platforms/spigotmc/ | `spigotmc` | SpigotMC entry point; builds `MCAgentsSpigotMC`. |
| platforms/papermc/ | `papermc` | PaperMC entry point; builds `MCAgentsPaperMC`. |
| platforms/foliamc/ | `foliamc` | FoliaMC entry point; builds `MCAgentsFoliaMC`. |

## .agents/

Agent instruction directory. See `.agents/README.md` for its full index (architecture, credentials, git, gradle, rule, and per platform concurrency rules).
