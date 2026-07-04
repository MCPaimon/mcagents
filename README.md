# MCAgents

The MCPaimon Minecraft AI framework, assembled as a single Gradle multi project
build. Every module shares one semantic version (`project-version`, currently
`1.0.0`) and the group `io.github.mcpaimon`.

## Modules

| Module | Path | Artifact | Description |
|---|---|---|---|
| api | `api/` | `io.github.mcpaimon:api` | Pure Java interfaces and immutable data models. |
| common | `common/` | `io.github.mcpaimon:common` | Cross platform data layer and remote API client. |
| bukkit | `bukkit/` | `io.github.mcpaimon:bukkit` | Shared Bukkit platform core. |
| spigotmc | `platforms/spigotmc/` | `io.github.mcpaimon:spigotmc` | SpigotMC plugin (`MCAgentsSpigotMC`). |
| papermc | `platforms/papermc/` | `io.github.mcpaimon:papermc` | PaperMC plugin (`MCAgentsPaperMC`). |
| foliamc | `platforms/foliamc/` | `io.github.mcpaimon:foliamc` | FoliaMC plugin (`MCAgentsFoliamc`). |

## Build

```sh
./gradlew build
```

Each `platforms/<target>` module produces a runnable plugin jar through the
Shadow plugin. Publishing targets the `MCPaimon/mcagents` GitHub Packages
repository and requires `GITHUB_ACTOR` and `GITHUB_TOKEN`.

## Central API Server

MCAgents is the main plugin of the MCPaimon ecosystem and can store its data on
the central API server ([`MCEngine/server-expressjs`](https://github.com/MCEngine/server-expressjs))
so that multiple Minecraft servers share one platform, account, session, and log
store. Set the database type to `api` in the plugin's `config.yml`:

```yaml
database:
  type: "api"
  api:
    url: "http://localhost:3000"
    token: "your-api-token"
```

The client (`io.github.mcpaimon.common.database.api.MCAgentsAPI`) talks to the
server under the `/api/mcagents` route using a Bearer token. Extensions (Core,
PlayerTools, ServerTools, and others) only add tools to this plugin — they do
not need their own routes on the central server.

## Extensions

| Repository | Purpose |
|---|---|
| [`extension-core`](https://github.com/MCPaimon/extension-core) | Core commands, listeners, and account/token tools. |
| [`extension-playertools`](https://github.com/MCPaimon/extension-playertools) | Player information and administration tools. |
| [`extension-servertools`](https://github.com/MCPaimon/extension-servertools) | Server status and performance tools. |
| [`extension-template`](https://github.com/MCPaimon/extension-template) | Boilerplate for building new extensions. |

See [`AGENTS.md`](AGENTS.md), [`SKILLS.md`](SKILLS.md), and the [`.agents/`](.agents)
folder for contributor instructions.

## License

Copyright (c) 2026 MCPaimon. All rights reserved. See [`LICENSE`](LICENSE).
