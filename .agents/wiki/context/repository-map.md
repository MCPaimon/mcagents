---
name: Repository Map
description: Layout, root files, wiki pages, build commands and tests of the mcagents repository
---

# Repository Map

`mcagents` builds **MCAgents**, the MCPaimon core AI provider. It is a Gradle
multi-project build of eight modules under the base package
`io.github.mcpaimon.mcagents`, group `io.github.mcpaimon`. The modules and their
boundaries are described in [Module Structure and Boundaries](../../architecture/structure.md).

## Layout

| Path | Purpose |
|---|---|
| `api/`, `tools/`, `common/`, `bukkit/` | Library modules. |
| `platforms/spigotmc/`, `platforms/papermc/`, `platforms/foliamc/`, `platforms/engine/` | Plugin entry points. |
| `settings.gradle` | Module includes, and the GitHub Packages repository for the MCEngine convention plugin. |
| `build.gradle` | Applies `io.github.mcengine.build-logic` and sets only what differs from its defaults. |
| `gradle.properties` | Project identity and `project-version`. See [Gradle Properties](../../gradle/properties.md). |
| `TOOL_CREATOR.md` | Rules and template for writing a new `AITool`. |
| `README.md` | Project overview that routes to `wiki/`. |
| `wiki/` | Human documentation, one page per topic. |
| `.agents/skills/` | Skills for writing code in `bukkit` and each platform module. See the [Skills Index](../../index/skills-index.md). |
| `.github/workflows/` | `publish.yml` and `release.yml`. |

## Wiki pages

| Page | Topic |
|---|---|
| `wiki/installation.md` | Module map, which jar to install, build and publishing. |
| `wiki/configuration.md` | `config.yml`: the `agents` block, OpenRouter models, key encryption, database backends, the central API server. |
| `wiki/keys.md` | How a request's API key is resolved from its caller type. |
| `wiki/commands.md` | The `/agents` subcommands and the permission nodes. |
| `wiki/tools.md` | Built-in AI tools, custom tools, the staged tool workflow, prompt caching. |
| `wiki/prompts.md` | `categories.json`, `prompts.json` and account prompts. |
| `wiki/architecture.md` | `MCAgentsProvider`, the module boundary and layering. |
| `wiki/extensions.md` | How another plugin registers tools and sends prompts. |
| `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md` | Release notes per version. |

## Commands

| Command | Effect |
|---|---|
| `./gradlew build` | Builds every module. The engine build finishes with `exportJar`. |
| `./gradlew test` | Runs the JUnit tests in `tools`, `common` and `bukkit`. |
| `./gradlew :platforms:engine:exportJar` | Copies the universal `MCAgents` jar to the root `build/` directory, and to `ENGINE_PLUGIN_JAR_PATH` when that variable names a directory. |

## Tests

`common/src/test/java` holds the boundary and core tests:

- `ArchitectureBoundaryTest` reads the `bukkit` and platform sources and fails the
  build when one of them names a storage backend, `IAIDatabase`, the workflow client
  or another `common.utils` internal instead of going through `MCAgentsProvider`.
  Those sources are declared as inputs of `:common:test`, so a new violation always
  re-runs the check.
- `ApiKeyResolverTest` pins the caller-type key rule.
- `SharedAccountsTest` and `SQLiteSharedAccountsTest` cover the shared `accounts` table.
- `CentralBrainClientTest`, `AgentManagerTest`, `PlatformResolverTest` and
  `ToolAccessFilteringTest` cover the central client, agent sessions, platform
  resolution and permission filtering of tools.
