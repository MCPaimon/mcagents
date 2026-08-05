# Installation

## Which jar to install

`MCAgents.jar` from the `engine` module is the one to reach for: it detects
whether it is running on SpigotMC, PaperMC, or Folia at startup and installs the
matching scheduling support, so the same file works on any of them. The three
per-platform jars are still built for anyone who wants a smaller artifact
targeted at one server.

Drop the jar into `plugins/`, start the server once so `plugins/MCAgents/` is
created, then work through [Configuration](configuration.md).

## Modules

Every module shares one semantic version (`project-version` in
`gradle.properties`) and the group `io.github.mcpaimon`. Java sources live under
the base package `io.github.mcpaimon.mcagents`; the group id is deliberately
shorter, so the published coordinates below are unaffected by the package name.

| Module | Path | Artifact | Description |
|---|---|---|---|
| api | `api/` | `io.github.mcpaimon:mcagents-api` | Pure Java interfaces and immutable data models. |
| tools | `tools/` | `io.github.mcpaimon:mcagents-tools` | Pure Java tool creation contracts (the `AITool` interface). |
| common | `common/` | `io.github.mcpaimon:mcagents-common` | Cross platform data layer, AI workflow, and the `MCAgentsProvider` entry point. |
| bukkit | `bukkit/` | `io.github.mcpaimon:mcagents-bukkit` | Shared Bukkit platform core: the `/agents` command, caller identity, and built-in AI tools. |
| spigotmc | `platforms/spigotmc/` | not published | SpigotMC plugin (`MCAgentsSpigotMC`). |
| papermc | `platforms/papermc/` | not published | PaperMC plugin (`MCAgentsPaperMC`). |
| foliamc | `platforms/foliamc/` | not published | FoliaMC plugin (`MCAgentsFoliaMC`). |
| engine | `platforms/engine/` | not published | Universal plugin (`MCAgents`) — one jar for all three servers. |

## Build

```sh
./gradlew build
```

Each `platforms/<target>` module produces a runnable plugin jar through the
Shadow plugin. Only `engine` exports its jar to the root build directory (and to
`ENGINE_PLUGIN_JAR_PATH` when that is set), since the universal jar is the one
the project installs.

## Publishing

Publishing covers the four library modules (`api`, `tools`, `common`, `bukkit`)
and targets the `MCPaimon/mcagents` GitHub Packages repository, requiring
`GITHUB_ACTOR` and `GITHUB_TOKEN`. The platform modules are distributed as
plugin jars, not as published artifacts.
