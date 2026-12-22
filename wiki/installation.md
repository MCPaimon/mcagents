# Installation

## Which jar to install

There is one jar, `MCAgents-{version}.jar`, and it runs on SpigotMC, PaperMC and Folia.
Download it from the GitHub release.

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
| tools | `tools/` | not published | Pure Java tool creation contracts (the `AITool` interface). |
| common | `common/` | `io.github.mcpaimon:mcagents-common` | Cross platform data layer, AI workflow, and the `MCAgentsProvider` entry point. |
| bukkit | `bukkit/` | `io.github.mcpaimon:mcagents-bukkit` | Shared Bukkit platform core: the `/agents` command, caller identity, and built-in AI tools. |
| engine | `platforms/engine/` | not published | The plugin jar (`MCAgents`) for all three servers. |

## Build

```sh
./gradlew build
```

The plugin jar is `platforms/engine/build/libs/MCAgents-{version}.jar`. A build needs no
GitHub login.

## Publishing

Publishing covers the library modules (`api`, `common`, `bukkit`)
and targets the `MCPaimon/mcagents` GitHub Packages repository, requiring
`GITHUB_ACTOR` and `GITHUB_TOKEN`. The `engine`
module is distributed as the plugin jar.
