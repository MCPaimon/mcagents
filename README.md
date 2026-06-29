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

See [`AGENTS.md`](AGENTS.md), [`SKILLS.md`](SKILLS.md), and the [`.agents/`](.agents)
folder for contributor instructions.

## License

Copyright (c) 2026 MCPaimon. All rights reserved. See [`LICENSE`](LICENSE).
