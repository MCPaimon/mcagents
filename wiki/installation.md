# Installation

## Which jar to install

There is one jar, `MCAgents-{version}.jar`, and it runs on SpigotMC, PaperMC and Folia.
Download it from the GitHub release.

MCAgents needs the [MCLibs](https://github.com/MCEngine/mclibs/releases)
plugin, version 0.11.0 or newer. Without it the server does not load MCAgents.

Drop both jars into `plugins/`, start the server once so `plugins/MCAgents/` is
created, then work through [Configuration](configuration.md).

## Modules

Every module shares one semantic version (`project-version` in
`gradle.properties`) and the group `io.github.mcpaimon`. Java sources live under
the base package `io.github.mcpaimon.mcagents`; the group id is deliberately
shorter, so the published coordinates below are unaffected by the package name.

| Module | Path | Artifact | Description |
|---|---|---|---|
| api | `api/` | `io.github.mcpaimon:mcagents-api` | The storage contract. |
| tools | `tools/` | not published | The permission rule for tools, and the types of agent a manager can spawn. |
| common | `common/` | `io.github.mcpaimon:mcagents-common` | `MCAgentsProvider`, the API, and the storage, API keys and AI workflow behind it. |
| bukkit | `bukkit/` | `io.github.mcpaimon:mcagents-bukkit` | The plugin itself: the `/agents` command, the events, and the built-in AI tools. Holds `plugin.yml` and `DefaultSettings`, and builds the server jar. |

## Build

```sh
export GITHUB_ACTOR=<your GitHub user>
export GITHUB_TOKEN=<a token with read:packages>
./gradlew build
```

The plugin jar is `build/libs/MCAgents-{version}.jar`. The
login is for the MCLibs libraries, which come from GitHub Packages.

## Publishing

Publishing covers the library modules (`api`, `common`, `bukkit`)
and targets the `MCPaimon/mcagents` GitHub Packages repository, requiring
`GITHUB_ACTOR` and `GITHUB_TOKEN`. The server
jar is attached to the GitHub release instead.

Most plugins that use MCAgents do not need these libraries: they compile against
MCLibs, see [Extensions](extensions.md). A plugin that calls the other functions of
`MCAgentsProvider` needs `mcagents-common`, and one that listens to the events
needs `mcagents-bukkit`.
